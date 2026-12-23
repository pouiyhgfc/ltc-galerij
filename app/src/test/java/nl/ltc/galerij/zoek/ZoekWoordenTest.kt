package nl.ltc.galerij.zoek

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File

/** Met de echte lijsten uit de app; de uitkomsten komen van het originele model (in Python). */
class ZoekWoordenTest {
    private fun <T> lees(naam: String, wat: (Sequence<String>) -> T): T = File("src/main/assets/zoek/$naam").useLines { wat(it) }
    private val stukjes by lazy {
        lees("stukjes.txt") { Woordstukjes(it, File("src/main/assets/zoek/samen.bin").readBytes()) }
    }
    private val vertaler by lazy { lees("woorden.tsv") { Vertaler.lees(it) } }

    @Test
    fun kniptGelijkAanHetOrigineel() {
        val verwacht = mapOf(
            "strand" to longArrayOf(24209, 1),
            "kat op bed" to longArrayOf(5018, 864, 2616, 1),
            "vrouw met rode jurk" to longArrayOf(42155, 1625, 15801, 50596, 1),
            "nachtmarkt" to longArrayOf(30639, 17828, 1),
            "a night market with food stalls" to longArrayOf(52513, 2424, 2843, 434, 2154, 30768, 1),
            "مطعم" to longArrayOf(39763, 13343, 1),
            "海灘" to longArrayOf(52983, 54946, 1),
            "ラーメン" to longArrayOf(21506, 1),
            "bubble tea 50%" to longArrayOf(24912, 1286, 52511, 52571, 52539, 52615, 1),
            "café" to longArrayOf(31035, 1),
            "schermafbeelding" to longArrayOf(31688, 41001, 23488, 1),
            "kersenbloesem in kyoto" to longArrayOf(8512, 267, 5664, 272, 353, 362, 407, 23704, 1),
            "excavator" to longArrayOf(51314, 21780, 1),
            "寿司" to longArrayOf(234, 180, 196, 53178, 1),
            "rotterdam centraal" to longArrayOf(52482, 6349, 33945, 280, 1),
            "2 honden" to longArrayOf(52547, 49116, 1),
            "100% 🙂" to longArrayOf(52537, 52539, 52539, 52615, 52511, 245, 164, 158, 135, 1),
        )
        verwacht.forEach { (zin, nummers) ->
            val uit = stukjes.codeer(zin)
            assertEquals(TEKST_LENGTE, uit.size)
            assertArrayEquals(zin, nummers, uit.copyOf(nummers.size))
        }
    }

    @Test
    fun langeTekstWordtAfgekapt() {
        val uit = stukjes.codeer("kat ".repeat(200))
        assertEquals(TEKST_LENGTE, uit.size)
        assertEquals(stukjes.codeer("")[0], uit.last())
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
