package nl.ltc.galerij.toegang

import org.junit.Assert.assertEquals
import org.junit.Test

class ToegangTest {
    @Test fun alleRechtenIsVolledig() = assertEquals(ToegangStatus.VOLLEDIG, bepaalStatus(true, true, false))
    @Test fun alleenGeselecteerdIsGedeeltelijk() = assertEquals(ToegangStatus.GEDEELTELIJK, bepaalStatus(false, false, true))
    @Test fun nietsIsGeen() = assertEquals(ToegangStatus.GEEN, bepaalStatus(false, false, false))
    @Test fun alleenFotosIsGeen() = assertEquals(ToegangStatus.GEEN, bepaalStatus(true, false, false))
}
