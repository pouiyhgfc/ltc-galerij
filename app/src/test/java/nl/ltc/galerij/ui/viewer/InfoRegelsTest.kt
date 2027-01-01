package nl.ltc.galerij.ui.viewer

import androidx.exifinterface.media.ExifInterface
import nl.ltc.galerij.index.MediaItem
import nl.ltc.galerij.tijd.Bestandsgegevens
import nl.ltc.galerij.tijd.fotogegevens
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.ZoneId

class InfoRegelsTest {
    private val zone = ZoneId.of("Europe/Amsterdam")
    private val document = MediaItem(
        id = 1,
        map = "/storage/emulated/0/Android/media/com.whatsapp/WhatsApp/Media/WhatsApp Documents",
        naam = "IMG_0001.jpg", mime = "image/jpeg", isVideo = false,
        momentUtc = Instant.parse("2026-12-30T03:00:00Z").toEpochMilli(),
        grootte = 3_000_000, breedte = 4000, hoogte = 3000, duurMs = null, generatie = 1, verborgen = true,
    )
    private val vol = mapOf(
        ExifInterface.TAG_DATETIME_ORIGINAL to "2026:05:04 18:30:00", ExifInterface.TAG_OFFSET_TIME_ORIGINAL to "+09:00",
        ExifInterface.TAG_MAKE to "Merk", ExifInterface.TAG_MODEL to "Toestel 5\u0000", ExifInterface.TAG_F_NUMBER to "1.8",
        ExifInterface.TAG_EXPOSURE_TIME to "0.008333", ExifInterface.TAG_PHOTOGRAPHIC_SENSITIVITY to "100",
        ExifInterface.TAG_FOCAL_LENGTH to "5400/1000", ExifInterface.TAG_FOCAL_LENGTH_IN_35MM_FILM to "24",
    )

    private fun waarden(item: MediaItem, bestand: Bestandsgegevens?, gelezen: Boolean = true) =
        infoRegels(item, bestand, gelezen, zone).associate { it.label to it.waarde }

    @Test
    fun documentToontAllesUitHetBestandOokAlsDeIndexNogNietsWeet() {
        val r = waarden(document, fotogegevens(vol::get, 10.5 to 20.25))
        assertEquals("4 mei 2026, 18:30", r["Datum"])
        assertEquals("UTC+9", r["Tijdzone"])
        assertEquals("Merk Toestel 5", r["Camera"])
        assertEquals("ƒ1,8 · 1/120 s · ISO 100 · 24 mm", r["Instellingen"])
        assertEquals("10.50000, 20.25000", r["Locatie"])
    }

    @Test
    fun gewoneWhatsAppFotoLegtUitWaaromErNietsIs() {
        val niets = fotogegevens({ null }, null)
        val r = waarden(document, niets)
        assertEquals("30 december 2026, 04:00", r["Opgeslagen"])
        assertNull(r["Datum"])
        assertNull(r["Camera"])
        assertEquals("Zit niet in dit bestand", r["Locatie"])
        assertNotNull(uitlegZonderGegevens(document, niets))
        assertNull(uitlegZonderGegevens(document, fotogegevens(vol::get, null)))
        assertNull(uitlegZonderGegevens(document.copy(map = "/storage/emulated/0/DCIM"), niets))
        assertNull(uitlegZonderGegevens(document, null))
    }

    @Test
    fun leeggemaaktePlekIsIetsAndersDanGeenPlek() {
        val b = fotogegevens((vol + (ExifInterface.TAG_GPS_LATITUDE to "0/0,0/0,0/0"))::get, null)
        assertTrue(b.plekLeeggemaakt)
        assertEquals("Al weggehaald voordat je de foto kreeg", waarden(document, b)["Locatie"])
        assertEquals("Zit niet in dit bestand", waarden(document.copy(verborgen = false), b)["Locatie"])
    }

    @Test
    fun wachtenEnNietTeOpenenWordenGezegd() {
        assertEquals("Wordt gelezen", waarden(document, null, gelezen = false)["Locatie"])
        assertEquals("Bestand is niet te openen", waarden(document, null)["Locatie"])
        // wat de index (of de laptop) al wist, blijft staan
        assertEquals("1.00000, 2.00000", waarden(document.copy(lat = 1.0, lon = 2.0), null)["Locatie"])
        assertEquals("1.00000, 2.00000", waarden(document.copy(lat = 1.0, lon = 2.0), Bestandsgegevens())["Locatie"])
    }

    @Test
    fun rommelInDeVeldenGeeftGeenRegel() {
        val b = fotogegevens(mapOf(ExifInterface.TAG_F_NUMBER to "0", ExifInterface.TAG_EXPOSURE_TIME to "0/0", ExifInterface.TAG_MODEL to "  ")::get, null)
        assertTrue(b.leeg)
        val lang = fotogegevens(mapOf(ExifInterface.TAG_EXPOSURE_TIME to "2.5", ExifInterface.TAG_MAKE to "Merk", ExifInterface.TAG_MODEL to "MERK X")::get, null)
        assertEquals("2,5 s", lang.instellingen)
        assertEquals("MERK X", lang.camera)
    }
}
