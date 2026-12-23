package nl.ltc.galerij.zoek

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

class TekstVakkenTest {
    private val breedte = 200
    private val hoogte = 120

    /** kaart met een gevulde, gedraaide balk */
    private fun balk(mx: Double, my: Double, b: Double, h: Double, graden: Double, kaart: FloatArray = FloatArray(breedte * hoogte)): FloatArray {
        val c = cos(Math.toRadians(graden))
        val s = sin(Math.toRadians(graden))
        for (y in 0 until hoogte) for (x in 0 until breedte) {
            val dx = x + 0.5 - mx
            val dy = y + 0.5 - my
            if (abs(dx * c + dy * s) <= b / 2 && abs(-dx * s + dy * c) <= h / 2) kaart[y * breedte + x] = 0.9f
        }
        return kaart
    }

    @Test
    fun rechteRegelWordtIetsRuimer() {
        val vak = vindTekstVakken(balk(100.0, 60.0, 80.0, 10.0, 0.0), breedte, hoogte).single()
        // rand = 80*10*1.5/(2*90) = 6.7
        assertEquals(80f + 13.3f, vak.breedte, 1.5f)
        assertEquals(10f + 13.3f, vak.hoogte, 1.5f)
        assertEquals(60f - 6.7f, vak.hoeken[0].x, 1.5f)
        assertEquals(55f - 6.7f, vak.hoeken[0].y, 1.5f)
    }

    @Test
    fun schuineRegelHoudtZijnRichting() {
        for (graden in listOf(-30.0, -10.0, 20.0, 40.0)) {
            val vak = vindTekstVakken(balk(100.0, 60.0, 90.0, 12.0, graden), breedte, hoogte).single()
            val (lb, rb) = vak.hoeken
            val gemeten = Math.toDegrees(kotlin.math.atan2((rb.y - lb.y).toDouble(), (rb.x - lb.x).toDouble()))
            assertEquals(graden, gemeten, 3.0)
            assertTrue(vak.breedte > vak.hoogte * 2)
            assertTrue("linksboven hoort boven linksonder", vak.hoeken[0].y < vak.hoeken[3].y)
        }
    }

    @Test
    fun verticaleTekstIsHogerDanBreed() {
        val vak = vindTekstVakken(balk(100.0, 60.0, 12.0, 80.0, 0.0), breedte, hoogte).single()
        assertTrue(vak.hoogte > vak.breedte * 2)
        assertTrue(vak.hoeken[0].x < vak.hoeken[1].x)
    }

    @Test
    fun tweeRegelsVanBovenNaarBeneden() {
        val kaart = balk(100.0, 90.0, 80.0, 10.0, 0.0)
        balk(100.0, 30.0, 80.0, 10.0, 0.0, kaart)
        val vakken = vindTekstVakken(kaart, breedte, hoogte)
        assertEquals(2, vakken.size)
        assertTrue(vakken[0].hoeken[0].y < vakken[1].hoeken[0].y)
        assertTrue(vindTekstVakken(FloatArray(breedte * hoogte) { 0.2f }, breedte, hoogte).isEmpty())
    }

    @Test
    fun herhalingenEnLegeStappenVallenWeg() {
        val tekens = listOf("a", "b")
        fun stap(i: Int) = FloatArray(4) { if (it == i) 0.9f else 0.03f }
        // a a leeg a b spatie b
        val uit = ontcijfer(arrayOf(stap(1), stap(1), stap(0), stap(1), stap(2), stap(3), stap(2)), tekens)
        assertEquals("aab b", uit.tekst)
        assertEquals(0.9f, uit.zeker, 0.001f)
    }

    @Test
    fun arabischInLeesvolgorde() {
        // zo kwam het uit het model bij een foto met "مطعم الشام" en "مرحبا 123"
        assertEquals("مطعم الشام", inLeesvolgorde("مطعم الشام".reversed()))
        assertEquals("مرحبا 123", inLeesvolgorde("123 " + "مرحبا".reversed()))
        assertEquals("GATE 4", inLeesvolgorde("GATE 4"))
    }

    @Test
    fun arabischeLezerAlleenBijTwijfel() {
        assertFalse(isTwijfel(Gelezen("Totaal € 12,50", 0.95f), 9f))
        assertFalse(isTwijfel(Gelezen("台北車站出口", 1f), 6.5f))
        // alleen "123" gelezen op een brede regel
        assertTrue(isTwijfel(Gelezen("123", 1f), 6f))
        assertEquals("مرحبا 123", kiesLezing(Gelezen("123", 1f), Gelezen("123 " + "مرحبا".reversed(), 1f)).tekst)
        assertEquals("ラーメン", kiesLezing(Gelezen("ラーメン", 0.7f), Gelezen("5-x", 0.6f)).tekst)
    }
}
