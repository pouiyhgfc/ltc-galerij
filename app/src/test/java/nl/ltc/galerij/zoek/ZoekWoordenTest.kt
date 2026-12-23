package nl.ltc.galerij.zoek

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File

/** Met de echte lijsten uit de app; de uitkomsten komen van het originele model (CLIPTokenizer in Python). */
class ZoekWoordenTest {
    private fun <T> lees(naam: String, wat: (Sequence<String>) -> T): T = File("src/main/assets/zoek/$naam").useLines { wat(it) }
    private val woorden by lazy { lees("merges.txt") { ClipWoorden(it) } }
    private val vertaler by lazy { lees("woorden.tsv") { Vertaler.lees(it) } }

    @Test
    fun knipsGelijkAanHetOrigineel() {
        val verwacht = mapOf(
            "a photo of a cat" to intArrayOf(49406, 320, 1125, 539, 320, 2368, 49407),
            "a photo of a night market with food stalls" to intArrayOf(49406, 320, 1125, 539, 320, 930, 2196, 593, 1559, 25427, 49407),
            "a photo of ramen" to intArrayOf(49406, 320, 1125, 539, 18892, 49407),
            "a photo of a child's drawing" to intArrayOf(49406, 320, 1125, 539, 320, 2913, 568, 3610, 49407),
            "a photo of taipei 101" to intArrayOf(49406, 320, 1125, 539, 24356, 272, 271, 272, 49407),
            "a photo of xinyi district" to intArrayOf(49406, 320, 1125, 539, 27053, 14762, 3506, 49407),
            "a photo of a qr code" to intArrayOf(49406, 320, 1125, 539, 320, 18193, 3217, 49407),
            "a photo of hello, world!!" to intArrayOf(49406, 320, 1125, 539, 3306, 267, 1002, 748, 49407),
            "a photo of café" to intArrayOf(49406, 320, 1125, 539, 15304, 49407),
            "a photo of a woman with red dress on a high-speed train" to intArrayOf(49406, 320, 1125, 539, 320, 2308, 593, 736, 2595, 525, 320, 1400, 268, 4163, 3231, 49407),
            "a photo of 1234 euro" to intArrayOf(49406, 320, 1125, 539, 272, 273, 274, 275, 8463, 49407),
            "a photo of supercalifragilistic" to intArrayOf(49406, 320, 1125, 539, 1642, 2857, 13093, 2076, 1561, 49407),
        )
        verwacht.forEach { (zin, nummers) -> assertArrayEquals(zin, nummers, woorden.codeer(zin)) }
    }

    @Test
    fun langeTekstWordtAfgekapt() {
        val nummers = woorden.codeer("kat ".repeat(200))
        assertEquals(TEKST_LENGTE, nummers.size)
        assertEquals(49407, nummers.last())
    }

    @Test
    fun vertaaltNaarEngels() {
        val verwacht = mapOf(
            "rode bus" to "red bus",
            "vrouw met rode jurk" to "a woman with red dress",
            "kat op bed" to "a cat on a bed",
            "nachtmarkt" to "a night market with food stalls",
            "taipei 101" to "taipei 101 skyscraper",
            "mensen op het strand" to "people on a beach",
            "grote hond" to "large dog",
            "zonsondergang bij de zee" to "a sunset at the sea",
            "a red car" to "a red car",
            "treinen" to "trains",
        )
        verwacht.forEach { (nl, en) -> assertEquals(nl, en, vertaler.naarEngels(nl)) }
    }

    @Test
    fun samengesteldWoordValtUiteen() {
        assertEquals("a glass of wine glass", vertaler.naarEngels("wijnglas"))
        assertEquals("xyzq", vertaler.naarEngels("xyzq"))
    }
}
