package nl.ltc.galerij.miniatuur

import org.junit.Assert.assertEquals
import org.junit.Test

class VooruitLadenTest {
    @Test
    fun laadtInDeScrolrichtingEnBlijftBinnenDeLijst() {
        assertEquals((31..54).toList(), vooruitTeLaden(eerste = 10, laatste = 30, omlaag = true, aantal = 500))
        assertEquals((9 downTo 0).toList(), vooruitTeLaden(eerste = 10, laatste = 30, omlaag = false, aantal = 500))
        assertEquals(listOf(31, 32), vooruitTeLaden(eerste = 10, laatste = 30, omlaag = true, aantal = 33))
    }
}
