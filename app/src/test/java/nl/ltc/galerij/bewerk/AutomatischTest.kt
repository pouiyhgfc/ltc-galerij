package nl.ltc.galerij.bewerk

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AutomatischTest {
    /** licht, contrast, schaduw, hooglicht, warmte */
    private fun controleer(naam: String, licht: Float, contrast: Float, schaduw: Float, hooglicht: Float, warmte: Float) {
        val w = laptopRecept(controlebeeld(naam), BEELD_BREEDTE, BEELD_HOOGTE)
        if (!w.alGoed) assertEquals(naam, w, bepaalAuto(controlebeeld(naam), BEELD_BREEDTE, BEELD_HOOGTE))
        assertEquals("$naam licht", licht, w.licht, MARGE)
        assertEquals("$naam contrast", contrast, w.contrast, MARGE)
        assertEquals("$naam schaduw", schaduw, w.schaduw, MARGE)
        assertEquals("$naam hooglicht", hooglicht, w.hooglicht, MARGE)
        assertEquals("$naam warmte", warmte, w.warmte, MARGE)
    }

    @Test
    fun goedeFotosVindtDeLaptopGoedEnFristDeTelefoonLichtOp() {
        for (naam in listOf("goed", "zonsondergang")) {
            val beeld = controlebeeld(naam)
            assertTrue(naam, laptopRecept(beeld, BEELD_BREEDTE, BEELD_HOOGTE).alGoed)
            val w = bepaalAuto(beeld, BEELD_BREEDTE, BEELD_HOOGTE)
            assertTrue(naam, w.contrast in 0.08f..0.16f && w.licht in 0.02f..0.04f && w.schaduw in 0.06f..0.12f)
            assertEquals(naam, 0f, w.warmte, 0f)
        }
    }

    @Test
    fun opfrissenIsZachterAlsErAndersWitUitbijt() {
        // een lichte foto: alles tussen 200 en 252
        val licht = IntArray(160 * 120) { i -> (200 + i % 53).let { (0xFF shl 24) or (it shl 16) or (it shl 8) or it } }
        val donker = IntArray(160 * 120) { i -> (20 + i % 150).let { (0xFF shl 24) or (it shl 16) or (it shl 8) or it } }
        assertEquals(0.16f, frisOp(donker).contrast, 0f)
        assertEquals(0.08f, frisOp(licht).contrast, 0f)
    }

    @Test
    fun donkerEnTegenlicht() {
        controleer("te_donker", 0.72f, 0f, 0.10f, 0.79f, 0f)
        controleer("avond_met_lampen", 0.99f, -0.26f, -0.41f, 0.09f, 0f)
        controleer("tegenlicht", -0.29f, 0.17f, 1f, 0.09f, 0f)
    }

    @Test
    fun heiigEnFlets() {
        controleer("heiig", 0f, 0.35f, -1f, -0.24f, 0f)
        controleer("flets", 0f, 0.92f, -0.08f, 0.08f, 0f)
    }

    @Test
    fun kleurzweemEnEgaleLucht() {
        controleer("blauwe_zweem", 0f, 0f, 0f, 0f, 0.39f)
        controleer("egale_lucht", 0f, 0f, 0f, 0f, 0.07f)
    }

    @Test
    fun documentMetVeelPuurWitGaatGoed() {
        val document = IntArray(160 * 120) { if (it % 12 == 0) 0xFF0D0D0D.toInt() else -1 }
        assertTrue(laptopRecept(document, 160, 120).alGoed)
        assertTrue(bepaalAuto(document, 160, 120).contrast > 0f)
    }

    @Test
    fun leegOfHeelKleinBeeldGaatGoed() {
        assertTrue(bepaalAuto(IntArray(0), 0, 0).alGoed)
        bepaalAuto(IntArray(1) { -1 }, 1, 1)
        bepaalAuto(IntArray(2) { 0xFF000000.toInt() }, 2, 1)
    }

    @Test
    fun autoLaatEenEigenKleurStaan() {
        val waarden = AutoWaarden(licht = 0.4f, warmte = 0.2f)
        val eigen = Bewerking(kleur = 0.35f)
        val aan = eigen.metAuto(waarden, 1f)
        assertEquals(0.35f, aan.kleur, 0f)
        assertEquals(0.4f, aan.licht, 0f)
        assertEquals(eigen, aan.metAuto(waarden, 0f))
    }

    @Test
    fun sterkteNulIsWeerHetOrigineel() {
        val gedraaid = Bewerking(kwartslagen = 1, hoek = 3f)
        val waarden = AutoWaarden(licht = 0.4f, contrast = -0.1f, schaduw = 0.3f, hooglicht = -0.2f, warmte = -0.1f)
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

private const val MARGE = 0.02f
