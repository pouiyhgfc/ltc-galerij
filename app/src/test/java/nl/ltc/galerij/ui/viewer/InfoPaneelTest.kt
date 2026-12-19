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
    fun tijdzoneOpmaakVoorIanaOffsetEnTerugval() {
        val zomer = Instant.parse("2026-07-15T12:00:00Z").toEpochMilli()
        val winter = Instant.parse("2026-12-18T12:00:00Z").toEpochMilli()

        assertEquals("Asia/Tokyo (UTC+9)", formatteerTijdzone(winter, "Asia/Tokyo", ZoneId.of("Europe/Amsterdam")))
        assertEquals("Europe/Amsterdam (UTC+2)", formatteerTijdzone(zomer, "Europe/Amsterdam", ZoneId.of("UTC")))
        assertEquals("Europe/Amsterdam (UTC+1)", formatteerTijdzone(winter, "Europe/Amsterdam", ZoneId.of("UTC")))
        assertEquals("Asia/Kolkata (UTC+5:30)", formatteerTijdzone(winter, "Asia/Kolkata", ZoneId.of("UTC")))
        assertEquals("UTC+9", formatteerTijdzone(winter, "+09:00", ZoneId.of("Europe/Amsterdam")))
        assertEquals("UTC-3:30", formatteerTijdzone(winter, "-03:30", ZoneId.of("Europe/Amsterdam")))
        assertEquals("UTC", formatteerTijdzone(winter, "Z", ZoneId.of("Europe/Amsterdam")))
        assertEquals("UTC+1 (apparaat)", formatteerTijdzone(winter, null, ZoneId.of("Europe/Amsterdam")))
    }

    @Test
    fun coordinatenOpmaakValideertEnGebruiktPunt() {
        assertEquals("35.67620, 139.65030", formatteerCoordinaten(35.6762, 139.6503))
        assertEquals("-33.86880, 151.20930", formatteerCoordinaten(-33.8688, 151.2093))
        assertNull(formatteerCoordinaten(0.0, 0.0))
        assertNull(formatteerCoordinaten(null, 4.9))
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
        val lijst = Bron.Lijst(listOf(42L, 17L, 9L))
        assertEquals(lijst, Bron.vanRoute(lijst.routeWaarde()))
        assertEquals(Bron.Alles, Bron.vanRoute("lijst:"))
    }
}
