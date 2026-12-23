package nl.ltc.galerij.zoek

import nl.ltc.galerij.ui.zoek.restTekst
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LeesfoutenTest {
    @Test
    fun naamMetEenLeesfoutWordtGevonden() {
        assertTrue(lijktErop("surname b0uziani given names", "bouziani"))
        assertTrue(lijktErop("bouzianl", "bouziani"))
        assertTrue(lijktErop("oosterhuls pieter", "oosterhuis"))
    }

    @Test
    fun ookInDeMachineleesbareRegel() {
        assertTrue(lijktErop("p<tstbouzianl<<mohammed<amin<<<<", "bouziani"))
        assertTrue(lijktErop("ptstbouziani", "bouziani"))
    }

    @Test
    fun andereWoordenNiet() {
        assertFalse(lijktErop("bouwplaats rotterdam", "bouziani"))
        assertFalse(lijktErop("boze amin", "bouziani"))
        // te kort om fouten toe te staan
        assertFalse(lijktErop("amen", "amin"))
    }

    @Test
    fun verschilTeltLetters() {
        assertEquals(0, verschil("trein", "trein", 2))
        assertEquals(1, verschil("trein", "train", 2))
        assertEquals(1, verschil("strand", "stand", 2))
    }

    @Test
    fun pastRekentTerugUitHetInpakken() {
        val a = FloatArray(VECTOR_LENGTE).also { it[0] = 0.6f; it[1] = 0.8f }
        assertEquals(1f, past(pakIn(a), a), 0.02f)
    }

    @Test
    fun resterendeTijd() {
        assertNull(restTekst(ZoekVoortgang(100, 10, 0, true)))
        assertEquals(
            "Nog ongeveer 50 minuten voor het bekijken, daarna de rest van de tekst.",
            restTekst(ZoekVoortgang(9000, 3000, 20, true, 500f)),
        )
        assertEquals("Nog ongeveer 3 uur voor de tekst.", restTekst(ZoekVoortgang(9000, 9000, 0, true, 1200f)))
    }
}
