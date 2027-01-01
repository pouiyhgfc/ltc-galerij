package nl.ltc.galerij.ui.alles

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ZichtTest {
    /** lijst van 20 rijen van 100 hoog in een scherm van 500, [px] naar beneden gescrold */
    private fun op(px: Int): Zicht {
        val eerste = px / 100
        return Zicht.van(eerste, 20, 500, (eerste..minOf(19, (px + 499) / 100)).map { it * 100 - px..it * 100 - px + 100 })
    }

    @Test
    fun schuiftVloeiendVanBovenNaarOnder() {
        assertEquals(0f, op(0).fractie, 0.001f)
        assertEquals(0.5f, op(750).fractie, 0.001f)
        assertEquals("helemaal onderaan", 1f, op(1500).fractie, 0.001f)
        val stappen = (0..1500 step 10).map { op(it).fractie }
        assertTrue("nooit een sprong", stappen.zipWithNext().all { (a, b) -> b > a && b - a < 0.01f })
    }

    @Test
    fun slepenHaaltBeideEinden() {
        assertEquals(0, op(300).itemBij(0f))
        assertEquals(19, op(300).itemBij(1f))
    }

    @Test
    fun korteLijstHeeftGeenBalk() {
        assertTrue(op(0).langGenoeg)
        assertFalse(Zicht.van(0, 6, 500, (0..4).map { it * 100..it * 100 + 100 }).langGenoeg)
        assertFalse("leeg", Zicht.van(0, 0, 500, emptyList()).langGenoeg)
    }
}
