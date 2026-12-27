package nl.ltc.galerij.ui.viewer

import androidx.compose.ui.geometry.Offset
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OmlaagSluitenTest {
    @Test
    fun alleenDuidelijkOmlaag() {
        assertTrue(isOmlaag(Offset(4f, 20f)))
        assertFalse("schuin is bladeren", isOmlaag(Offset(-15f, 18f)))
        assertFalse("omhoog doet niets", isOmlaag(Offset(0f, -20f)))
    }

    @Test
    fun verOfSnelGenoeg() {
        assertTrue("ver en rustig", gaatDicht(300f, 0f, 2f))
        assertTrue("kort en snel", gaatDicht(80f, 2000f, 2f))
        assertFalse("kort en rustig", gaatDicht(80f, 100f, 2f))
        assertFalse("weer omhoog geduwd", gaatDicht(300f, -900f, 2f))
    }
}
