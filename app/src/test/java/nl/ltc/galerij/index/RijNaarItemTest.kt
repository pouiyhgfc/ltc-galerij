package nl.ltc.galerij.index

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RijNaarItemTest {
    private fun rij(
        relativePath: String = "DCIM/Camera/",
        mime: String = "image/jpeg",
        dateTakenMs: Long? = 1_650_000_000_000,
        dateModifiedS: Long = 1_700_000_000,
    ) = Rij(
        id = 7, relativePath = relativePath, displayName = "a.jpg", mime = mime,
        dateTakenMs = dateTakenMs, dateModifiedS = dateModifiedS, size = 100,
        width = 4000, height = 3000, durationMs = null, generation = 12,
    )

    @Test fun zonderDateTakenGebruiktModified() {
        assertEquals(1_700_000_000_000, rij(dateTakenMs = null).naarItem().momentUtc)
    }

    @Test fun dateTakenNulTeltAlsOntbrekend() {
        assertEquals(1_700_000_000_000, rij(dateTakenMs = 0).naarItem().momentUtc)
    }

    @Test fun metDateTaken() {
        assertEquals(1_650_000_000_000, rij().naarItem().momentUtc)
    }

    @Test fun mapIsAbsoluutZonderSlash() {
        assertEquals(
            "/storage/emulated/0/Pictures/Fotobibliotheek/2026",
            rij(relativePath = "Pictures/Fotobibliotheek/2026/").naarItem().map,
        )
    }

    @Test fun lijstInHoofdmapIsVolumeZelf() {
        assertEquals("/storage/emulated/0", rij(relativePath = "").naarItem().map)
    }

    @Test fun videoHerkend() {
        assertTrue(rij(mime = "video/mp4").naarItem().isVideo)
        assertFalse(rij().naarItem().isVideo)
    }

    @Test fun overigeVeldenOvergenomen() {
        val item = rij().naarItem()
        assertEquals(7L, item.id)
        assertEquals("a.jpg", item.naam)
        assertEquals(12L, item.generatie)
        assertEquals(4000, item.breedte)
    }

    @Test fun whatsappBuitenAllesMaarBibliotheekErin() {
        assertTrue(rij(relativePath = "Android/media/com.whatsapp/WhatsApp/Media/WhatsApp Images/").naarItem().verborgen)
        assertFalse(rij(relativePath = "DCIM/Camera/").naarItem().verborgen)
        assertFalse(rij(relativePath = "Pictures/Fotobibliotheek/WhatsApp/").naarItem().verborgen)
    }
}
