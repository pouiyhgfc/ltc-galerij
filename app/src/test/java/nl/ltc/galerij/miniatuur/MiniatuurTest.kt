package nl.ltc.galerij.miniatuur

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class MiniatuurTest {
    @Test fun sleutelBevatIdEnGeneratie() {
        assertEquals("miniatuur-5-9", Miniatuur(5, false, 9).sleutel())
    }

    @Test fun nieuweGeneratieGeeftNieuweSleutel() {
        assertNotEquals(Miniatuur(5, false, 9).sleutel(), Miniatuur(5, false, 10).sleutel())
    }
}
