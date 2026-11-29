package com.dylan.rhythmclicker

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.media.projection.MediaProjectionManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import com.dylan.rhythmclicker.tap.TapAccessibilityService

/** Setup screen: grant overlay + accessibility, then start screen capture. */
class MainActivity : Activity() {

    private val reqCapture = 42
    private lateinit var info: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val pad = (16 * resources.displayMetrics.density).toInt()
        info = TextView(this).apply { textSize = 15f; setTextColor(Color.DKGRAY) }

        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, pad * 2, pad, pad)
            addView(TextView(this@MainActivity).apply {
                text = "Rhythm Clicker"; textSize = 24f; setTextColor(Color.BLACK)
            })
            addView(info)
            addView(Button(this@MainActivity).apply {
                text = "1 · Allow display over other apps"
                setOnClickListener {
                    startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
                }
            })
            addView(Button(this@MainActivity).apply {
                text = "2 · Enable accessibility service"
                setOnClickListener { startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
            })
            addView(Button(this@MainActivity).apply {
                text = "3 · Start (choose \"Entire screen\")"
                setOnClickListener { requestCapture() }
            })
            addView(TextView(this@MainActivity).apply {
                textSize = 13f; setTextColor(Color.GRAY)
                text = "\nIf Android says the accessibility setting is restricted: " +
                    "Settings → Apps → Rhythm Clicker → ⋮ → Allow restricted settings, then retry step 2.\n\n" +
                    "Usage: drag the magenta box over where the pulse flashes and the cyan crosshair " +
                    "over the tap area, press Arm, then start the rhythm in your app. After ≥4 pulses " +
                    "it locks and taps on the beat, continuing after the pulse fades. Use the offset " +
                    "buttons to compensate input latency."
            })
        }
        setContentView(ScrollView(this).apply { addView(col); setBackgroundColor(Color.WHITE) })

        if (Build.VERSION.SDK_INT >= 33) requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
    }

    override fun onResume() {
        super.onResume()
        val overlay = Settings.canDrawOverlays(this)
        val a11y = TapAccessibilityService.instance != null
        fun mark(b: Boolean) = if (b) "✓" else "✗"
        info.text = "\nOverlay permission: ${mark(overlay)}\nAccessibility service: ${mark(a11y)}\n" +
            "Running: ${mark(RhythmService.running)}\n"
    }

    private fun requestCapture() {
        if (!Settings.canDrawOverlays(this)) { info.append("\n→ Do step 1 first."); return }
        val mpm = getSystemService(MediaProjectionManager::class.java)
        @Suppress("DEPRECATION")
        startActivityForResult(mpm.createScreenCaptureIntent(), reqCapture)
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        @Suppress("DEPRECATION")
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode != reqCapture || resultCode != RESULT_OK || data == null) return
        val svc = Intent(this, RhythmService::class.java)
            .putExtra(RhythmService.EXTRA_RESULT_CODE, resultCode)
            .putExtra(RhythmService.EXTRA_DATA, data)
        startForegroundService(svc)
        moveTaskToBack(true)
    }
}
