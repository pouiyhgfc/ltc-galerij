package nl.ltc.galerij.ui.viewer

import org.junit.Assert.assertEquals
import org.junit.Test

class ViewerLijstTest {
    @Test
    fun terugOpDeOudePlek() {
        assertEquals(listOf(1L, 2L, 3L), listOf(1L, 3L).metOp(1, 2L))
        assertEquals(listOf(1L, 2L, 3L), listOf(1L, 2L).metOp(2, 3L))
        // intussen is er nog een weg
        assertEquals(listOf(1L, 9L), listOf(1L).metOp(5, 9L))
        assertEquals(listOf(9L), emptyList<Long>().metOp(0, 9L))
        assertEquals(listOf(1L, 2L), listOf(1L, 2L).metOp(0, 2L))
    }
}
