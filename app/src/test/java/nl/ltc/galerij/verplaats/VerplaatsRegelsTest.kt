package nl.ltc.galerij.verplaats

import nl.ltc.galerij.index.MapInfo
import nl.ltc.galerij.index.MediaItem
import nl.ltc.galerij.regels.Verbergregel.BIBLIOTHEEK
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VerplaatsRegelsTest {
    private fun item(
        id: Long,
        map: String = "/storage/emulated/0/DCIM/Camera",
        naam: String = "IMG_$id.jpg",
        verborgen: Boolean = false,
    ) = MediaItem(
        id = id,
        map = map,
        naam = naam,
        mime = "image/jpeg",
        isVideo = false,
        momentUtc = 1_000L + id,
        grootte = 100L,
        breedte = 10,
        hoogte = 10,
        duurMs = null,
        generatie = 1L,
        verborgen = verborgen,
    )

    private fun mapInfo(pad: String, nieuwste: Long = 10L) = MapInfo(
        pad = pad,
        naam = pad.substringAfterLast('/'),
        aantal = 1,
        nieuwsteUtc = nieuwste,
        omslagId = 1L,
        omslagIsVideo = false,
        omslagGeneratie = 1L,
    )

    @Test
    fun geldigeMapnamen() {
        assertNull(valideerMapNaam("Barbecue"))
        assertNull(valideerMapNaam("  Oud & Nieuw  "))
        assertNull(valideerMapNaam("2026-2027 Winter"))
        assertNull(valideerMapNaam("Trip 2026-12"))
        assertEquals("$BIBLIOTHEEK/2026/Barbecue", nieuweMapPad(2026, "  Barbecue "))
    }

    @Test
    fun ongeldigeMapnamen() {
        assertEquals(MapNaamFout.LEEG, valideerMapNaam(""))
        assertEquals(MapNaamFout.LEEG, valideerMapNaam("   "))
        assertEquals(MapNaamFout.PUNT, valideerMapNaam(".verstopt"))
        assertEquals(MapNaamFout.PUNT, valideerMapNaam("map."))
        assertEquals(MapNaamFout.PUNT, valideerMapNaam(".."))
        for (teken in listOf('\\', '/', ':', '*', '?', '"', '<', '>', '|')) {
            assertEquals(MapNaamFout.TEKENS, valideerMapNaam("a${teken}b"))
        }
        assertEquals(MapNaamFout.TEKENS, valideerMapNaam("a\nb"))
        assertEquals(MapNaamFout.REIS, valideerMapNaam("2026-12 Barbecue"))
        assertEquals(MapNaamFout.REIS, valideerMapNaam("2026-12"))
        assertEquals(MapNaamFout.REIS, valideerMapNaam("2025-01 Reis"))
        assertNull(nieuweMapPad(2026, "2026-12 Barbecue"))
        assertNull(nieuweMapPad(1800, "Barbecue"))
    }

    @Test
    fun bibliotheekEnRelatiefPad() {
        assertTrue(isInBibliotheek(BIBLIOTHEEK))
        assertTrue(isInBibliotheek("$BIBLIOTHEEK/2026/Japan"))
        assertFalse(isInBibliotheek("/storage/emulated/0/DCIM/Camera"))
        assertFalse(isInBibliotheek("$BIBLIOTHEEK-extra/2026"))

        assertEquals("Pictures/Fotobibliotheek/2026/Japan/", relatiefPad("$BIBLIOTHEEK/2026/Japan"))
        assertEquals("DCIM/Camera/", relatiefPad("/storage/emulated/0/DCIM/Camera/"))
        assertEquals("", relatiefPad("/storage/emulated/0"))
        assertNull(relatiefPad("/buiten/pad"))

        val gefilterd = bibliotheekMappen(
            listOf(
                mapInfo("/storage/emulated/0/DCIM/Camera", 99L),
                mapInfo("/storage/emulated/0/Android/media/com.whatsapp/WhatsApp/Media/WhatsApp Images", 100L),
                mapInfo("$BIBLIOTHEEK/2026/2026-12 Japan", 50L),
                mapInfo("$BIBLIOTHEEK/2026/Barbecue", 80L),
            ),
        )
        assertEquals(
            listOf("$BIBLIOTHEEK/2026/Barbecue", "$BIBLIOTHEEK/2026/2026-12 Japan"),
            gefilterd.map { it.pad },
        )
        assertEquals("2026", relatiefInBibliotheek("$BIBLIOTHEEK/2026/Japan"))
        assertEquals("Fotobibliotheek", relatiefInBibliotheek("$BIBLIOTHEEK/2026"))
        assertEquals("", relatiefInBibliotheek(BIBLIOTHEEK))
        assertEquals(
            listOf(2027, 2026, 2025, 2024, 2023, 2022, 2021, 2020),
            kiesbareJaren(listOf(mapInfo("$BIBLIOTHEEK/2020/Oud")), 2027),
        )
    }

    @Test
    fun planVerplaatsingSlaatVerborgenAlDaarEnDubbeleNamenOver() {
        val doel = "$BIBLIOTHEEK/2026/Bots"
        val items = listOf(
            item(1L, naam = "IMG_1.JPG"),
            item(2L, naam = "WA0001.jpg", verborgen = true),
            item(3L, map = doel, naam = "IMG_3.jpg"),
            item(4L, naam = "IMG_4.jpg"),
            item(5L, map = "/storage/emulated/0/Download", naam = "img_4.jpg"),
            item(6L, naam = "OK.jpg"),
        )
        val plan = planVerplaatsing(items, doel, setOf("img_1.jpg"))
        assertEquals(listOf(4L, 6L), plan.doen.map { it.item.id })
        assertEquals(listOf(doel, doel), plan.doen.map { it.doelMap })
        assertEquals(4, plan.overgeslagen)
    }

    @Test
    fun planTerugzettenPerOudeMap() {
        val verplaatst = listOf(
            VerplaatstItem(item(1L, map = "/storage/emulated/0/DCIM/Camera", naam = "A.jpg"), "$BIBLIOTHEEK/2026/Bots"),
            VerplaatstItem(item(2L, map = "/storage/emulated/0/Download", naam = "B.jpg"), "$BIBLIOTHEEK/2026/Bots"),
            VerplaatstItem(item(3L, map = "/storage/emulated/0/DCIM/Camera", naam = "C.JPG"), "$BIBLIOTHEEK/2026/Bots"),
        )
        val plan = planTerugzetten(
            verplaatst,
            mapOf("/storage/emulated/0/DCIM/Camera" to setOf("c.jpg")),
        )
        assertEquals(listOf(1L, 2L), plan.doen.map { it.item.id })
        assertEquals(
            listOf("/storage/emulated/0/DCIM/Camera", "/storage/emulated/0/Download"),
            plan.doen.map { it.doelMap },
        )
        assertEquals(1, plan.overgeslagen)
    }

    @Test
    fun balkTekst() {
        assertEquals("12 verplaatst", verplaatsBalkTekst(12, 0))
        assertEquals("12 verplaatst, 2 bleven staan", verplaatsBalkTekst(12, 2))
        assertEquals("1 verplaatst, 1 bleef staan", verplaatsBalkTekst(1, 1))
        assertEquals("2 bleven staan", verplaatsBalkTekst(0, 2))
        assertEquals("1 bleef staan", verplaatsBalkTekst(0, 1))
        assertEquals("Niets verplaatst", verplaatsBalkTekst(0, 0))
    }
}
