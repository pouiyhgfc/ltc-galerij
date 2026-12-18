package nl.ltc.galerij.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class TabTest {
    @Test
    fun volgordeIsVast() {
        assertEquals(listOf("Alles", "Mappen", "Structuur", "Kaart"), Tab.entries.map { it.label })
    }
}
