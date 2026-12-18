package nl.ltc.galerij.index

import org.junit.Assert.assertEquals
import org.junit.Test

class MapAggregatieTest {
    private fun item(id: Long, map: String, moment: Long) = MediaItem(
        id = id, map = map, naam = "$id.jpg", mime = "image/jpeg", isVideo = false,
        momentUtc = moment, grootte = 1, breedte = 1, hoogte = 1, duurMs = null, generatie = 1,
    )

    @Test fun drieItemsInTweeMappen() {
        val a = "/storage/emulated/0/DCIM/Camera"
        val b = "/storage/emulated/0/Pictures/Fotobibliotheek/2026"
        val mappen = aggregeerMappen(listOf(item(1, a, 100), item(2, a, 300), item(3, b, 200)))
            .associateBy { it.pad }

        assertEquals(2, mappen.size)
        assertEquals(MapInfo(pad = a, naam = "Camera", aantal = 2, nieuwsteUtc = 300, omslagId = 2, omslagIsVideo = false, omslagGeneratie = 1), mappen[a])
        assertEquals(MapInfo(pad = b, naam = "2026", aantal = 1, nieuwsteUtc = 200, omslagId = 3, omslagIsVideo = false, omslagGeneratie = 1), mappen[b])
    }

    @Test fun gelijkeTijdKiestHoogsteId() {
        val a = "/storage/emulated/0/DCIM"
        assertEquals(5L, aggregeerMappen(listOf(item(4, a, 100), item(5, a, 100))).single().omslagId)
    }

    @Test fun schrijfwijzenBlijvenApart() {
        val mappen = aggregeerMappen(
            listOf(item(1, "/storage/emulated/0/Japan", 1), item(2, "/storage/emulated/0/japan", 2)),
        )
        assertEquals(setOf("Japan", "japan"), mappen.map { it.naam }.toSet())
    }
}
