package nl.ltc.galerij.bewerk

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset

class ExifTijdTest {
    @Test
    fun exifTijdInAsiaTaipeiGeeftLokaleTijdEnOffset() {
        val momentUtc = Instant.parse("2026-12-22T08:38:00.000Z").toEpochMilli()
        val resultaat = exifTijd(momentUtc, ZoneId.of("Asia/Taipei"))
        assertEquals(ExifTijd("2026:12:22 16:38:00", "+08:00", "000"), resultaat)
    }

    @Test
    fun exifTijdMetMillisecondenEnNegatieveOffsetEnUtc() {
        val momentNeg = Instant.parse("2026-07-10T13:30:05.042Z").toEpochMilli()
        val resultaatNeg = exifTijd(momentNeg, ZoneId.of("-03:30"))
        assertEquals(ExifTijd("2026:07:10 10:00:05", "-03:30", "042"), resultaatNeg)

        val momentUtc = Instant.parse("2026-01-01T00:00:00.250Z").toEpochMilli()
        val resultaatUtc = exifTijd(momentUtc, ZoneOffset.UTC)
        assertEquals(ExifTijd("2026:01:01 00:00:00", "+00:00", "250"), resultaatUtc)
    }
}
