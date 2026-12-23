package nl.ltc.galerij.bewerk

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AutomatischTest {
    private fun kleur(r: Float, g: Float = r, b: Float = r): Int {
        fun deel(v: Float) = (v.coerceIn(0f, 1f) * 255f + 0.5f).toInt()
        return (0xFF shl 24) or (deel(r) shl 16) or (deel(g) shl 8) or deel(b)
    }

    /** verloop van [van] naar [tot] */
    private fun verloop(van: Float, tot: Float, r: Float = 1f, b: Float = 1f) = IntArray(10_000) { i ->
        val y = van + (tot - van) * i / 9_999f
        kleur(y * r, y, y * b)
    }

    @Test
    fun goedeFotoVerandertNauwelijks() {
        val w = bepaalAuto(verloop(0.02f, 0.97f))
        listOf(w.licht, w.contrast, w.schaduw, w.hooglicht, w.warmte).forEach { assertEquals(0f, it, 0.2f) }
    }

    @Test
    fun donkereFotoWordtLichter() {
        val w = bepaalAuto(verloop(0.02f, 0.5f))
        assertTrue(w.licht > 0.4f)
        assertTrue(w.schaduw >= 0f)
    }

    @Test
    fun nachtfotoBlijftDonkerderDanDagfoto() {
        // bijna alles zwart, een paar lampen
        val nacht = IntArray(10_000) { if (it % 50 == 0) kleur(1f) else kleur(0.03f) }
        assertTrue(bepaalAuto(nacht).schaduw < 0.25f)
        assertTrue(bepaalAuto(nacht).licht < 0.2f)
    }

    @Test
    fun fletseFotoKrijgtContrast() {
        assertTrue(bepaalAuto(verloop(0.3f, 0.75f)).contrast > 0.4f)
    }

    @Test
    fun documentHoudtZijnWit() {
        val document = IntArray(10_000) { if (it % 12 == 0) kleur(0.05f) else kleur(1f) }
        val w = bepaalAuto(document)
        assertEquals(0f, w.hooglicht, 0f)
        assertTrue(w.schaduw <= 0.1f)
    }

    @Test
    fun blauweZweemWordtWarmerEnZonsondergangBlijft() {
        assertTrue(bepaalAuto(verloop(0.1f, 0.9f, r = 0.88f, b = 1.05f)).warmte > 0.05f)
        assertEquals(0f, bepaalAuto(verloop(0.1f, 0.6f, r = 1.6f, b = 0.4f)).warmte, 0f)
    }

    @Test
    fun sterkteNulIsWeerHetOrigineel() {
        val gedraaid = Bewerking(kwartslagen = 1, hoek = 3f)
        val waarden = AutoWaarden(licht = 0.4f, contrast = -0.1f, schaduw = 0.3f, hooglicht = -0.2f, kleur = 0.1f, warmte = -0.1f)
        val half = gedraaid.metAuto(waarden, 0.5f)
        assertEquals(0.2f, half.licht, 0.001f)
        assertEquals(1, half.kwartslagen)
        assertEquals(gedraaid, half.metAuto(waarden, 0f))
    }

    @Test
    fun krommeLooptAltijdOpEnHoudtZwartEnWit() {
        for (s in listOf(-1f, -0.5f, 0f, 0.5f, 1f)) for (h in listOf(-1f, -0.5f, 0f, 0.5f, 1f)) {
            val b = Bewerking(schaduw = s, hooglicht = h)
            assertEquals(0f, b.toon(0f), 0.0001f)
            assertEquals(1f, b.toon(1f), 0.0001f)
            var vorige = 0f
            for (i in 1..100) {
                val nu = b.toon(i / 100f)
                assertTrue("schaduw $s hooglicht $h bij $i", nu > vorige)
                vorige = nu
            }
        }
    }
}
