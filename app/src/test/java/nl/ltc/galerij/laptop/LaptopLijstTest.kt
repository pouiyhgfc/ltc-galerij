package nl.ltc.galerij.laptop

import nl.ltc.galerij.tijd.RuweMetadata
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LaptopLijstTest {
    private val map = "/storage/emulated/0/Pictures/Fotobibliotheek"
    private val tekst = listOf(
        "LTC1\t2026-12-30T09:15:00\t3\tPictures/Fotobibliotheek",
        "2026/Snapchat-1.mp4\t500\t2026-12-18T06:30:00Z\t25.033\t121.5654",
        "2026/2026-11 Reis/مدينة 台北.jpg\t700\t2026:12:18 14:30:00\t\t",
        "los.jpg\t9\t\t\t",
        "EINDE",
    )

    private fun lees(regels: List<String>) = LaptopLijst.lees(regels.joinToString("\n").reader().buffered())

    @Test
    fun zoektOpPadEnGrootte() {
        val lijst = lees(tekst)!!
        assertEquals(LijstRegel(500, "2026-12-18T06:30:00Z", 25.033, 121.5654), lijst.zoek("$map/2026", "Snapchat-1.mp4", 500))
        assertNull(lijst.zoek("$map/2026", "Snapchat-1.mp4", 501))
        assertEquals("2026:12:18 14:30:00", lijst.zoek("$map/2026/2026-11 Reis", "مدينة 台北.jpg", 700)?.datum)
        assertEquals(9L, lijst.zoek(map, "los.jpg", 9)?.grootte)
        assertNull(lijst.zoek("/storage/emulated/0/DCIM", "los.jpg", 9))
        assertNull(lijst.zoek("${map}2", "los.jpg", 9))
    }

    @Test
    fun regeleindenVanWindowsMogen() = assertEquals(3, lees(tekst.map { "$it\r" })?.regels?.size)

    @Test
    fun halveLijstTeltNooit() {
        for (n in 0 until tekst.size) assertNull(lees(tekst.take(n)))
        assertNull(lees(tekst.filterIndexed { i, _ -> i != 2 })) // een regel kwijt
        assertNull(lees(listOf("iets anders")))
    }

    @Test
    fun laptopVultAlleenAan() {
        val zelf = RuweMetadata(exifDatumOrigineel = "a", lat = 1.0, lon = 2.0)
        assertEquals(zelf, vulAan(zelf, RuweMetadata(exifDatumOrigineel = "b", lat = 3.0, lon = 4.0)))
        assertEquals(RuweMetadata(videoDatum = "v", lat = 3.0, lon = 4.0), vulAan(RuweMetadata(videoDatum = "v"), RuweMetadata(lat = 3.0, lon = 4.0)))
        assertEquals(RuweMetadata(videoDatum = "w"), vulAan(null, RuweMetadata(videoDatum = "w")))
        assertNull(vulAan(null, null))
    }

    @Test
    fun vergelijkenMetDeIndex() {
        val lijst = lees(tekst)!!
        val alles = mapOf(
            "$map/2026/Snapchat-1.mp4" to (500L to true),
            "$map/2026/2026-11 Reis/مدينة 台北.jpg" to (700L to false),
            "$map/los.jpg" to (9L to false),
        )
        assertTrue(vergelijk(lijst, alles).klopt)
        val mist = vergelijk(lijst, alles - "$map/los.jpg")
        assertEquals(listOf("$map/los.jpg"), mist.ontbreekt)
        assertFalse(vergelijk(lijst, alles + ("$map/2026/Snapchat-1.mp4" to (500L to false))).klopt)
    }
}
