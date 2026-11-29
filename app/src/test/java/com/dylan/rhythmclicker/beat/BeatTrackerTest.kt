package com.dylan.rhythmclicker.beat

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Random
import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.sqrt

/**
 * Seeded synthetic tests mirroring proto/beat_proto.py: fading flashes at
 * t_n = φ + nT rendered at ~60 Hz with frame jitter and RGB noise.
 */
class BeatTrackerTest {

    private data class Sim(val frames: LongArray, val rgb: Array<DoubleArray>, val phiNs: Double, val periodNs: Double)

    private fun simulate(
        seed: Long, bpm: Double, fps: Double = 60.0, nVisible: Int = 8,
        durS: Double = 12.0, noise: Double = 2.0, fade: Double = 0.75,
    ): Sim {
        val rng = Random(seed)
        val periodNs = 60e9 / bpm
        val phiNs = 0.3e9 + rng.nextDouble() * periodNs
        val nF = (durS * fps).toInt()
        val frames = LongArray(nF) { (it * 1e9 / fps + rng.nextGaussian() * 2e6).toLong() }  // (F,)
        frames.sort()
        val base = doubleArrayOf(30.0, 30.0, 40.0)        // (3,)
        val dir = doubleArrayOf(1.0, 0.9, 0.2)            // (3,) flash colour direction
        val flashNs = 100e6
        val rgb = Array(nF) { j ->                         // (F, 3)
            var lvl = 0.0
            for (n in 0 until nVisible) {
                val b = phiNs + n * periodNs
                if (frames[j] >= b && frames[j] < b + flashNs) lvl += 120.0 * fade.pow(n)
            }
            DoubleArray(3) { c -> base[c] + lvl * dir[c] + rng.nextGaussian() * noise }
        }
        return Sim(frames, rgb, phiNs, periodNs)
    }

    @Test
    fun fitterRecoversExactGrid() {
        val period = 500e6
        val onsets = DoubleArray(6) { 1e9 + it * period }.also { it[3] += 2e6 }
        val f = BeatFitter.fit(onsets)
        assertNotNull(f)
        assertEquals(period, f!!.period, 1e6)
        assertEquals(6, f.nInliers)
    }

    @Test
    fun fitterSurvivesMissedAndSpuriousOnset() {
        val period = 400e6
        // beats 0..7 with beat 3 missing and a spurious onset at 2.4 T
        val onsets = doubleArrayOf(0.0, 1.0, 2.0, 2.4, 4.0, 5.0, 6.0, 7.0).map { 1e9 + it * period }.toDoubleArray()
        val f = BeatFitter.fit(onsets)
        assertNotNull(f)
        assertEquals(period, f!!.period, 0.5e6)
        assertEquals(7, f.nInliers)
    }

    @Test
    fun trackerLocksAndFreeRunsAcrossTempi() {
        for (bpm in doubleArrayOf(60.0, 100.0, 128.0, 174.0)) {
            val phaseErr = ArrayList<Double>()
            val periodErr = ArrayList<Double>()
            for (seed in 0L until 50L) {
                val sim = simulate(seed, bpm)
                val tr = BeatTracker(onsetBiasNs = (0.5e9 / 60.0).toLong())
                tr.arm()
                for (j in sim.frames.indices) tr.onFrame(sim.frames[j], sim.rgb[j])

                assertEquals("bpm=$bpm seed=$seed", TrackState.FREE_RUNNING, tr.state)
                val f = tr.fit!!
                periodErr += abs(f.period - sim.periodNs)

                val k = Math.rint((f.phi - sim.phiNs) / sim.periodNs)
                phaseErr += f.phi - (sim.phiNs + k * sim.periodNs)
            }
            val mean = phaseErr.average()
            val sd = sqrt(phaseErr.sumOf { (it - mean) * (it - mean) } / (phaseErr.size - 1))
            // Statistical bounds, not per-seed: when T is a whole number of frames
            // (60 BPM @ 60 Hz) quantisation errors are correlated across beats,
            // so single seeds can tilt T by ~3 ms with only 7–8 visible pulses.
            assertTrue("bpm=$bpm mean|dT|=${periodErr.average() / 1e6}ms", periodErr.average() < 1.5e6)
            assertTrue("bpm=$bpm max|dT|=${periodErr.max() / 1e6}ms", periodErr.max() < 5e6)
            // Half-frame bias removed → residual bias of a few ms (absorbed by the
            // user offset); spread ≈ frame/√12.
            assertTrue("bpm=$bpm bias=${mean / 1e6}ms", abs(mean) < 5e6)
            assertTrue("bpm=$bpm sd=${sd / 1e6}ms", sd < 6e6)
        }
    }

    /** Slowly decaying glow (τ = 0.25·T): must give one onset per beat, not two. */
    @Test
    fun decayingGlowIsNotDoubleCounted() {
        for (bpm in doubleArrayOf(54.0, 108.0)) {
            for (seed in 0L until 20L) {
                val rng = Random(seed)
                val periodNs = 60e9 / bpm
                val phiNs = 0.3e9 + rng.nextDouble() * periodNs
                val nF = (14.0 * 60).toInt()
                val frames = LongArray(nF) { (it * 1e9 / 60 + rng.nextGaussian() * 2e6).toLong() }.also { it.sort() }
                val tr = BeatTracker(onsetBiasNs = 8_333_333L)
                tr.arm()
                for (t in frames) {
                    var lvl = 0.0                                   // glow level at frame t
                    for (n in 0 until 8) {
                        val dt = t - (phiNs + n * periodNs)
                        if (dt >= 0 && dt < 0.9 * periodNs) lvl += 120.0 * 0.8.pow(n) * Math.exp(-dt / (0.25 * periodNs))
                    }
                    val rgb = doubleArrayOf(                        // (3,)
                        30 + lvl + rng.nextGaussian() * 2, 30 + 0.9 * lvl + rng.nextGaussian() * 2,
                        40 + 0.2 * lvl + rng.nextGaussian() * 2,
                    )
                    tr.onFrame(t, rgb)
                }
                val f = tr.fit
                assertNotNull("bpm=$bpm seed=$seed no fit", f)
                assertEquals("bpm=$bpm seed=$seed", bpm, f!!.bpm, 1.0)
                assertTrue("bpm=$bpm seed=$seed onsets=${tr.onsetCount}", tr.onsetCount <= 8)
            }
        }
    }

    @Test
    fun nextTapTimeIsOnGridAndMonotone() {
        val sim = simulate(7L, 120.0)
        val tr = BeatTracker(onsetBiasNs = 8_333_333L)
        tr.arm()
        for (j in sim.frames.indices) tr.onFrame(sim.frames[j], sim.rgb[j])
        val f = tr.fit!!
        var last = Long.MIN_VALUE / 4
        var now = 6_000_000_000L
        repeat(10) {
            val t = tr.nextTapTime(now, last, 0L)!!
            assertTrue(t >= now)
            val r = (t - f.phi) / f.period
            assertEquals(Math.rint(r), r, 1e-6)
            assertTrue(t - last > 0.5 * f.period || last < 0)
            last = t; now = t + 1
        }
    }
}
