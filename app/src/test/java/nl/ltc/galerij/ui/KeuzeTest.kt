package nl.ltc.galerij.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class KeuzeTest {
    @Test
    fun beginStartKiezenEnVoegtToeZonderTeWissen() {
        val eerste = Keuze.LEEG.begin(1L)
        assertTrue(eerste.actief)
        assertEquals(setOf(1L), eerste.ids)

        val nogEens = eerste.begin(1L)
        assertEquals(setOf(1L), nogEens.ids)

        val tweede = nogEens.begin(2L)
        assertEquals(setOf(1L, 2L), tweede.ids)
    }

    @Test
    fun tikZetAanEnUitEnStoptBijLaatste() {
        // niet actief: tik doet niets
        assertEquals(Keuze.LEEG, Keuze.LEEG.tik(1L))

        val metEen = Keuze.LEEG.begin(1L)
        val metTwee = metEen.tik(2L)
        assertEquals(setOf(1L, 2L), metTwee.ids)
        assertTrue(2L in metTwee)
        assertFalse(3L in metTwee)

        val terugNaarEen = metTwee.tik(1L)
        assertEquals(setOf(2L), terugNaarEen.ids)
        assertTrue(terugNaarEen.actief)

        val leeg = terugNaarEen.tik(2L)
        assertFalse(leeg.actief)
        assertEquals(0, leeg.aantal)
    }

    @Test
    fun stopEnVerwijder() {
        val keuze = Keuze(setOf(1L, 2L, 3L))
        assertEquals(Keuze.LEEG, keuze.stop())
        assertFalse(keuze.stop().actief)

        val deelWeg = keuze.verwijder(setOf(1L, 3L))
        assertEquals(Keuze(setOf(2L)), deelWeg)
        assertTrue(deelWeg.actief)

        val allesWeg = deelWeg.verwijder(setOf(2L, 99L))
        assertFalse(allesWeg.actief)
        assertEquals(Keuze.LEEG, allesWeg)
    }

    @Test
    fun magDelenGrenswaarden() {
        assertFalse(magDelen(0))
        assertTrue(magDelen(1))
        assertTrue(magDelen(100))
        assertFalse(magDelen(101))
    }

    @Test
    fun deelMimePerSoort() {
        assertEquals("image/jpeg", deelMime(listOf("image/jpeg")))
        assertEquals("image/jpeg", deelMime(listOf("image/jpeg", "image/jpeg")))
        assertEquals("image/*", deelMime(listOf("image/jpeg", "image/png")))
        assertEquals("video/*", deelMime(listOf("video/mp4", "video/quicktime")))
        assertEquals("*/*", deelMime(listOf("image/jpeg", "video/mp4")))
        assertEquals("*/*", deelMime(emptyList()))
        assertEquals("*/*", deelMime(listOf("", "  ")))
    }
}
