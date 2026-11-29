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
 * Hysteresis: the pulse is "released" once d_t < ρ·peak, and a refractory
 * window prevents double triggers. Detection is frame-quantised, so the mean
 * detection delay is Δ/2 for frame interval Δ; [BeatTracker] removes that bias.
 */
class OnsetDetector(
    private val k: Double = 6.0,
    private val dMin: Double = 6.0,
    private val alphaB: Double = 0.05,
    private val alphaS: Double = 0.05,
    private val releaseFrac: Double = 0.5,
    private val refractoryNs: Long = 80_000_000L,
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
    private var lastOnset = Long.MIN_VALUE / 2

    fun reset() {
        initialized = false; active = false; s = 1.0; peak = 0.0
        lastOnset = Long.MIN_VALUE / 2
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
     * @return true iff this frame is a pulse onset
     */
    fun update(tNs: Long, c: DoubleArray): Boolean {
        if (!initialized) {
            c.copyInto(b); t0 = tNs; initialized = true
            return false
        }
        val d = dist(c)
        if (tNs - t0 < warmupNs) {          // learn baseline + noise first
            emaBaseline(c, 0.2); s += 0.2 * (d - s)
            return false
        }
        if (!active) {
            val thr = max(k * s, dMin)
            if (d > thr) {
                if (tNs - lastOnset > refractoryNs) {
                    active = true; activeSince = tNs; peak = d; lastOnset = tNs
                    return true
                }
                return false                // don't adapt baseline toward a flash
            }
            emaBaseline(c, alphaB)
            s = max(s + alphaS * (d - s), 0.5)
        } else {
            peak = max(peak, d)
            if (d < releaseFrac * peak) {
                active = false
            } else if (tNs - activeSince > maxActiveNs) {
                // Permanent scene change: re-baseline instead of sticking "on".
                c.copyInto(b); active = false
            }
        }
        return false
    }
}
