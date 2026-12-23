package nl.ltc.galerij.ui.bewerk

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LiniaalTest {
    @Test
    fun rondtAfOpStapEnBlijftBinnenBereik() {
        assertEquals(24f, Schaal.KLEUR.rondAf(24.4f), 0f)
        assertEquals(-100f, Schaal.KLEUR.rondAf(-180f), 0f)
        assertEquals(4.5f, Schaal.HOEK.rondAf(4.3f), 0f)
        assertEquals(45f, Schaal.HOEK.rondAf(60f), 0f)
        assertTrue(Schaal.HOEK.rondAf(-0.1f).equals(0f))
    }
}
