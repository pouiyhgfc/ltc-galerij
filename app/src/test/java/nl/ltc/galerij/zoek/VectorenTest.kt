package nl.ltc.galerij.zoek

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.sqrt
import kotlin.random.Random

class VectorenTest {
    private fun willekeurig(r: Random) = FloatArray(512) { r.nextFloat() - 0.5f }.let { v ->
        val lengte = sqrt(v.sumOf { (it * it).toDouble() }).toFloat()
        FloatArray(512) { v[it] / lengte }
    }

    @Test
    fun inpakkenKostNauwelijksNauwkeurigheid() {
        val r = Random(1)
        val a = willekeurig(r)
        val b = willekeurig(r)
        val vectoren = Vectoren(longArrayOf(7, 9), arrayOf(pakIn(a), pakIn(b)))
        val scores = vectoren.scores(a)
        assertEquals(1f, scores[0], 0.01f)
        var echt = 0f
        for (i in a.indices) echt += a[i] * b[i]
        assertEquals(echt, scores[1], 0.01f)
        assertEquals(a[3], vectoren.uitgepakt(7)!![3], 0.002f)
    }

    @Test
    fun kiestAlleenWatEruitSpringt() {
        val scores = FloatArray(1000) { 0.12f + (it % 10) * 0.005f }
        scores[5] = 0.30f
        scores[50] = 0.27f
        scores[500] = 0.21f
        assertEquals(listOf(5, 50), kiesBeste(scores) { true })
        // binnen een filter telt de beste van dat filter
        assertEquals(listOf(500), kiesBeste(scores) { it >= 100 })
    }

    @Test
    fun nietsAlsNietsLijkt() {
        assertTrue(kiesBeste(FloatArray(1000) { 0.10f + (it % 7) * 0.01f }) { true }.isEmpty())
        assertTrue(kiesBeste(FloatArray(0)) { true }.isEmpty())
    }
}
