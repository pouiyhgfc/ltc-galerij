package nl.ltc.galerij.ui.kaart

import nl.ltc.galerij.index.KaartPunt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class LandZoekerTest {
    private val zoeker = LandZoeker(File("src/main/assets/landen.bin").readBytes())

    @Test
    fun vindtLandenOokAanDeKustEnBijDeGrens() {
        assertEquals("TW", zoeker.zoek(25.0478, 121.5319)) // Taipei
        assertEquals("TW", zoeker.zoek(25.1500, 121.7600)) // haven van Keelung
        assertEquals("JP", zoeker.zoek(26.2124, 127.6809)) // Naha
        assertEquals("NL", zoeker.zoek(51.9225, 4.4792)) // Rotterdam
        assertEquals("NL", zoeker.zoek(50.8514, 5.6910)) // Maastricht
        assertEquals("BE", zoeker.zoek(51.2194, 4.4025)) // Antwerpen
        assertEquals("MA", zoeker.zoek(35.1681, -2.9335)) // Nador
        assertEquals("ID", zoeker.zoek(-6.2088, 106.8456)) // Jakarta
        assertEquals("HK", zoeker.zoek(22.3193, 114.1694))
        assertNull(zoeker.zoek(20.0, -40.0)) // Atlantische Oceaan
    }

    @Test
    fun groepeertMetMeesteFotosEerst() {
        val punten = listOf(
            KaartPunt(1, 51.92, 4.48, 1),
            KaartPunt(2, 25.05, 121.53, 2),
            KaartPunt(3, 22.63, 120.30, 3),
            KaartPunt(4, 20.0, -40.0, 4),
        )
        val landen = groepeerLanden(punten, zoeker::zoek)
        assertEquals(listOf("TW", "NL"), landen.map { it.code })
        assertEquals(2, landen[0].aantal)
        assertEquals(25.05, landen[0].noord, 0.0)
        assertEquals(22.63, landen[0].zuid, 0.0)
    }

    @Test
    fun elkLandHeeftEenVlag() {
        val vlaggen = File("src/main/assets/vlaggen").list().orEmpty().toSet()
        assertTrue(vlaggen.size > 230)
        assertTrue(listOf("tw", "jp", "nl", "ma", "id").all { "$it.webp" in vlaggen })
    }
}
