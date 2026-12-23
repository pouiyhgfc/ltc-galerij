package nl.ltc.galerij.ui.mappen

import nl.ltc.galerij.index.MapInfo
import org.junit.Assert.assertEquals
import org.junit.Test

class MapTegelTest {
    private fun map(pad: String, aantal: Int) = MapInfo(
        pad = pad, naam = pad.substringAfterLast('/'), aantal = aantal,
        nieuwsteUtc = 0, omslagId = 1, omslagIsVideo = false, omslagGeneratie = 1,
    )

    @Test
    fun bovenliggendeMapAlleenBijDubbeleNaam() {
        val lijst = listOf(map("/a/2025/Japan", 96), map("/a/2026/Japan", 412), map("/a/Camera", 1204))
        val dubbel = dubbeleNamen(lijst)
        assertEquals(setOf("Japan"), dubbel)
        assertEquals("412, in 2026", mapOnderregel(lijst[1], dubbel))
        assertEquals("1.204", mapOnderregel(lijst[2], dubbel))
    }
}
