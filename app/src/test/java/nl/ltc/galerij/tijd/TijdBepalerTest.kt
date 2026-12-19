package nl.ltc.galerij.tijd

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset

class TijdBepalerTest {
    @Test
    fun fotoMetOffsetTimeOriginalGebruiktGeenTijdzoneZoeker() {
        var zoekerAangeroepen = false
        val resultaat = bepaalTijd(
            isVideo = false,
            huidigeMomentUtc = 999L,
            meta = RuweMetadata(
                exifDatumOrigineel = "2026:12:18 14:30:00",
                exifSubSecOrigineel = "25",
                exifOffsetOrigineel = "+09:00",
                lat = 35.6762,
                lon = 139.6503,
            ),
            zoekTijdzone = { _, _ ->
                zoekerAangeroepen = true
                "Asia/Tokyo"
            },
            telefoonZone = ZoneId.of("Europe/Amsterdam"),
        )

        assertEquals(false, zoekerAangeroepen)
        assertEquals(Instant.parse("2026-12-18T05:30:00.250Z").toEpochMilli(), resultaat.momentUtc)
        assertEquals("+09:00", resultaat.tijdzoneId)
        assertEquals(35.6762, resultaat.lat!!, 1e-6)
        assertEquals(139.6503, resultaat.lon!!, 1e-6)
    }

    @Test
    fun fotoMetNegatieveEnZeroOffset() {
        val stJohns = bepaalTijd(
            isVideo = false,
            huidigeMomentUtc = 0L,
            meta = RuweMetadata(
                exifDatumOrigineel = "2026:07:10 10:00:00",
                exifOffsetOrigineel = "-03:30",
            ),
            zoekTijdzone = { _, _ -> null },
        )
        assertEquals(Instant.parse("2026-07-10T13:30:00Z").toEpochMilli(), stJohns.momentUtc)
        assertEquals("-03:30", stJohns.tijdzoneId)

        val utcFoto = bepaalTijd(
            isVideo = false,
            huidigeMomentUtc = 0L,
            meta = RuweMetadata(
                exifDatumOrigineel = "2026:07:10 10:00:00",
                exifOffsetOrigineel = "Z",
            ),
            zoekTijdzone = { _, _ -> null },
        )
        assertEquals(Instant.parse("2026-07-10T10:00:00Z").toEpochMilli(), utcFoto.momentUtc)
        assertEquals("Z", utcFoto.tijdzoneId)
    }

    @Test
    fun videoInJapanMetUtcCreationTimeEnGps() {
        val resultaat = bepaalTijd(
            isVideo = true,
            huidigeMomentUtc = 1L,
            meta = RuweMetadata(
                videoDatum = "20261218T143000.000Z",
                lat = 35.6762,
                lon = 139.6503,
            ),
            zoekTijdzone = { _, _ -> "Asia/Tokyo" },
            telefoonZone = ZoneId.of("Europe/Amsterdam"),
        )

        val verwachtUtc = Instant.parse("2026-12-18T14:30:00Z").toEpochMilli()
        assertEquals(verwachtUtc, resultaat.momentUtc)
        assertEquals("Asia/Tokyo", resultaat.tijdzoneId)
        assertEquals(23, Instant.ofEpochMilli(resultaat.momentUtc).atZone(ZoneId.of(resultaat.tijdzoneId)).hour)
    }

    @Test
    fun videoMetExplicieteQuickTimeOffset() {
        val resultaat = bepaalTijd(
            isVideo = true,
            huidigeMomentUtc = 1L,
            meta = RuweMetadata(
                videoDatum = "2026-12-18T23:30:00+09:00",
                lat = 35.6762,
                lon = 139.6503,
            ),
            zoekTijdzone = { _, _ -> "Asia/Tokyo" },
        )

        assertEquals(Instant.parse("2026-12-18T14:30:00Z").toEpochMilli(), resultaat.momentUtc)
        assertEquals("+09:00", resultaat.tijdzoneId)
    }

    @Test
    fun videoMetOngeldige1904DatumValtTerugOpMediaStoreMaarGebruiktWelGpsZone() {
        val mediaStoreTijd = Instant.parse("2026-04-03T11:00:00Z").toEpochMilli()
        val resultaat = bepaalTijd(
            isVideo = true,
            huidigeMomentUtc = mediaStoreTijd,
            meta = RuweMetadata(
                videoDatum = "19040101T000000.000Z",
                lat = 35.6762,
                lon = 139.6503,
            ),
            zoekTijdzone = { _, _ -> "Asia/Tokyo" },
        )

        assertEquals(mediaStoreTijd, resultaat.momentUtc)
        assertEquals("Asia/Tokyo", resultaat.tijdzoneId)
    }

    @Test
    fun fotoZonderOffsetMetGpsGebruiktHistorischeZomerEnWintertijd() {
        val zomer = bepaalTijd(
            isVideo = false,
            huidigeMomentUtc = 0L,
            meta = RuweMetadata(
                exifDatumOrigineel = "2026:07:15 14:00:00",
                lat = 52.3676,
                lon = 4.9041,
            ),
            zoekTijdzone = { _, _ -> "Europe/Amsterdam" },
        )
        assertEquals(Instant.parse("2026-07-15T12:00:00Z").toEpochMilli(), zomer.momentUtc)
        assertEquals("Europe/Amsterdam", zomer.tijdzoneId)

        val winter = bepaalTijd(
            isVideo = false,
            huidigeMomentUtc = 0L,
            meta = RuweMetadata(
                exifDatumOrigineel = "2026:01:15 14:00:00",
                lat = 52.3676,
                lon = 4.9041,
            ),
            zoekTijdzone = { _, _ -> "Europe/Amsterdam" },
        )
        assertEquals(Instant.parse("2026-01-15T13:00:00Z").toEpochMilli(), winter.momentUtc)
        assertEquals("Europe/Amsterdam", winter.tijdzoneId)
    }

    @Test
    fun fotoOpZeeZonderZoneLeidtOffsetAfUitGpsTijdEnRondtAfOpKwartieren() {
        val tokyoTekst = bepaalTijd(
            isVideo = false,
            huidigeMomentUtc = 0L,
            meta = RuweMetadata(
                exifDatumOrigineel = "2026:05:10 15:00:00",
                gpsDatumUtc = "2026:05:10",
                gpsTijdUtc = "06:02:15",
            ),
            zoekTijdzone = { _, _ -> null },
        )
        assertEquals(Instant.parse("2026-05-10T06:00:00Z").toEpochMilli(), tokyoTekst.momentUtc)
        assertEquals("+09:00", tokyoTekst.tijdzoneId)

        val indiaRational = bepaalTijd(
            isVideo = false,
            huidigeMomentUtc = 0L,
            meta = RuweMetadata(
                exifDatumOrigineel = "2026:05:10 15:30:00",
                gpsDatumUtc = "2026:05:10",
                gpsTijdUtc = "10/1,0/1,0/1",
            ),
            zoekTijdzone = { _, _ -> null },
        )
        assertEquals("+05:30", indiaRational.tijdzoneId)

        val onmogelijkVerschil = leidOffsetAfUitGpsTijd(
            lokaal = LocalDateTime.of(2026, 5, 13, 12, 0, 0),
            gpsUtc = LocalDateTime.of(2026, 5, 10, 12, 0, 0),
        )
        assertNull(onmogelijkVerschil)
    }

    @Test
    fun fotoZonderOffsetEnZonderGpsValtTerugOpTelefoonZone() {
        val resultaat = bepaalTijd(
            isVideo = false,
            huidigeMomentUtc = 0L,
            meta = RuweMetadata(exifDatumOrigineel = "2026:12:18 14:00:00"),
            zoekTijdzone = { _, _ -> null },
            telefoonZone = ZoneId.of("Europe/Amsterdam"),
        )
        assertEquals(Instant.parse("2026-12-18T13:00:00Z").toEpochMilli(), resultaat.momentUtc)
        assertNull(resultaat.tijdzoneId)
    }

    @Test
    fun parseIso6709OndersteuntVariantenEnWeigertNullIsland() {
        val tokyo = parseIso6709("+35.6762+139.6503+042.500/")
        assertEquals(35.6762, tokyo!!.first, 1e-6)
        assertEquals(139.6503, tokyo.second, 1e-6)

        val sydney = parseIso6709("-33.8688+151.2093")
        assertEquals(-33.8688, sydney!!.first, 1e-6)
        assertEquals(151.2093, sydney.second, 1e-6)

        assertNull(parseIso6709("+0.0000+0.0000/"))
        assertNull(parseIso6709("onzin"))
        assertNull(parseIso6709(null))
    }

    @Test
    fun ongeldigeExifWaardenGevenNullZonderCrash() {
        assertNull(parseExifDatumTijd("0000:00:00 00:00:00"))
        assertNull(parseExifDatumTijd("2026:13:40 25:00:00"))
        assertNull(parseOffset("+  :  "))
        assertNull(parseOffset(""))
        assertNull(geldigeCoordinaten(95.0, 4.9))
        assertNull(geldigeCoordinaten(Double.NaN, 4.9))
        assertNull(geldigeCoordinaten(0.0, 0.0))
        assertTrue(parseVideoDatum("2026-12-18T14:30:00.5Z") is VideoDatum.Utc)
    }
}
