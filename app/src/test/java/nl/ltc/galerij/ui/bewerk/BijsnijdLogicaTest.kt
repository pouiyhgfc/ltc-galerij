package nl.ltc.galerij.ui.bewerk

import nl.ltc.galerij.bewerk.Uitsnede
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BijsnijdLogicaTest {

    @Test
    fun verhoudingLabelsEnParenVolgenOrientatie() {
        assertNull(Verhouding.VRIJ.verhoudingVoor(isStaand = false))
        assertEquals("Vrij", Verhouding.VRIJ.label(isStaand = true))
        assertEquals(1 to 1, Verhouding.VIERKANT.verhoudingVoor(isStaand = true))
        assertEquals("1:1", Verhouding.VIERKANT.label(isStaand = false))

        assertEquals("4:3", Verhouding.VIER_DRIE.label(isStaand = false))
        assertEquals("3:4", Verhouding.VIER_DRIE.label(isStaand = true))
        assertEquals("3:2", Verhouding.DRIE_TWEE.label(isStaand = false))
        assertEquals("2:3", Verhouding.DRIE_TWEE.label(isStaand = true))
        assertEquals("16:9", Verhouding.ZESTIEN_NEGEN.label(isStaand = false))
        assertEquals("9:16", Verhouding.ZESTIEN_NEGEN.label(isStaand = true))
    }

    @Test
    fun rectNaarUitsnedeEnTerugLiggendEnStaand() {
        val liggend = rectNaarUitsnede(400, 300, 3600, 2700, 4000, 3000)
        assertEquals(0.1f, liggend.links, 1e-5f)
        assertEquals(0.1f, liggend.boven, 1e-5f)
        assertEquals(0.9f, liggend.rechts, 1e-5f)
        assertEquals(0.9f, liggend.onder, 1e-5f)
        assertArrayEquals(intArrayOf(400, 300, 3600, 2700), uitsnedeNaarRectWaarden(liggend, 4000, 3000))

        val staand = rectNaarUitsnede(300, 800, 2700, 3600, 3000, 4000)
        assertEquals(0.1f, staand.links, 1e-5f)
        assertEquals(0.2f, staand.boven, 1e-5f)
        assertEquals(0.9f, staand.rechts, 1e-5f)
        assertEquals(0.9f, staand.onder, 1e-5f)
        assertArrayEquals(intArrayOf(300, 800, 2700, 3600), uitsnedeNaarRectWaarden(staand, 3000, 4000))
    }

    @Test
    fun rondHoekAfEnFormatteerHoek() {
        assertEquals(0f, rondHoekAf(-0.0f), 0f)
        assertEquals("0,0°", formatteerHoek(0f))
        assertEquals("0,0°", formatteerHoek(-0.1f))
        assertEquals("+10,5°", formatteerHoek(10.4f))
        assertEquals("-4,0°", formatteerHoek(-4.2f))
        assertEquals(45f, rondHoekAf(60f), 0f)
        assertEquals(-45f, rondHoekAf(-60f), 0f)
    }

    @Test
    fun berekenUitsnedeVoorVerhouding() {
        val vierkantOpLiggend = berekenUitsnedeVoorVerhouding(4000, 3000, 1, 1)
        assertEquals(0.125f, vierkantOpLiggend.links, 1e-5f)
        assertEquals(0.875f, vierkantOpLiggend.rechts, 1e-5f)
        assertEquals(0f, vierkantOpLiggend.boven, 1e-5f)
        assertEquals(1f, vierkantOpLiggend.onder, 1e-5f)

        val zestienNegenOpLiggend = berekenUitsnedeVoorVerhouding(4000, 3000, 16, 9)
        assertEquals(0f, zestienNegenOpLiggend.links, 1e-5f)
        assertEquals(1f, zestienNegenOpLiggend.rechts, 1e-5f)
        assertEquals(0.125f, zestienNegenOpLiggend.boven, 1e-5f)
        assertEquals(0.875f, zestienNegenOpLiggend.onder, 1e-5f)

        val drieVierOpLiggend = berekenUitsnedeVoorVerhouding(4000, 3000, 3, 4)
        assertEquals(0.21875f, drieVierOpLiggend.links, 1e-5f)
        assertEquals(0.78125f, drieVierOpLiggend.rechts, 1e-5f)
        assertEquals(0f, drieVierOpLiggend.boven, 1e-5f)
        assertEquals(1f, drieVierOpLiggend.onder, 1e-5f)
    }

    @Test
    fun uitsnedeGelijkEnPastBijVerhouding() {
        val a = Uitsnede(0.1f, 0.2f, 0.9f, 0.8f)
        val afgerond = Uitsnede(0.1f + 1f / 2048f, 0.2f, 0.9f - 1f / 2048f, 0.8f)
        val anders = Uitsnede(0.15f, 0.2f, 0.9f, 0.8f)

        assertTrue(uitsnedeGelijk(a, afgerond))
        assertFalse(uitsnedeGelijk(a, anders))

        val vierkant = berekenUitsnedeVoorVerhouding(4000, 3000, 1, 1)
        assertTrue(pastBijVerhouding(vierkant, 4000, 3000, Verhouding.VIERKANT, isStaand = false))
        assertFalse(pastBijVerhouding(Uitsnede(), 4000, 3000, Verhouding.VIERKANT, isStaand = false))
        assertTrue(pastBijVerhouding(Uitsnede(), 4000, 3000, Verhouding.VRIJ, isStaand = false))
    }
}
