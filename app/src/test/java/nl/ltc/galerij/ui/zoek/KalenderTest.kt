package nl.ltc.galerij.ui.zoek

import nl.ltc.galerij.zoek.Periode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth

class KalenderTest {
    private val a = LocalDate.of(2026, 3, 10)
    private val b = LocalDate.of(2026, 3, 14)

    @Test
    fun eersteEnTweedeTikGevenEenPeriode() {
        assertNull(DagKeuze().periode)
        assertEquals(Periode(a, a), DagKeuze().tik(a).periode)
        assertEquals(Periode(a, b), DagKeuze().tik(a).tik(b).periode)
        assertEquals(Periode(a, b), DagKeuze().tik(b).tik(a).periode)
        assertEquals(Periode(a, a), DagKeuze().tik(a).tik(a).periode)
        assertEquals(DagKeuze(b), DagKeuze().tik(a).tik(b).tik(b))
    }

    @Test
    fun altijdZesWekenVanafMaandag() {
        for (n in 0L..30L) {
            val maand = YearMonth.of(2025, 1).plusMonths(n)
            val vakken = maandVakken(maand)
            assertEquals(42, vakken.size)
            assertEquals(DayOfWeek.MONDAY, vakken.first().dayOfWeek)
            assertTrue(maand.atDay(1) in vakken.take(7) && maand.atEndOfMonth() in vakken)
        }
    }
}
