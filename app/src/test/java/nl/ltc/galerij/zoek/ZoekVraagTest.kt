package nl.ltc.galerij.zoek

import nl.ltc.galerij.index.KaartPunt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class ZoekVraagTest {
    private val vandaag = LocalDate.of(2026, 12, 23) // woensdag
    private val landen = mapOf("japan" to "JP", "taiwan" to "TW", "nederland" to "NL", "verenigde staten" to "US")
    private val kyoto = Plaats("Kyoto", 35.021, 135.754, 25)
    private val plaatsen = mapOf("kyoto" to kyoto, "京都市" to kyoto, "s hertogenbosch" to Plaats("Den Bosch", 51.7, 5.3, 8))
    private fun lees(tekst: String) = leesZoekVraag(tekst, vandaag, landen, plaatsen)
    private fun dag(j: Int, m: Int, d: Int) = LocalDate.of(j, m, d)

    @Test
    fun allesInEenZin() {
        assertEquals(
            ZoekVraag(tekst = "strand", land = "JP", periode = Periode(dag(2026, 1, 1), dag(2026, 12, 31))),
            lees("Strand in Japan in 2026"),
        )
        assertEquals(ZoekVraag(tekst = "kat"), lees("foto's van een kat"))
        assertEquals(ZoekVraag(tekst = "kat op het bed"), lees("kat op het bed"))
        assertEquals(ZoekVraag(land = "US"), lees("verenigde staten"))
        assertEquals(ZoekVraag(land = "NL"), lees("holland"))
    }

    @Test
    fun landZonderFotosBlijftZoektekst() {
        assertEquals(ZoekVraag(tekst = "marokko"), lees("marokko"))
    }

    @Test
    fun datums() {
        assertEquals(Periode(dag(2026, 11, 26), dag(2026, 11, 26)), lees("26 november 2026").periode)
        assertEquals(Periode(dag(2026, 11, 26), dag(2026, 11, 26)), lees("26-11-2026").periode)
        // zonder jaar: de laatste keer dat het die dag was
        assertEquals(Periode(dag(2025, 12, 28), dag(2025, 12, 28)), lees("28 dec").periode)
        assertEquals(Periode(dag(2026, 2, 1), dag(2026, 2, 28)), lees("feb 2026").periode)
        assertEquals(Periode(dag(2026, 12, 14), dag(2026, 12, 20)), lees("vorige week").periode)
        assertEquals(Periode(dag(2025, 1, 1), dag(2025, 12, 31)), lees("vorig jaar").periode)
        assertEquals(Periode(dag(2026, 12, 22), dag(2026, 12, 22)), lees("eten gisteren").periode)
        assertEquals("eten", lees("eten gisteren").tekst)
        assertNull(lees("31 februari").periode)
    }

    @Test
    fun losseMaandGeldtElkJaar() {
        val vraag = lees("kerst december")
        assertEquals(12, vraag.maand)
        assertNull(vraag.periode)
        assertEquals("kerst", vraag.tekst)
        // een naam is geen maand
        assertEquals("jan", lees("jan").tekst)
    }

    @Test
    fun soort() {
        assertEquals(Soort.VIDEO, lees("video's japan").soort)
        assertEquals(ZoekVraag(soort = Soort.SCHERMAFBEELDING), lees("screenshots"))
    }

    @Test
    fun getalIsNietAltijdEenJaar() {
        assertEquals("taipei 101", lees("taipei 101").tekst)
        assertEquals("1234", lees("1234").tekst)
    }

    @Test
    fun korteWoordenMoetenLosStaan() {
        assertFalse(bevatAlles("img meeting notities", listOf("ei")))
        assertTrue(bevatAlles("img ei met spek", listOf("ei")))
        assertTrue(bevatAlles(normaliseer("Café Rotterdam"), listOf("cafe", "rotter")))
        assertTrue(bevatAlles("台北車站 出口", listOf("車站")))
    }

    @Test
    fun plaatsen() {
        assertEquals(ZoekVraag(tekst = "eten", plaats = kyoto, maand = 11), lees("eten kyoto november"))
        assertEquals(kyoto, lees("京都市").plaats)
        assertTrue(kyoto.dichtbij(35.0, 135.8))
        assertFalse(kyoto.dichtbij(34.69, 135.5)) // Osaka
        val regels = sequenceOf("35021\t135754\t25\tKyoto\tkyoto|京都市", "51922\t4479\t14\tRotterdam\trotterdam")
        val gevonden = leesPlaatsen(regels, listOf(KaartPunt(1, 35.01, 135.77, 0)))
        assertEquals(setOf("kyoto", "京都市"), gevonden.keys)
    }

    @Test
    fun zonder() {
        val vraag = lees("zonsondergang zonder mensen")
        assertEquals("zonsondergang", vraag.tekst)
        assertEquals("mensen", vraag.zonder)
    }

    @Test
    fun getallen() {
        assertTrue(lees("2580").alleenCijfers)
        assertEquals("12,50", lees("12,50").tekst)
        assertFalse(lees("gate 4").alleenCijfers)
        assertEquals("2025", lees("2025").jaarOpFoto)
        assertNull(lees("strand 2025").jaarOpFoto)
        assertTrue(bevatAlles("nl2580a", listOf("2580")))
        assertFalse(bevatAlles("img 1258012", listOf("2580")))
        assertTrue(bevatAlles(normaliseer("Totaal € 12,50"), listOf(normaliseer("12.50"))))
        assertTrue(bevatAlles("gate 4 boarding", listOf("gate", "4")))
        assertFalse(bevatAlles("gate 42", listOf("gate", "4")))
    }

    @Test
    fun landUitDeMapnaam() {
        assertTrue(mapNoemt("/storage/emulated/0/Pictures/Fotobibliotheek/2026/2026-11 Japan/Gedeeld via WhatsApp", "Japan"))
        assertTrue(mapNoemt("/storage/emulated/0/Pictures/Italië 2025", "Italië"))
        assertTrue(mapNoemt("/storage/emulated/0/Pictures/Verenigde Staten", "Verenigde Staten"))
        assertFalse(mapNoemt("/storage/emulated/0/Pictures/Japanse les", "Japan"))
        assertFalse(mapNoemt("/storage/emulated/0/DCIM/Camera", "Japan"))
    }
}
