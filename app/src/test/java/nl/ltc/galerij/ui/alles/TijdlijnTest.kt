package nl.ltc.galerij.ui.alles

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Instant
import java.time.ZoneId

class TijdlijnTest {
    @Test
    fun maandSleutelHoudtRekeningMetTijdzone() {
        val moment = Instant.parse("2026-01-01T00:30:00Z").toEpochMilli()
        assertEquals(2026 to 1, maandSleutel(moment, ZoneId.of("Europe/Amsterdam")))
        assertEquals(2025 to 12, maandSleutel(moment, ZoneId.of("America/New_York")))
    }

    @Test
    fun kopTekstIsNederlandsEnKleineLetter() {
        assertEquals("december 2026", maandKopTekst(2026, 12))
        assertEquals("januari 2026", maandKopTekst(2026, 1))
        assertEquals("maart 2025", maandKopTekst(2025, 3))
    }

    @Test
    fun korteDatumTijdVolgtTijdzone() {
        val moment = Instant.parse("2026-12-18T13:05:00Z").toEpochMilli()
        assertEquals("18 dec 2026 · 14:05", korteDatumTijd(moment, ZoneId.of("Europe/Amsterdam")))
        assertEquals("18 dec 2026 · 08:05", korteDatumTijd(moment, ZoneId.of("America/New_York")))
        assertEquals(
            "5 mrt 2025 · 09:00",
            korteDatumTijd(Instant.parse("2025-03-05T08:00:00Z").toEpochMilli(), ZoneId.of("Europe/Amsterdam")),
        )
    }

    @Test
    fun dagTekstToontJaarAlleenAlsHetEenAnderJaarIs() {
        val moment = java.time.Instant.parse("2026-12-20T08:42:00Z").toEpochMilli()
        val taipei = java.time.ZoneId.of("Asia/Taipei")
        org.junit.Assert.assertEquals("zondag 20 december", dagTekst(moment, taipei, 2026))
        org.junit.Assert.assertEquals("zondag 20 december 2026", dagTekst(moment, taipei, 2027))
        org.junit.Assert.assertEquals("16:42", klokTekst(moment, taipei))
    }
}
