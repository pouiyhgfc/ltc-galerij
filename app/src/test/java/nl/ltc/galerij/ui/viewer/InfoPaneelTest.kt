package nl.ltc.galerij.ui.viewer

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.Instant
import java.time.ZoneId

class InfoPaneelTest {
    @Test
    fun datumTijdVolgtTijdzoneInNederlandsFormaat() {
        val moment = Instant.parse("2026-12-18T13:05:00Z").toEpochMilli()
        assertEquals("18 december 2026, 14:05", formatteerDatumTijd(moment, ZoneId.of("Europe/Amsterdam")))
        assertEquals("18 december 2026, 08:05", formatteerDatumTijd(moment, ZoneId.of("America/New_York")))
    }

    @Test
    fun grootteInMbMetKomma() {
        assertEquals("1,0 MB", formatteerGrootteMb(1_048_576L))
        assertEquals("4,2 MB", formatteerGrootteMb(4_404_019L))
        assertEquals("0,0 MB", formatteerGrootteMb(0L))
    }

    @Test
    fun afmetingenAlleenAlsBeidePositief() {
        assertEquals("4000 × 3000", formatteerAfmetingen(4000, 3000))
        assertNull(formatteerAfmetingen(0, 3000))
        assertNull(formatteerAfmetingen(4000, -1))
    }

    @Test
    fun bronVanRouteOntleedtAllesEnMap() {
        assertEquals(Bron.Alles, Bron.vanRoute("alles"))
        assertEquals(Bron.Alles, Bron.vanRoute(null))
        assertEquals(
            Bron.Map("/storage/emulated/0/DCIM/Camera"),
            Bron.vanRoute("map:/storage/emulated/0/DCIM/Camera"),
        )
        assertEquals(
            Bron.Map("/storage/emulated/0/Pictures/Japan & Bali"),
            Bron.vanRoute("map:/storage/emulated/0/Pictures/Japan & Bali"),
        )
    }
}
