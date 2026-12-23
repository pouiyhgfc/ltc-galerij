package nl.ltc.galerij.bewerk

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime

class KopieBewaarderTest {
    private val nu = LocalDateTime.of(2026, 12, 23, 3, 5, 9)

    @Test
    fun kopieNaamHoudtStamEnWordtJpg() {
        assertEquals("IMG_1_bewerkt_20261223_030509.jpg", kopieNaam("IMG_1.HEIC", nu))
        assertEquals("a.b_bewerkt_20261223_030509.jpg", kopieNaam("a.b.png", nu))
        assertEquals("foto_bewerkt_20261223_030509.jpg", kopieNaam(".jpg", nu))
    }

    @Test
    fun kopieKomtNooitInFotobibliotheek() {
        assertEquals("Pictures/LTC Bewerkt", KOPIE_MAP)
    }

    @Test
    fun legeOfOnzinnigeExifDatumTeltNiet() {
        assertTrue(isGeldigeExifDatum("2026:12:22 16:38:00"))
        assertFalse(isGeldigeExifDatum(null))
        assertFalse(isGeldigeExifDatum(""))
        assertFalse(isGeldigeExifDatum("0000:00:00 00:00:00"))
        assertFalse(isGeldigeExifDatum("    :  :     :  :  "))
    }
}
