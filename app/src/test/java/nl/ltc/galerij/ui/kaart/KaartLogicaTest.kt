package nl.ltc.galerij.ui.kaart

import nl.ltc.galerij.index.KaartPunt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class KaartLogicaTest {
    @Test
    fun moetGroepOpenenBijKleineGroepHogeZoomOfGelijkePlek() {
        assertTrue(moetGroepOpenen(aantalPunten = 200, huidigeZoom = 3.0, expansieZoom = 12))
        assertTrue(moetGroepOpenen(aantalPunten = 12, huidigeZoom = 2.0, expansieZoom = 8))
        assertFalse(moetGroepOpenen(aantalPunten = 201, huidigeZoom = 5.0, expansieZoom = 10))
        assertTrue(moetGroepOpenen(aantalPunten = 500, huidigeZoom = 15.0, expansieZoom = 18))
        assertTrue(moetGroepOpenen(aantalPunten = 500, huidigeZoom = 10.0, expansieZoom = 10))
    }

    @Test
    fun startCameraGebruiktNieuwstePuntOfTerugval() {
        assertEquals(StartCamera(52.1, 5.1, 2.0), berekenStartCamera(emptyList()))
        val punten = listOf(
            KaartPunt(id = 10L, lat = 35.6762, lon = 139.6503, momentUtc = 2000L),
            KaartPunt(id = 5L, lat = 52.3676, lon = 4.9041, momentUtc = 1000L),
        )
        assertEquals(StartCamera(35.6762, 139.6503, 5.0), berekenStartCamera(punten))
    }

    @Test
    fun geoJsonGebruiktLengtegraadEerstEnSlaatOngeldigePuntenOver() {
        assertEquals("""{"type":"FeatureCollection","features":[]}""", bouwGeoJson(emptyList()))
        val punten = listOf(
            KaartPunt(id = 7L, lat = 35.6762, lon = 139.6503, momentUtc = 1000L),
            KaartPunt(id = 8L, lat = Double.NaN, lon = 4.9, momentUtc = 900L),
            KaartPunt(id = 9L, lat = 52.3676, lon = 4.9041, momentUtc = 800L),
        )
        assertEquals(
            """{"type":"FeatureCollection","features":[""" +
                """{"type":"Feature","geometry":{"type":"Point","coordinates":[139.6503,35.6762]},"properties":{"id":7}},""" +
                """{"type":"Feature","geometry":{"type":"Point","coordinates":[4.9041,52.3676]},"properties":{"id":9}}""" +
                """]}""",
            bouwGeoJson(punten),
        )
    }

    @Test
    fun tekstenVoorTellerEnGroep() {
        assertEquals("1 foto met locatie", formatteerKaartTeller(1, false))
        assertEquals("142 items met locatie (leest nog…)", formatteerKaartTeller(142, true))
        assertEquals("1 item", formatteerGroepTitel(1, 1))
        assertEquals("25 items", formatteerGroepTitel(25, 25))
        assertEquals("200 van 412 items", formatteerGroepTitel(200, 412))
    }
}
