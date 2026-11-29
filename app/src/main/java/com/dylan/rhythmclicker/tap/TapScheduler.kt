package com.dylan.rhythmclicker.tap

import android.os.Process
import com.dylan.rhythmclicker.beat.BeatTracker
import java.util.concurrent.locks.LockSupport
import kotlin.math.min

/**
 * Fires taps on the beat grid with sub-millisecond release accuracy.
 *
 * Strategy: coarse-sleep (parkNanos) in ≤ 20 ms slices, re-querying the tracker
 * each slice so refinements of (φ, T) are picked up, then busy-wait the last
 * ~2 ms on System.nanoTime(). Sleep alone has ~1–4 ms OS jitter; the final
 * spin removes it at negligible CPU cost (one short spin per beat).
 */
class TapScheduler(
    private val tracker: BeatTracker,
    private val onTap: (targetNs: Long) -> Unit,
) : Thread("tap-scheduler") {

    @Volatile var running = true
    @Volatile var offsetNs: Long = 0L
    @Volatile var tapCount: Int = 0; private set
    @Volatile var lastLatenessNs: Long = 0L; private set

    private var lastTapNs = Long.MIN_VALUE / 4

    fun resetCount() { tapCount = 0; lastTapNs = Long.MIN_VALUE / 4 }

    override fun run() {
        try { Process.setThreadPriority(Process.THREAD_PRIORITY_URGENT_DISPLAY) } catch (_: Exception) {
            try { Process.setThreadPriority(Process.THREAD_PRIORITY_DISPLAY) } catch (_: Exception) {}
        }
        // Must stay below spinNs + 1 ms, otherwise a re-plan after the last
        // coarse sleep would skip the imminent beat.
        val leadNs = 500_000L
        val spinNs = 2_000_000L
        val sliceNs = 20_000_000L
        while (running) {
            val now = System.nanoTime()
            val t = tracker.nextTapTime(now + leadNs, lastTapNs, offsetNs)
            if (t == null) { LockSupport.parkNanos(5_000_000L); continue }
            val wait = t - now
            if (wait > spinNs + 1_000_000L) {
                LockSupport.parkNanos(min(wait - spinNs, sliceNs))
                continue                              // re-plan with the latest fit
            }
            while (System.nanoTime() < t) { /* spin */ }
            lastLatenessNs = System.nanoTime() - t
            onTap(t)
            lastTapNs = t
            tapCount++
        }
    }
}
