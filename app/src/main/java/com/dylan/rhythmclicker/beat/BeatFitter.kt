package com.dylan.rhythmclicker.beat

import kotlin.math.abs
import kotlin.math.sqrt

/**
 * Result of a beat-grid fit. All times are in nanoseconds on the monotonic clock.
 *
 * @property phi      time of beat label 0
 * @property period   beat period T
 * @property residSd  residual standard deviation s (ddof = 2)
 * @property nInliers M, number of onsets used in the final fit
 * @property nBar     mean beat label of the inliers
 * @property sNN      Σ (n_i − n̄)²
 */
data class BeatFit(
    val phi: Double,
    val period: Double,
    val residSd: Double,
    val nInliers: Int,
    val nBar: Double,
    val sNN: Double,
) {
    fun beatTime(k: Double): Double = phi + k * period

    /** OLS prediction s.d. at label k: s·sqrt(1/M + (k − n̄)² / S_nn). */
    fun predictionSd(k: Double): Double =
        residSd * sqrt(1.0 / nInliers + (k - nBar) * (k - nBar) / sNN)

    val bpm: Double get() = 60e9 / period
}

/**
 * Least-squares fit of an isochronous beat grid to onset times.
 *
 * Theory
 * ------
 * Model: o_i = φ + n_i·T + ε_i, with ε_i i.i.d. zero-mean noise (frame
 * quantisation ≈ U(−Δ/2, Δ/2), so σ ≈ Δ/√12 ≈ 4.8 ms at 60 Hz) and integer
 * beat labels n_i. Given labels, the OLS solution is
 *
 *     T = Σ(n_i − n̄)(o_i − ō) / Σ(n_i − n̄)²,     φ = ō − T·n̄.
 *
 * Labels are latent, so we alternate: n_i = round((o_i − o_ref)/T) starting from
 * T₀ = median(Δo) (robust to a missed or spurious pulse), refit, and reject
 * onsets with |residual| ≥ λ·T as outliers. A few iterations converge since the
 * labelling is exact once |T̂ − T|·n_max < T/2.
 *
 * Extrapolating k beats ahead has variance s²(1/M + (k − n̄)²/S_nn), so the
 * drift grows linearly in k; more visible pulses shrink it as O(M^{-3/2}).
 */
object BeatFitter {

    fun fit(onsets: DoubleArray, iters: Int = 3, outlierFrac: Double = 0.25): BeatFit? {
        val n = onsets.size                                   // N
        if (n < 3) return null
        val diffs = DoubleArray(n - 1) { onsets[it + 1] - onsets[it] }   // (N−1,)
        var period = median(diffs)
        if (period <= 0.0) return null

        val mask = BooleanArray(n) { true }                   // (N,) inlier mask
        val labels = DoubleArray(n)                           // (N,) beat labels n_i
        var phi = 0.0
        var nBar = 0.0
        var sNN = 0.0

        for (iter in 0 until iters) {
            val m = mask.count { it }
            if (m < 3) return null
            val ref = onsets[mask.indexOfFirst { it }]        // anchor on first inlier
            for (i in 0 until n) labels[i] = Math.rint((onsets[i] - ref) / period)

            var sumN = 0.0; var sumO = 0.0
            for (i in 0 until n) if (mask[i]) { sumN += labels[i]; sumO += onsets[i] }
            nBar = sumN / m
            val oBar = sumO / m

            var snn = 0.0; var snt = 0.0
            for (i in 0 until n) if (mask[i]) {
                val dn = labels[i] - nBar
                snn += dn * dn
                snt += dn * (onsets[i] - oBar)
            }
            if (snn <= 0.0) return null
            period = snt / snn
            if (period <= 0.0) return null
            phi = oBar - period * nBar
            sNN = snn

            for (i in 0 until n) mask[i] = abs(onsets[i] - (phi + labels[i] * period)) < outlierFrac * period
        }

        val m = mask.count { it }
        if (m < 3) return null
        var ss = 0.0
        for (i in 0 until n) if (mask[i]) {
            val r = onsets[i] - (phi + labels[i] * period)
            ss += r * r
        }
        val residSd = if (m > 2) sqrt(ss / (m - 2)) else Double.NaN
        return BeatFit(phi, period, residSd, m, nBar, sNN)
    }

    internal fun median(x: DoubleArray): Double {
        val s = x.sortedArray()
        val h = s.size / 2
        return if (s.size % 2 == 1) s[h] else 0.5 * (s[h - 1] + s[h])
    }
}
