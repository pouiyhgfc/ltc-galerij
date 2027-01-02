package nl.ltc.updates

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Test

class TekstenTest {
    private val nu = LocalDate.of(2027, 1, 1)
    private fun tekst(taal: Taal, s: String) = taal.moment(Instant.parse(s).toEpochMilli(), nu, ZoneOffset.UTC).replace(".", "")

    @Test fun `vandaag en gisteren met de tijd, anders de datum`() {
        assertEquals("vandaag 10:30", tekst(Taal.NL, "2027-01-01T10:30:00Z"))
        assertEquals("yesterday 23:59", tekst(Taal.EN, "2026-12-31T23:59:00Z"))
        assertEquals("30 dec 2026", tekst(Taal.NL, "2026-12-30T08:00:00Z"))
    }

    @Test fun `elke melding heeft in elke taal een tekst`() {
        for (taal in Taal.entries) assertEquals(Melding.entries.size, Melding.entries.map(taal::melding).distinct().size)
        assertEquals("Downloaden, 40%", Taal.NL.download.format(40))
    }
}
