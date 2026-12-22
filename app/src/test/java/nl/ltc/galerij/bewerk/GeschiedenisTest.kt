package nl.ltc.galerij.bewerk

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GeschiedenisTest {
    @Test
    fun ongedaanOpLegeGeschiedenisVerandertNiets() {
        val g = Geschiedenis()
        assertEquals(g, g.ongedaan())
    }

    @Test
    fun doeMetDezelfdeWaardeVoegtGeenStapToe() {
        val begin = Geschiedenis()
        val zelfde = begin.doe(Bewerking())
        assertTrue(zelfde.vorige.isEmpty())
        assertEquals(begin, zelfde)

        val stap1 = Bewerking(licht = 0.3f)
        val naEen = begin.doe(stap1)
        val nogmaals = naEen.doe(stap1)
        assertEquals(1, nogmaals.vorige.size)
        assertEquals(naEen, nogmaals)
    }

    @Test
    fun doeEnOngedaanHersteltVorigeStappen() {
        val begin = Bewerking()
        val stap1 = Bewerking(licht = 0.2f)
        val stap2 = Bewerking(licht = 0.2f, contrast = 0.4f)

        val g = Geschiedenis(begin).doe(stap1).doe(stap2)
        assertEquals(stap2, g.huidig)
        assertEquals(2, g.vorige.size)

        val terug1 = g.ongedaan()
        assertEquals(stap1, terug1.huidig)
        assertEquals(1, terug1.vorige.size)

        val terug2 = terug1.ongedaan()
        assertEquals(begin, terug2.huidig)
        assertTrue(terug2.vorige.isEmpty())

        assertEquals(terug2, terug2.ongedaan())
    }
}
