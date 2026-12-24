package nl.ltc.galerij.mappen

import nl.ltc.galerij.index.MapInfo
import nl.ltc.galerij.miniatuur.Miniatuur
import nl.ltc.galerij.regels.Verbergregel.BIBLIOTHEEK
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MappenBoomTest {
    private fun map(pad: String, aantal: Int, nieuwste: Long, omslag: Long = nieuwste) =
        MapInfo(
            pad = pad, naam = pad.substringAfterLast('/'), aantal = aantal, nieuwsteUtc = nieuwste,
            omslagId = omslag, omslagIsVideo = omslag == 7L, omslagGeneratie = 3,
        )

    @Test fun jarenAflopendDanTripsOpDatum() {
        val boom = MappenBoom(
            listOf(
                map("$BIBLIOTHEEK/2025/x", 1, 10),
                map("$BIBLIOTHEEK/2026/y", 1, 20),
                map("$BIBLIOTHEEK/Okinawa", 1, 50),
                map("$BIBLIOTHEEK/Japan", 1, 90),
                map("$BIBLIOTHEEK/Alpha", 1, 50),
            ),
        )
        assertEquals(
            listOf("2026", "2025", "Japan", "Alpha", "Okinawa"),
            boom.kinderen(BIBLIOTHEEK).map { it.naam },
        )
    }

    @Test fun totaalTeltSubmappenMee() {
        val boom = MappenBoom(
            listOf(
                map("$BIBLIOTHEEK/2026", 2, 5, omslag = 1),
                map("$BIBLIOTHEEK/2026/Japan", 3, 9, omslag = 7),
                map("$BIBLIOTHEEK/2026/Japan/Kyoto", 4, 8, omslag = 3),
            ),
        )
        val jaar = boom.kinderen(BIBLIOTHEEK).single()
        assertEquals(Knoop("$BIBLIOTHEEK/2026", "2026", totaal = 9, nieuwsteUtc = 9, omslag = Miniatuur(7, true, 3)), jaar)
        assertEquals(7, boom.kinderen("$BIBLIOTHEEK/2026").single().totaal)
    }

    @Test fun tussenmapZonderFotosBestaat() {
        val boom = MappenBoom(listOf(map("$BIBLIOTHEEK/2026/Japan", 1, 1)))
        assertTrue(boom.bestaat(BIBLIOTHEEK))
        assertTrue(boom.bestaat("$BIBLIOTHEEK/2026"))
        assertFalse(boom.bestaat("$BIBLIOTHEEK/2025"))
    }

    @Test fun ontbrekendeBibliotheekBestaatNiet() {
        assertFalse(MappenBoom(emptyList()).bestaat(BIBLIOTHEEK))
        assertFalse(MappenBoom(listOf(map("/storage/emulated/0/DCIM/Camera", 3, 1))).bestaat(BIBLIOTHEEK))
        assertEquals(emptyList<Knoop>(), MappenBoom(emptyList()).kinderen(BIBLIOTHEEK))
    }

    @Test fun zonderBibliotheekBegintHijBijDeTelefoon() {
        val boom = MappenBoom(listOf(map("/storage/emulated/0/DCIM/Camera", 3, 1)))
        assertEquals(MappenBoom.TELEFOON, boom.wortel())
        assertEquals(listOf("DCIM"), boom.kinderen(boom.wortel()).map { it.naam })
        assertEquals(listOf("Telefoon", "DCIM"), boom.kruimels("/storage/emulated/0/DCIM", boom.wortel()).map { it.first })
        assertEquals(BIBLIOTHEEK, MappenBoom(listOf(map("$BIBLIOTHEEK/2026", 1, 1))).wortel())
    }

    @Test fun hoofdletterverschilBlijftApart() {
        val boom = MappenBoom(listOf(map("$BIBLIOTHEEK/2026/Japan", 1, 2), map("$BIBLIOTHEEK/2026/japan", 1, 1)))
        assertEquals(listOf("Japan", "japan"), boom.kinderen("$BIBLIOTHEEK/2026").map { it.naam })
    }

    @Test fun prefixIsGeenOuder() {
        // "2026b" hoort niet onder "2026"
        val boom = MappenBoom(listOf(map("$BIBLIOTHEEK/2026", 1, 1), map("$BIBLIOTHEEK/2026b", 1, 2)))
        assertEquals(1, boom.kinderen(BIBLIOTHEEK).first { it.naam == "2026" }.totaal)
    }

    @Test fun kruimelsVanafBibliotheek() {
        assertEquals(
            listOf(
                "Fotobibliotheek" to BIBLIOTHEEK,
                "2026" to "$BIBLIOTHEEK/2026",
                "Japan" to "$BIBLIOTHEEK/2026/Japan",
            ),
            MappenBoom(emptyList()).kruimels("$BIBLIOTHEEK/2026/Japan", BIBLIOTHEEK),
        )
        assertEquals(listOf("Fotobibliotheek" to BIBLIOTHEEK), MappenBoom(emptyList()).kruimels(BIBLIOTHEEK, BIBLIOTHEEK))
    }
}
