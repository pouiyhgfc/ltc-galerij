package nl.ltc.galerij.ui.theme

import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Test

class LtcKleurenTest {
    @Test
    fun accentIsZachtOranje() {
        assertEquals(Color(0xFFE8925A), LtcKleuren.accent)
    }

    @Test
    fun vlak0IsZwart() {
        assertEquals(Color.Black, LtcKleuren.vlak0)
    }
}
