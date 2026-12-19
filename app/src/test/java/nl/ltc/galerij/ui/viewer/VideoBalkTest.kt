package nl.ltc.galerij.ui.viewer

import org.junit.Assert.assertEquals
import org.junit.Test

class VideoBalkTest {
    @Test fun halverwege() = assertEquals(0.5f, voortgang(30_000, 60_000), 0.0001f)
    @Test fun onbekendeDuurIsNul() = assertEquals(0f, voortgang(5_000, 0), 0f)
    @Test fun voorbijHetEindeBlijftEen() = assertEquals(1f, voortgang(70_000, 60_000), 0f)
    @Test fun negatiefBlijftNul() = assertEquals(0f, voortgang(-1, 60_000), 0f)
    @Test fun fractieNaarMs() = assertEquals(15_000L, naarPositieMs(0.25f, 60_000))
}
