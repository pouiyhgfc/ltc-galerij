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
}
