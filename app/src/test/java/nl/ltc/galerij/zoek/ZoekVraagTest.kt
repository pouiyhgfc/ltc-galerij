package nl.ltc.galerij.zoek

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class ZoekVraagTest {
    private val vandaag = LocalDate.of(2026, 12, 23) // woensdag
    private val landen = mapOf("japan" to "JP", "taiwan" to "TW", "nederland" to "NL", "verenigde staten" to "US")
    private fun lees(tekst: String) = leesZoekVraag(tekst, vandaag, landen)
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
}
