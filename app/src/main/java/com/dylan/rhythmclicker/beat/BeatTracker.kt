package com.dylan.rhythmclicker.beat

import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min

enum class TrackState { IDLE, LISTENING, LOCKED, FREE_RUNNING }

/**
 * Turns per-frame colour samples into a beat grid and future tap times.
 *
 * States:
 *  - LISTENING:    collecting onsets until a fit with ≥ minOnsets inliers and a
 *                  small residual exists.
 *  - LOCKED:       pulse still visible; on-grid onsets (|r| < min(T/4,
 *                  max(4σ, 25 ms))) refine the fit, off-grid ones are ignored.
 *  - FREE_RUNNING: no onset for > 2.5·T (the pulse faded); the last fit is
 *                  extrapolated and further onsets are ignored, so feedback
 *                  flashes from the app under test can't drag the grid.
 *
 * Thread-safety: onFrame() runs on the capture thread and nextTapTime() on the
 * tap thread; both are synchronized on this object.
 *
 * @param onsetBiasNs mean detection delay subtracted from each onset (Δ/2 for a
 *                    display refreshing every Δ).
 */
class BeatTracker(
    private val onsetBiasNs: Long,
    private val minOnsets: Int = 4,
    private val maxOnsets: Int = 32,
    private val minPeriodNs: Double = 200e6,    // 300 BPM
    private val maxPeriodNs: Double = 2_000e6,  // 30 BPM
    private val detector: OnsetDetector = OnsetDetector(),
) {
    @Volatile var state: TrackState = TrackState.IDLE; private set
    @Volatile var fit: BeatFit? = null; private set
    @Volatile var onsetCount: Int = 0; private set
    @Volatile var refine: Boolean = true
    /** Tap period = detected period × multiplier (2 = every other flash, ½ = double time). */
    @Volatile var beatMultiplier: Double = 1.0

    private val onsets = ArrayDeque<Double>()   // (≤ maxOnsets,) accepted onsets, ns
    private var lastOnsetNs = 0L

    @Synchronized fun arm() {
        detector.reset(); onsets.clear(); fit = null; onsetCount = 0
        state = TrackState.LISTENING
    }

    @Synchronized fun stop() { state = TrackState.IDLE }

    /** @param rgb (3,) mean RGB of the sense region at frame time tNs. */
    @Synchronized fun onFrame(tNs: Long, rgb: DoubleArray) {
        if (state == TrackState.IDLE) return
        val onsetNs = detector.update(tNs, rgb)

        val f = fit
        if (state == TrackState.LOCKED && f != null && tNs - lastOnsetNs > 2.5 * f.period) {
            state = TrackState.FREE_RUNNING
        }
        if (onsetNs == OnsetDetector.NONE) return
        onsetCount++
        val o = (onsetNs - onsetBiasNs).toDouble()

        when (state) {
            TrackState.LISTENING -> { accept(o, tNs); tryFit() }
            TrackState.LOCKED -> {
                if (f == null) return
                // Gate: within ~4σ of the grid (≥ 25 ms), never beyond T/4.
                val gate = min(0.25 * f.period, max(4.0 * f.residSd, 25e6))
                val k = Math.rint((o - f.phi) / f.period)
                if (abs(o - f.beatTime(k)) < gate) {
                    lastOnsetNs = tNs           // still visible: stay LOCKED
                    if (refine) { accept(o, tNs); tryFit() }
                }
            }
            else -> Unit
        }
    }

    private fun accept(o: Double, tNs: Long) {
        onsets.addLast(o)
        while (onsets.size > maxOnsets) onsets.removeFirst()
        lastOnsetNs = tNs
    }

    private fun tryFit() {
        if (onsets.size < minOnsets) return
        val f = BeatFitter.fit(onsets.toDoubleArray()) ?: return
        val ok = f.nInliers >= minOnsets &&
            f.period in minPeriodNs..maxPeriodNs &&
            f.residSd < max(0.06 * f.period, 8e6)
        if (ok) {
            fit = f
            if (state == TrackState.LISTENING) state = TrackState.LOCKED
        }
    }

    /**
     * Earliest grid time t = φ + kT + offset with t ≥ notBeforeNs and
     * t ≥ lastTapNs + T/2 (so a refit can't cause a double tap).
     */
    @Synchronized fun nextTapTime(notBeforeNs: Long, lastTapNs: Long, offsetNs: Long): Long? {
        if (state != TrackState.LOCKED && state != TrackState.FREE_RUNNING) return null
        val f = fit ?: return null
        val p = f.period * beatMultiplier
        val after = max(notBeforeNs.toDouble(), lastTapNs + 0.5 * p)
        val k = ceil((after - offsetNs - f.phi) / p)
        return (f.phi + k * p + offsetNs).toLong()
    }
}
