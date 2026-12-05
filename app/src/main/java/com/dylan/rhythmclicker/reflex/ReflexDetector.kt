package com.dylan.rhythmclicker.reflex

import kotlin.math.max
import kotlin.math.sqrt

enum class ReflexState { LEARNING, WAITING, FIRED }

/**
 * One-shot colour-change trigger for reaction games ("wait for the colour to
 * change, then tap").
 *
 * Theory
 * ------
 * During LEARNING (the first [learnNs] after arming) we estimate the "wait"
 * colour w ∈ R^3 and a noise scale s from c_t (the region's mean RGB) by EMA.
 * In WAITING we fire on the first frame with
 *
 *     d_t = ‖c_t − w‖₂ > θ,   θ = max(k·s, d_min),
 *
 * a large Euclidean jump in colour space, so it is hue-agnostic (teal → red,
 * green, …) while d_min rejects text/animation flicker. Firing is immediate:
 * there is no confirmation frame, because that would add a whole frame of
 * latency (~16.7 ms at 60 Hz).
 *
 * Re-arming: after firing we stay in FIRED until the colour has been back
 * within θ/2 of w for [rearmNs]. So we tap at most once per wait→change
 * transition, and never because a result screen changed to something else.
 * w is fixed after learning (no drift), so a slowly changing result screen
 * can't become the new "wait" colour.
 *
 * Every-change mode ([everyChange] = true, the default): after firing, the
 * reference w follows the new colour with a fast EMA (β = 0.5, lag ≈ one
 * frame-to-frame step) and re-arms once c has stayed within θ/2 of it for
 * [settleNs]. Every jump of size > θ between stable colours then yields
 * exactly one tap, whatever the colours are.
 */
class ReflexDetector(
    private val k: Double = 8.0,
    private val dMin: Double = 30.0,
    private val learnNs: Long = 150_000_000L,
    private val rearmNs: Long = 120_000_000L,
    private val settleNs: Long = 50_000_000L,
) {
    @Volatile var everyChange: Boolean = true

    @Volatile var state: ReflexState = ReflexState.LEARNING; private set
    @Volatile var fireCount: Int = 0; private set

    private val w = DoubleArray(3)           // (3,) learned wait colour
    private var s = 1.0
    private var t0 = Long.MIN_VALUE
    private var backSince = Long.MIN_VALUE

    val waitColour: DoubleArray get() = w.copyOf()
    val threshold: Double get() = max(k * s, dMin)

    fun reset() {
        state = ReflexState.LEARNING; fireCount = 0; s = 1.0
        t0 = Long.MIN_VALUE; backSince = Long.MIN_VALUE
    }

    private fun dist(c: DoubleArray): Double {
        val a = c[0] - w[0]; val b = c[1] - w[1]; val d = c[2] - w[2]
        return sqrt(a * a + b * b + d * d)
    }

    /**
     * @param tNs frame timestamp (ns)
     * @param c   (3,) mean RGB of the region in [0, 255]
     * @return true iff a tap should be fired now
     */
    fun update(tNs: Long, c: DoubleArray): Boolean {
        when (state) {
            ReflexState.LEARNING -> {
                if (t0 == Long.MIN_VALUE) { c.copyInto(w); t0 = tNs; return false }
                val d = dist(c)
                for (i in 0 until 3) w[i] += 0.2 * (c[i] - w[i])
                s = max(s + 0.2 * (d - s), 0.5)
                if (tNs - t0 >= learnNs) state = ReflexState.WAITING
            }
            ReflexState.WAITING -> {
                if (dist(c) > threshold) {
                    state = ReflexState.FIRED
                    fireCount++
                    backSince = Long.MIN_VALUE
                    if (everyChange) c.copyInto(w)   // new reference = new colour
                    return true
                }
            }
            ReflexState.FIRED -> if (everyChange) {
                val d = dist(c)
                for (i in 0 until 3) w[i] += 0.5 * (c[i] - w[i])
                if (d < 0.5 * threshold) {
                    if (backSince == Long.MIN_VALUE) backSince = tNs
                    if (tNs - backSince >= settleNs) state = ReflexState.WAITING
                } else {
                    backSince = Long.MIN_VALUE
                }
            } else {
                if (dist(c) < 0.5 * threshold) {
                    if (backSince == Long.MIN_VALUE) backSince = tNs
                    if (tNs - backSince >= rearmNs) state = ReflexState.WAITING
                } else {
                    backSince = Long.MIN_VALUE
                }
            }
        }
        return false
    }
}
