package nl.ltc.galerij.index

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BehoudGegevensTest {
    private val oud = MediaItem(
        id = 10L,
        map = "/storage/emulated/0/DCIM/Camera",
        naam = "IMG_10.jpg",
        mime = "image/jpeg",
        isVideo = false,
        momentUtc = 1_700_000_000_000L,
        grootte = 42_000L,
        breedte = 4000,
        hoogte = 3000,
        duurMs = null,
        generatie = 5L,
        opnameMomentUtc = 1_699_999_000_000L,
        tijdzoneId = "Europe/Amsterdam",
        lat = 52.3676,
        lon = 4.9041,
        metadataGelezen = true,
    )

    @Test
    fun behoudtDatumEnPlekAlleenBijVerplaatsen() {
        val verplaatst = oud.copy(
            map = "/storage/emulated/0/Pictures/Fotobibliotheek/2026/Japan",
            momentUtc = 1_800_000_000_000L,
            generatie = 9L,
            opnameMomentUtc = null,
            tijdzoneId = null,
            lat = null,
            lon = null,
            metadataGelezen = false,
        )
        val uitkomst = behoudGegevens(verplaatst, oud)
        assertEquals(verplaatst.map, uitkomst.map)
        assertEquals(9L, uitkomst.generatie)
        assertEquals(oud.momentUtc, uitkomst.momentUtc)
        assertEquals(oud.opnameMomentUtc, uitkomst.opnameMomentUtc)
        assertEquals(oud.tijdzoneId, uitkomst.tijdzoneId)
        assertEquals(oud.lat, uitkomst.lat)
        assertEquals(oud.lon, uitkomst.lon)
        assertTrue(uitkomst.metadataGelezen)
    }

    @Test
    fun neemtNietsOverAlsMapGelijkOfBestandAndersIs() {
        val zelfdeMap = oud.copy(generatie = 9L, lat = null, lon = null, metadataGelezen = false)
        assertNull(behoudGegevens(zelfdeMap, oud).lat)
        assertFalse(behoudGegevens(zelfdeMap, oud).metadataGelezen)

        val andereGrootte = oud.copy(
            map = "/storage/emulated/0/Pictures/Fotobibliotheek/2026/Japan",
            grootte = 99_000L,
            lat = null,
            lon = null,
            metadataGelezen = false,
        )
        assertNull(behoudGegevens(andereGrootte, oud).lat)
        assertFalse(behoudGegevens(andereGrootte, oud).metadataGelezen)
    }
}
