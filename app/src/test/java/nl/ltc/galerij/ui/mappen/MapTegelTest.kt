package nl.ltc.galerij.ui.mappen

import org.junit.Assert.assertEquals
import org.junit.Test

class MapTegelTest {
    @Test
    fun aantalMetPuntBijDuizendtallen() {
        assertEquals("96", formatteerAantal(96))
        assertEquals("1.204", formatteerAantal(1204))
    }
}
