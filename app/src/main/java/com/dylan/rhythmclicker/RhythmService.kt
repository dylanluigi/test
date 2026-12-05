package com.dylan.rhythmclicker

import android.app.Activity
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.ImageReader
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.os.IBinder
import android.os.Looper
import android.os.Process
import android.util.DisplayMetrics
import android.view.Display
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.TextView
import com.dylan.rhythmclicker.beat.BeatTracker
import com.dylan.rhythmclicker.beat.TrackState
import com.dylan.rhythmclicker.overlay.SenseBoxView
import com.dylan.rhythmclicker.overlay.TapTargetView
import com.dylan.rhythmclicker.overlay.makeDraggable
import com.dylan.rhythmclicker.reflex.ReflexDetector
import com.dylan.rhythmclicker.reflex.ReflexState
import com.dylan.rhythmclicker.tap.TapAccessibilityService
import com.dylan.rhythmclicker.tap.TapScheduler
import kotlin.math.abs

/**
 * Foreground service that owns the three runtime pieces:
 *   capture (MediaProjection → ImageReader → ROI mean colour → BeatTracker),
 *   tapping (TapScheduler → TapAccessibilityService), and the overlay UI.
 */
class RhythmService : Service() {

    companion object {
        const val EXTRA_RESULT_CODE = "resultCode"
        const val EXTRA_DATA = "data"
        private const val CHANNEL = "rhythm"
        private const val NOTIF_ID = 1
        private const val CAPTURE_SCALE = 0.5   // capture at half resolution
        @Volatile var running = false; private set
    }

    private lateinit var wm: WindowManager
    private val main = Handler(Looper.getMainLooper())

    // ---- capture ----
    private var projection: MediaProjection? = null
    private var virtualDisplay: VirtualDisplay? = null
    private var reader: ImageReader? = null
    private var captureThread: HandlerThread? = null
    private var screenW = 0; private var screenH = 0
    private var capW = 0; private var capH = 0
    @Volatile private var roi = IntArray(4)     // (4,) [l, t, r, b] in capture px
    @Volatile private var armed = false

    // ---- modes ----
    private enum class Mode { RHYTHM, REFLEX }
    @Volatile private var mode = Mode.RHYTHM
    private val reflex = ReflexDetector()
    @Volatile private var lastReactNs = 0L       // frame timestamp → dispatch
    private lateinit var modeBtn: TextView
    private lateinit var rearmBtn: TextView
    private val rgb = DoubleArray(3)            // (3,) reused per frame

    // ---- beat + taps ----
    private lateinit var tracker: BeatTracker
    private lateinit var scheduler: TapScheduler
    @Volatile private var tapX = 0f
    @Volatile private var tapY = 0f

    // ---- overlay ----
    private var sense: SenseBoxView? = null
    private var target: TapTargetView? = null
    private var panel: View? = null
    private lateinit var senseLp: WindowManager.LayoutParams
    private lateinit var targetLp: WindowManager.LayoutParams
    private lateinit var status: TextView
    private lateinit var offsetLabel: TextView
    private lateinit var refineBtn: TextView
    private lateinit var multBtn: TextView

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (running) return START_NOT_STICKY
        val code = intent?.getIntExtra(EXTRA_RESULT_CODE, Activity.RESULT_CANCELED) ?: Activity.RESULT_CANCELED
        @Suppress("DEPRECATION")
        val data: Intent? = intent?.getParcelableExtra(EXTRA_DATA)
        if (code != Activity.RESULT_OK || data == null) { stopSelf(); return START_NOT_STICKY }

        startInForeground()
        running = true
        wm = getSystemService(WindowManager::class.java)

        val refresh = getSystemService(DisplayManager::class.java)
            .getDisplay(Display.DEFAULT_DISPLAY)?.refreshRate?.takeIf { it > 1f } ?: 60f
        // Mean frame-quantisation delay is Δ/2.
        tracker = BeatTracker(onsetBiasNs = (0.5e9 / refresh).toLong())
        scheduler = TapScheduler(tracker) { TapAccessibilityService.instance?.tap(tapX, tapY) }
        scheduler.start()

        startCapture(code, data)
        showOverlay()
        main.post(statusTick)
        return START_NOT_STICKY
    }

    private fun startInForeground() {
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel(CHANNEL, "Rhythm Clicker", NotificationManager.IMPORTANCE_LOW))
        val n = Notification.Builder(this, CHANNEL)
            .setContentTitle("Rhythm Clicker running")
            .setContentText("Screen capture active")
            .setSmallIcon(android.R.drawable.ic_media_play)
            .setOngoing(true)
            .build()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(NOTIF_ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION)
        } else {
            startForeground(NOTIF_ID, n)
        }
    }

    // ------------------------------------------------------------------ capture

    private fun startCapture(code: Int, data: Intent) {
        val dm = DisplayMetrics()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val b = wm.maximumWindowMetrics.bounds
            screenW = b.width(); screenH = b.height()
        } else {
            @Suppress("DEPRECATION") wm.defaultDisplay.getRealMetrics(dm)
            screenW = dm.widthPixels; screenH = dm.heightPixels
        }
        capW = ((screenW * CAPTURE_SCALE).toInt() / 2) * 2
        capH = ((screenH * CAPTURE_SCALE).toInt() / 2) * 2
        val density = resources.displayMetrics.densityDpi

        val thread = HandlerThread("capture", Process.THREAD_PRIORITY_DISPLAY).also { it.start() }
        captureThread = thread
        val h = Handler(thread.looper)

        val mpm = getSystemService(MediaProjectionManager::class.java)
        val mp = mpm.getMediaProjection(code, data)
        projection = mp
        // Android 14+ requires the callback before createVirtualDisplay().
        mp.registerCallback(object : MediaProjection.Callback() {
            override fun onStop() { main.post { stopSelf() } }
        }, h)

        val r = ImageReader.newInstance(capW, capH, PixelFormat.RGBA_8888, 3)
        reader = r
        r.setOnImageAvailableListener({ ir ->
            val img = ir.acquireLatestImage() ?: return@setOnImageAvailableListener
            try {
                if (armed) {
                    val plane = img.planes[0]
                    meanColour(plane.buffer, plane.rowStride, plane.pixelStride, roi, rgb)
                    // Image timestamps are CLOCK_MONOTONIC (= System.nanoTime);
                    // fall back if a device reports another base.
                    val now = System.nanoTime()
                    val ts = img.timestamp.takeIf { abs(it - now) < 1_000_000_000L } ?: now
                    if (mode == Mode.REFLEX) {
                        if (reflex.update(ts, rgb)) {
                            // Fire straight from the capture thread: no hop, no scheduler.
                            TapAccessibilityService.instance?.tap(tapX, tapY, 15L)
                            lastReactNs = System.nanoTime() - ts
                        }
                    } else {
                        tracker.onFrame(ts, rgb)
                    }
                }
            } finally {
                img.close()
            }
        }, h)

        virtualDisplay = mp.createVirtualDisplay(
            "rhythm-capture", capW, capH, density,
            DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR, r.surface, null, h,
        )
    }

    /**
     * Mean RGB over roi = [l, t, r, b) of an RGBA_8888 buffer.
     * buf: (H, rowStride) bytes, pixel (x, y) at y·rowStride + x·pixelStride.
     * out: (3,) mean R, G, B in [0, 255].
     */
    private fun meanColour(buf: java.nio.ByteBuffer, rowStride: Int, pixelStride: Int, roi: IntArray, out: DoubleArray) {
        var sr = 0L; var sg = 0L; var sb = 0L
        val l = roi[0]; val t = roi[1]; val r = roi[2]; val b = roi[3]
        for (y in t until b) {
            var idx = y * rowStride + l * pixelStride
            for (x in l until r) {
                sr += buf.get(idx).toInt() and 0xFF
                sg += buf.get(idx + 1).toInt() and 0xFF
                sb += buf.get(idx + 2).toInt() and 0xFF
                idx += pixelStride
            }
        }
        val n = ((r - l).toLong() * (b - t)).coerceAtLeast(1L).toDouble()
        out[0] = sr / n; out[1] = sg / n; out[2] = sb / n
    }

    // ------------------------------------------------------------------ overlay

    private fun dp(v: Float) = v * resources.displayMetrics.density

    private fun overlayParams(w: Int, h: Int, x: Int, y: Int, touchable: Boolean = true) =
        WindowManager.LayoutParams(
            w, h,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
                (if (touchable) 0 else WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE),
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            this.x = x; this.y = y
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }

    private fun setTouchable(v: View?, lp: WindowManager.LayoutParams, touchable: Boolean) {
        if (v == null) return
        lp.flags = if (touchable) lp.flags and WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE.inv()
        else lp.flags or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
        wm.updateViewLayout(v, lp)
    }

    private fun showOverlay() {
        val boxPx = dp(72f).toInt()
        sense = SenseBoxView(this, dp(2f)).also {
            senseLp = overlayParams(boxPx, boxPx, screenW / 2 - boxPx / 2, screenH / 4)
            wm.addView(it, senseLp); makeDraggable(wm, it, senseLp)
        }
        val tgtPx = dp(56f).toInt()
        target = TapTargetView(this, dp(2f)).also {
            targetLp = overlayParams(tgtPx, tgtPx, screenW / 2 - tgtPx / 2, screenH * 3 / 4)
            wm.addView(it, targetLp); makeDraggable(wm, it, targetLp)
        }
        buildPanel()
    }

    private fun button(label: String, onClick: () -> Unit) = TextView(this).apply {
        text = label
        setTextColor(Color.WHITE)
        textSize = 14f
        val p = dp(8f).toInt()
        setPadding(p, p / 2, p, p / 2)
        background = GradientDrawable().apply { setColor(0xFF37474F.toInt()); cornerRadius = dp(6f) }
        setOnClickListener { onClick() }
    }

    private fun row(vararg views: View) = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        for (v in views) {
            addView(v, LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT,
            ).apply { marginEnd = dp(6f).toInt(); topMargin = dp(4f).toInt() })
        }
    }

    private fun buildPanel() {
        status = TextView(this).apply {
            setTextColor(Color.WHITE); textSize = 12f
            text = "Drag ▢ onto the pulse, ⊕ onto the tap area, then Arm.\n(drag this text to move panel)"
        }
        offsetLabel = TextView(this).apply { setTextColor(Color.WHITE); textSize = 13f }
        refineBtn = button("Refine: on") {
            tracker.refine = !tracker.refine
            refineBtn.text = if (tracker.refine) "Refine: on" else "Refine: off"
        }
        multBtn = button("Beat ×1") {
            tracker.beatMultiplier = when (tracker.beatMultiplier) { 1.0 -> 2.0; 2.0 -> 0.5; else -> 1.0 }
            multBtn.text = when (tracker.beatMultiplier) { 2.0 -> "Beat ×2"; 0.5 -> "Beat ×½"; else -> "Beat ×1" }
        }
        modeBtn = button("Mode: Rhythm") {
            disarm()
            mode = if (mode == Mode.RHYTHM) Mode.REFLEX else Mode.RHYTHM
            modeBtn.text = if (mode == Mode.RHYTHM) "Mode: Rhythm" else "Mode: Reflex"
            status.text = if (mode == Mode.REFLEX)
                "REFLEX: put ▢ on the background, ⊕ where to tap.\nArm while \"Wait…\" is showing."
            else "RHYTHM: ▢ on the pulse, ⊕ on the tap area, then Arm."
        }
        rearmBtn = button("Re-arm: every change") {
            reflex.everyChange = !reflex.everyChange
            rearmBtn.text = if (reflex.everyChange) "Re-arm: every change" else "Re-arm: wait colour"
        }
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            val p = dp(8f).toInt(); setPadding(p, p, p, p)
            background = GradientDrawable().apply { setColor(0xCC000000.toInt()); cornerRadius = dp(10f) }
            addView(status)
            addView(row(button("Arm") { arm() }, button("Stop") { disarm() }, button("Quit") { stopSelf() }))
            addView(row(modeBtn, button("▢−") { resizeBox(-16f) }, button("▢+") { resizeBox(16f) }))
            addView(row(rearmBtn))
            addView(row(button("−10ms") { nudge(-10) }, offsetLabel, button("+10ms") { nudge(10) }))
            addView(row(button("−1") { nudge(-1) }, button("+1") { nudge(1) }, refineBtn, multBtn))
        }
        val lp = overlayParams(
            WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.WRAP_CONTENT,
            dp(8f).toInt(), dp(80f).toInt(),
        )
        wm.addView(root, lp)
        makeDraggable(wm, root, lp, handle = status)
        panel = root
        updateOffsetLabel()
    }

    private fun nudge(ms: Int) {
        scheduler.offsetNs += ms * 1_000_000L
        updateOffsetLabel()
    }

    /** Grow/shrink the square sense box by deltaDp, keeping its centre fixed. */
    private fun resizeBox(deltaDp: Float) {
        val v = sense ?: return
        if (armed) return
        val old = senseLp.width
        val size = (old + dp(deltaDp).toInt()).coerceIn(dp(24f).toInt(), dp(320f).toInt())
        senseLp.width = size; senseLp.height = size
        senseLp.x -= (size - old) / 2; senseLp.y -= (size - old) / 2
        wm.updateViewLayout(v, senseLp)
    }

    private fun updateOffsetLabel() {
        offsetLabel.text = "offset %+d ms".format(scheduler.offsetNs / 1_000_000L)
    }

    private fun arm() {
        if (TapAccessibilityService.instance == null) {
            status.text = "Accessibility service is off.\nEnable it in the app's setup screen."
            return
        }
        val s = sense ?: return
        val t = target ?: return
        val loc = IntArray(2)

        s.getLocationOnScreen(loc)
        val inset = s.interiorInsetPx
        val sx = CAPTURE_SCALE
        val l = ((loc[0] + inset) * sx).toInt().coerceIn(0, capW - 1)
        val tp = ((loc[1] + inset) * sx).toInt().coerceIn(0, capH - 1)
        val r = ((loc[0] + s.width - inset) * sx).toInt().coerceIn(l + 1, capW)
        val b = ((loc[1] + s.height - inset) * sx).toInt().coerceIn(tp + 1, capH)
        roi = intArrayOf(l, tp, r, b)

        t.getLocationOnScreen(loc)
        tapX = loc[0] + t.width / 2f
        tapY = loc[1] + t.height / 2f

        // Let injected taps pass through the markers to the app underneath.
        setTouchable(sense, senseLp, false)
        setTouchable(target, targetLp, false)
        if (mode == Mode.REFLEX) {
            reflex.reset()
            lastReactNs = 0L
        } else {
            scheduler.resetCount()
            tracker.arm()
        }
        armed = true
    }

    private fun disarm() {
        armed = false
        tracker.stop()
        setTouchable(sense, senseLp, true)
        setTouchable(target, targetLp, true)
    }

    private val statusTick = object : Runnable {
        override fun run() {
            if (!running) return
            if (armed && mode == Mode.REFLEX) {
                status.text = buildString {
                    append(
                        when (reflex.state) {
                            ReflexState.LEARNING -> "REFLEX: learning wait colour…"
                            ReflexState.WAITING -> "REFLEX: armed, waiting for change"
                            ReflexState.FIRED ->
                                if (reflex.everyChange) "REFLEX: tapped, settling…" else "REFLEX: tapped, waiting for wait colour"
                        }
                    )
                    val wc = reflex.waitColour
                    append("\nref rgb(%.0f, %.0f, %.0f)  θ=%.0f".format(wc[0], wc[1], wc[2], reflex.threshold))
                    append("\ntaps ${reflex.fireCount}")
                    if (lastReactNs > 0) append("  frame→tap %.1f ms".format(lastReactNs / 1e6))
                }
            } else if (armed) {
                val f = tracker.fit
                val st = tracker.state
                status.text = buildString {
                    append(
                        when (st) {
                            TrackState.LISTENING -> "Listening… onsets ${tracker.onsetCount}"
                            TrackState.LOCKED -> "LOCKED (pulse visible)"
                            TrackState.FREE_RUNNING -> "FREE-RUNNING (pulse gone)"
                            TrackState.IDLE -> "Idle"
                        }
                    )
                    if (f != null) {
                        append("\n%.2f BPM (tapping %.2f)  σ=%.1f ms  n=%d".format(
                            f.bpm, f.bpm / tracker.beatMultiplier, f.residSd / 1e6, f.nInliers))
                        append("\nflashes seen ${tracker.onsetCount}")
                        append("\ntaps ${scheduler.tapCount}  ±1σ drift @+32 beats: %.1f ms".format(
                            f.predictionSd(f.nBar + 32) / 1e6))
                    }
                }
            }
            main.postDelayed(this, 100)
        }
    }

    override fun onDestroy() {
        running = false
        armed = false
        main.removeCallbacksAndMessages(null)
        if (::scheduler.isInitialized) scheduler.running = false
        for (v in listOf(sense, target, panel)) v?.let { runCatching { wm.removeView(it) } }
        virtualDisplay?.release()
        reader?.close()
        projection?.stop()
        captureThread?.quitSafely()
        super.onDestroy()
    }
}
