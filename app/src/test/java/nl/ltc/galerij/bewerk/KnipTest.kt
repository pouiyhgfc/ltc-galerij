package nl.ltc.galerij.bewerk

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class KnipTest {
    private val duur = 10_000L

    @Test
    fun beginBlijftVoorHetEind() {
        assertEquals(0L, Knip().zetBegin(-50, duur).beginMs)
        assertEquals(duur - KORTSTE_MS, Knip().zetBegin(99_000, duur).beginMs)
        assertEquals(4_500L, Knip(eindMs = 5_000).zetBegin(4_900, duur).beginMs)
    }

    @Test
    fun eindBlijftNaHetBegin() {
        assertEquals(3_500L, Knip(beginMs = 3_000).zetEind(100, duur).eindMs)
        assertEquals(TOT_EIND, Knip(eindMs = 4_000).zetEind(duur + 5, duur).eindMs)
        assertEquals(duur, Knip().eind(duur))
    }

    @Test
    fun heelKorteVideoGaatNietMis() {
        assertEquals(0L, Knip().zetBegin(200, 300).beginMs)
        assertEquals(TOT_EIND, Knip().zetEind(100, 300).eindMs)
    }

    @Test
    fun ingekort() {
        assertFalse(Knip(geluid = false).isIngekort)
        assertTrue(Knip(beginMs = 1).isIngekort)
        assertTrue(Knip(eindMs = 900).isIngekort)
    }

    @Test
    fun tijdMetTienden() {
        assertEquals("0:03,2", knipTijd(3_250))
        assertEquals("12:05,0", knipTijd(725_000))
        assertEquals("1:00:00,1", knipTijd(3_600_100))
    }

    @Test
    fun maatNaDraaienEnBijsnijden() {
        val b = Bewerking(kwartslagen = 1, uitsnede = Uitsnede(0f, 0f, 0.5f, 1f))
        assertEquals(540f to 1920f, b.vormMaat(1920, 1080))
        assertEquals(1080f to 1920f, Bewerking().vormMaat(1080, 1920))
        assertEquals(720, evenMaat(719.4f))
        assertEquals(2, evenMaat(0.4f))
    }

    @Test
    fun knipTeltAlsWijzigingMaarNietAlsKleurOfVorm() {
        val b = Bewerking(knip = Knip(beginMs = 1_000))
        assertTrue(b != Bewerking())
        assertEquals(Bewerking(), b.zonderKleur())
        assertFalse(b.heeftKleur)
    }

    @Test
    fun kopieNaamVoorVideo() {
        val nu = java.time.LocalDateTime.of(2026, 12, 26, 3, 5, 9)
        assertEquals("VID_1_bewerkt_20261226_030509.mp4", kopieNaam("VID_1.mov", nu, "mp4"))
    }
}
