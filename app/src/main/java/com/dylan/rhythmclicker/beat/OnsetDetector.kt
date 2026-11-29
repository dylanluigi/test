package com.dylan.rhythmclicker.beat

import kotlin.math.max
import kotlin.math.sqrt

/**
 * Streaming visual-onset detector on the mean colour of a screen region.
 *
 * Theory
 * ------
 * Let c_t ∈ R^3 be the mean RGB of the region at frame t. While idle we track a
 * baseline b_t (exponential moving average, EMA) and a noise scale s_t (EMA of
 * the deviation d_t = ‖c_t − b_t‖₂):
 *
 *     b_{t+1} = b_t + α_b (c_t − b_t),     s_{t+1} = s_t + α_s (d_t − s_t)
 *
 * An onset is declared at the first frame where d_t > max(k·s_t, d_min), i.e. a
 * k-sigma excursion from baseline. Using the Euclidean colour distance makes the
 * test polarity- and hue-agnostic (bright flash, dark flash, or colour change).
 * Hysteresis: the pulse is only "released" once d_t falls back below θ_on/2,
 * where θ_on is the threshold that fired it, i.e. the light has returned close
 * to baseline. (Releasing relative to the peak re-triggered on slowly decaying
 * glows, double-counting beats.) A refractory window adds a second guard. Detection is frame-quantised, so the mean
 * detection delay is Δ/2 for frame interval Δ; [BeatTracker] removes that bias.
 *
 * Back-dating: a faint (faded) pulse may only cross the k-sigma threshold a few
 * frames after it actually started, because noise decides which frame wins. On
 * a trigger we walk back through a short history while d stayed above a lower
 * threshold max(thr/2, 3s), and report the earliest such frame as the onset.
 */
class OnsetDetector(
    private val k: Double = 6.0,
    private val dMin: Double = 6.0,
    private val alphaB: Double = 0.05,
    private val alphaS: Double = 0.05,
    private val refractoryNs: Long = 120_000_000L,
    private val warmupNs: Long = 300_000_000L,
    private val maxActiveNs: Long = 1_500_000_000L,
) {
    private val b = DoubleArray(3)          // (3,) baseline colour
    private var s = 1.0                     // scalar noise scale
    private var initialized = false
    private var t0 = 0L
    private var active = false
    private var activeSince = 0L
    private var peak = 0.0
    private var thrOn = 0.0
    private var lastOnset = Long.MIN_VALUE / 2

    // Ring buffer of recent idle frames: (H,) timestamps and deviations.
    private val histT = LongArray(HIST)
    private val histD = DoubleArray(HIST)
    private var histN = 0
    private var histHead = 0

    companion object {
        const val NONE = Long.MIN_VALUE
        private const val HIST = 12
        private const val BACKDATE_MAX_NS = 150_000_000L
    }

    private fun push(t: Long, d: Double) {
        histT[histHead] = t; histD[histHead] = d
        histHead = (histHead + 1) % HIST
        if (histN < HIST) histN++
    }

    fun reset() {
        initialized = false; active = false; s = 1.0; peak = 0.0
        lastOnset = Long.MIN_VALUE / 2; histN = 0; histHead = 0
    }

    private fun dist(c: DoubleArray): Double {
        val d0 = c[0] - b[0]; val d1 = c[1] - b[1]; val d2 = c[2] - b[2]
        return sqrt(d0 * d0 + d1 * d1 + d2 * d2)
    }

    private fun emaBaseline(c: DoubleArray, a: Double) {
        for (i in 0 until 3) b[i] += a * (c[i] - b[i])
    }

    /**
     * @param tNs frame timestamp (ns, monotonic clock)
     * @param c   (3,) mean RGB of the region, components in [0, 255]
     * @return onset time (ns, possibly back-dated) or [NONE]
     */
    fun update(tNs: Long, c: DoubleArray): Long {
        if (!initialized) {
            c.copyInto(b); t0 = tNs; initialized = true
            return NONE
        }
        val d = dist(c)
        if (tNs - t0 < warmupNs) {          // learn baseline + noise first
            emaBaseline(c, 0.2); s += 0.2 * (d - s)
            return NONE
        }
        if (!active) {
            val thr = max(k * s, dMin)
            if (d > thr) {
                if (tNs - lastOnset > refractoryNs) {
                    val onset = backdate(tNs, max(0.5 * thr, 3.0 * s))
                    active = true; activeSince = tNs; peak = d; lastOnset = onset; thrOn = thr
                    histN = 0
                    return onset
                }
                return NONE                 // don't adapt baseline toward a flash
            }
            push(tNs, d)
            emaBaseline(c, alphaB)
            s = max(s + alphaS * (d - s), 0.5)
        } else {
            peak = max(peak, d)
            if (d < 0.5 * thrOn) {
                active = false
            } else if (tNs - activeSince > maxActiveNs) {
                // Permanent scene change: re-baseline instead of sticking "on".
                c.copyInto(b); active = false
            }
        }
        return NONE
    }

    /** Earliest t in the contiguous run of recent frames with d > low. */
    private fun backdate(tNs: Long, low: Double): Long {
        var onset = tNs
        for (j in 1..histN) {
            val idx = (histHead - j + HIST) % HIST
            if (histD[idx] <= low || tNs - histT[idx] > BACKDATE_MAX_NS) break
            if (histT[idx] <= lastOnset) break
            onset = histT[idx]
        }
        return onset
    }
}
