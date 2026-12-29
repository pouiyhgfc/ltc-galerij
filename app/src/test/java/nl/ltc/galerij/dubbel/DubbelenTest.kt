package nl.ltc.galerij.dubbel

import nl.ltc.galerij.index.MediaItem
import nl.ltc.galerij.regels.Verbergregel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.sin

class DubbelenTest {
    private val camera = "/storage/emulated/0/DCIM/Camera"
    private val bibliotheek = "${Verbergregel.BIBLIOTHEEK}/2026"

    /** een verzonnen landschap; [schuif] is een deel van de breedte */
    private fun vinger(b: Int, h: Int, schuif: Float = 0f, soort: Float = 1f): Vinger = maakVinger(
        FloatArray(b * h) { i ->
            val x = (i % b + 0.5f) / b + schuif
            val y = (i / b + 0.5f) / h
            128f + 60f * sin(x * 9f * soort + y * 4f) + 50f * sin(x * 23f - y * 17f * soort)
        },
        b, h,
    )

    private fun item(id: Long, map: String = camera, breedte: Int = 4000, moment: Long = 0L, naam: String = "IMG_$id.jpg", grootte: Long = 100L) =
        MediaItem(id, map, naam, "image/jpeg", false, moment, grootte, breedte, breedte * 3 / 4, null, 1L)

    private fun ids(groepen: List<DubbelGroep>) = groepen.map { g -> g.items.map { it.id } }

    @Test
    fun kleinereVersieIsHetzelfdeEnVerschovenNiet() {
        assertTrue(zelfdeBeeld(vinger(512, 384), vinger(320, 240)))
        assertFalse("iets opzij gelopen", zelfdeBeeld(vinger(512, 384), vinger(512, 384, schuif = 0.02f)))
        assertFalse("andere foto", zelfdeBeeld(vinger(512, 384), vinger(512, 384, soort = 1.6f)))
        assertFalse("bijgesneden", zelfdeBeeld(vinger(512, 384), vinger(512, 512)))
    }

    @Test
    fun egaleFotoIsNooitZeker() {
        val zwart = maakVinger(FloatArray(100 * 75) { 4f }, 100, 75)
        assertFalse(zelfdeBeeld(zwart, zwart))
    }

    @Test
    fun preciesGelijkHoudtDieInDeFotobibliotheek() {
        val groepen = zoekGroepen(listOf(item(1), item(2, bibliotheek), item(3)), mapOf(1L to "a", 2L to "a", 3L to "b"), emptyMap())
        assertEquals(listOf(listOf(2L, 1L)), ids(groepen))
        assertTrue(groepen.single().precies)
        assertEquals(setOf(1L), aangevinkt(groepen, emptyMap()))
    }

    @Test
    fun lijktHetzelfdeStaatNietAangevinktMaarEenKopieDaarvanWel() {
        val groot = vinger(512, 384)
        val klein = vinger(320, 240)
        val items = listOf(item(1), item(2, naam = "IMG-20261201-WA0001.jpg", breedte = 1600, moment = 5_000L), item(3))
        val groepen = zoekGroepen(items, mapOf(1L to "a", 3L to "a"), mapOf(1L to groot, 2L to klein, 3L to groot))
        assertEquals(listOf(listOf(1L, 3L, 2L)), ids(groepen))
        assertFalse(groepen.single().precies)
        assertEquals(setOf(3L), aangevinkt(groepen, emptyMap()))
    }

    @Test
    fun kortNaElkaarIsEenAndereFoto() {
        assertFalse(tijdPast(item(1, moment = 10_000L), item(2, moment = 12_000L)))
        assertFalse("reeksopname", tijdPast(item(1, moment = 10_100L), item(2, moment = 10_300L)))
        assertTrue("zonder milliseconden", tijdPast(item(1, moment = 10_100L), item(2, moment = 10_000L)))
        assertTrue("andere tijdzone", tijdPast(item(1), item(2, moment = 3_600_000L)))
    }

    @Test
    fun schermafbeeldingenEnBewerkteKopieenAlleenAlsZeGelijkZijn() {
        assertFalse(item(1, naam = "Screenshot_2026.jpg").opBeeldVergelijken())
        assertFalse(item(1, map = "/storage/emulated/0/Pictures/LTC Bewerkt").opBeeldVergelijken())
        assertTrue(item(1).opBeeldVergelijken())
    }

    @Test
    fun bijGelijkeScherpteBlijftDieMetPlek() {
        val zonder = item(1, bibliotheek)
        val met = item(2).copy(lat = 25.0, lon = 121.5)
        val beeld = vinger(512, 384)
        val groepen = zoekGroepen(listOf(zonder, met), emptyMap(), mapOf(1L to beeld, 2L to beeld))
        assertEquals(listOf(listOf(2L, 1L)), ids(groepen))
        assertEquals(setOf(1L), mindere(groepen.single()))
    }

    @Test
    fun allesAanGooitNooitDeEnigePlekWeg() {
        val scherp = item(1)
        val kleinMetPlek = item(2, breedte = 1600).copy(lat = 25.0, lon = 121.5)
        val kleinZonder = item(3, breedte = 1600)
        val groep = DubbelGroep(listOf(scherp, kleinMetPlek, kleinZonder), false, emptySet())
        assertEquals(setOf(3L), mindere(groep))
    }

    @Test
    fun erBlijftAltijdEenOver() {
        val groep = DubbelGroep(listOf(item(1), item(2), item(3)), true, setOf(2L, 3L))
        assertEquals(setOf(2L, 3L), aangevinkt(listOf(groep), mapOf(1L to true)))
        val keuze = wissel(groep, setOf(2L, 3L), 1L)
        assertEquals("de getikte gaat weg, een andere blijft", setOf(1L, 3L), aangevinkt(listOf(groep), keuze))
    }
}
