package nl.ltc.galerij.zoek

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.sqrt
import kotlin.random.Random

class VectorenTest {
    private fun willekeurig(r: Random) = FloatArray(VECTOR_LENGTE) { r.nextFloat() - 0.5f }.let { v ->
        val lengte = sqrt(v.sumOf { (it * it).toDouble() }).toFloat()
        FloatArray(VECTOR_LENGTE) { v[it] / lengte }
    }

    @Test
    fun inpakkenKostNauwelijksNauwkeurigheid() {
        val r = Random(1)
        val a = willekeurig(r)
        val b = willekeurig(r)
        val vectoren = Vectoren(longArrayOf(7, 9), listOf(losseBeelden(pakIn(a)), losseBeelden(pakIn(b))))
        val scores = vectoren.scores(a)
        assertEquals(1f, scores[0], 0.01f)
        var echt = 0f
        for (i in a.indices) echt += a[i] * b[i]
        assertEquals(echt, scores[1], 0.01f)
        assertEquals(a[3], vectoren.uitgepakt(7)!![3], 0.002f)
    }

    @Test
    fun bijEenVideoTeltHetBesteBeeld() {
        val r = Random(2)
        val a = willekeurig(r)
        val b = willekeurig(r)
        val video = losseBeelden(pakIn(a) + pakIn(b))
        assertEquals(2, video.size)
        assertEquals(1f, Vectoren(longArrayOf(1), listOf(video)).scores(b)[0], 0.01f)
        assertEquals(1, aantalBeelden(isVideo = true, duurMs = 4_000))
        assertEquals(5, aantalBeelden(isVideo = true, duurMs = 600_000))
        assertEquals(1, aantalBeelden(isVideo = false, duurMs = null))
    }

    @Test
    fun kiestAlleenWatEruitSpringt() {
        val scores = FloatArray(1000) { 0.01f + (it % 10) * 0.002f }
        scores[5] = 0.13f
        scores[50] = 0.11f
        scores[500] = 0.09f
        assertEquals(listOf(5, 50), kiesBeste(scores) { true }.take(2))
        // binnen een filter telt de beste van dat filter
        assertEquals(listOf(500), kiesBeste(scores) { it >= 100 })
    }

    @Test
    fun nietsAlsNietsLijkt() {
        assertTrue(kiesBeste(FloatArray(1000) { 0.02f + (it % 7) * 0.003f }) { true }.isEmpty())
        assertTrue(kiesBeste(FloatArray(0)) { true }.isEmpty())
    }
}
