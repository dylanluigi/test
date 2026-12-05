package com.dylan.rhythmclicker.reflex

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Random
import kotlin.math.sin

/**
 * Seeded synthetic rounds: a "wait" colour (teal, with noise and a slow ±6
 * brightness shimmer) switches to a "go" colour at a random time, then a
 * result screen in a third colour, then back to wait. Repeat.
 */
class ReflexDetectorTest {

    private val teal = doubleArrayOf(20.0, 184.0, 166.0)   // (3,)
    private val go = doubleArrayOf(76.0, 175.0, 80.0)      // (3,) green
    private val result = doubleArrayOf(240.0, 200.0, 60.0) // (3,) yellow

    private fun colour(base: DoubleArray, t: Double, rng: Random) = DoubleArray(3) { i ->
        base[i] + 6.0 * sin(2 * Math.PI * 0.7 * t) + rng.nextGaussian() * 2.0
    }

    @Test
    fun firesOncePerChangeOnFirstChangedFrame() {
        for (seed in 0L until 50L) {
            val rng = Random(seed)
            val det = ReflexDetector().apply { everyChange = false }
            val fps = 60.0
            val nRounds = 5
            // Per round: wait 1–4 s, go 0.3 s, result 0.6 s.
            val changeTimes = ArrayList<Double>()
            var tSeg = 0.0
            val segs = ArrayList<Pair<Double, DoubleArray>>()   // (start time, colour)
            for (r in 0 until nRounds) {
                segs += tSeg to teal; tSeg += 1.0 + 3.0 * rng.nextDouble()
                segs += tSeg to go; changeTimes += tSeg; tSeg += 0.3
                segs += tSeg to result; tSeg += 0.6
            }
            val fires = ArrayList<Double>()
            var j = 0
            var t = 0.0
            while (t < tSeg) {
                while (j + 1 < segs.size && segs[j + 1].first <= t) j++
                if (det.update((t * 1e9).toLong(), colour(segs[j].second, t, rng))) fires += t
                t += 1.0 / fps
            }
            assertEquals("seed=$seed fires=$fires", nRounds, fires.size)
            for (r in 0 until nRounds) {
                val delay = fires[r] - changeTimes[r]
                assertTrue("seed=$seed round=$r delay=$delay", delay >= 0 && delay < 1.0 / fps + 1e-9)
            }
        }
    }

    @Test
    fun noFireWhileColourStaysPut() {
        val rng = Random(42L)
        val det = ReflexDetector()
        var fired = 0
        for (f in 0 until 60 * 30) {                       // 30 s of shimmering teal
            val t = f / 60.0
            if (det.update((t * 1e9).toLong(), colour(teal, t, rng))) fired++
        }
        assertEquals(0, fired)
        assertEquals(ReflexState.WAITING, det.state)
    }

    /** Every-change mode: one tap per jump between any stable colours. */
    @Test
    fun everyChangeFiresOnEachTransition() {
        val palette = arrayOf(teal, go, result, doubleArrayOf(200.0, 40.0, 40.0))
        for (seed in 0L until 50L) {
            val rng = Random(seed)
            val det = ReflexDetector()                       // everyChange = true
            val changes = ArrayList<Double>()
            val colours = ArrayList<DoubleArray>()
            var tSeg = 0.0
            var prev = 0
            colours += palette[0]; changes += 0.0
            for (r in 0 until 12) {
                tSeg += 0.25 + 1.5 * rng.nextDouble()        // each colour shown 0.25–1.75 s
                var nxt = rng.nextInt(palette.size)
                if (nxt == prev) nxt = (nxt + 1) % palette.size
                colours += palette[nxt]; changes += tSeg; prev = nxt
            }
            val end = tSeg + 1.0
            val fires = ArrayList<Double>()
            var j = 0
            var t = 0.0
            while (t < end) {
                while (j + 1 < changes.size && changes[j + 1] <= t) j++
                if (det.update((t * 1e9).toLong(), colour(colours[j], t, rng))) fires += t
                t += 1.0 / 60
            }
            assertEquals("seed=$seed", changes.size - 1, fires.size)
            for (r in 1 until changes.size) {
                val delay = fires[r - 1] - changes[r]
                assertTrue("seed=$seed r=$r delay=$delay", delay >= 0 && delay < 1.0 / 60 + 1e-9)
            }
        }
    }
}
