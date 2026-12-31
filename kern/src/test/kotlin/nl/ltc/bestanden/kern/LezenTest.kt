package nl.ltc.bestanden.kern

import java.io.File
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LezenTest {
    private val map = proefMap()
    private fun namen(w: Weergave = Weergave()) = (MapLezer().lees(map, w) as MapInhoud.Goed).items.map { it.naam }

    @Test fun mappenEerstEnGetallenOpWaarde() {
        listOf("foto10.jpg", "Foto2.jpg", "foto1.jpg").forEach { File(map, it).maak("x") }
        File(map, "zomer").mkdir()
        assertEquals(listOf("zomer", "foto1.jpg", "Foto2.jpg", "foto10.jpg"), namen())
        assertEquals(listOf("zomer", "foto10.jpg", "Foto2.jpg", "foto1.jpg"), namen(Weergave(oplopend = false)))
    }

    @Test fun verborgenEnEigenBestanden() {
        listOf(".geheim", "gewoon", "$TIJDELIJK_BEGIN-1").forEach { File(map, it).maak("x") }
        File(map, PRULLENBAK_MAP).mkdir()
        assertEquals(listOf("gewoon"), namen())
        assertEquals(listOf(".geheim", "gewoon"), namen(Weergave(metVerborgen = true)))
    }

    @Test fun wegEnGeenToegang() {
        assertEquals(MapInhoud.Weg, MapLezer().lees(File(map, "bestaat niet")))
        // een gewoon bestand is geen leesbare map; een map zonder rechten kan alleen getest worden als je geen beheerder bent
        val dicht = File(map, "dicht").apply { mkdir(); setReadable(false, false) }
        if (dicht.list() == null) assertEquals(MapInhoud.GeenToegang, MapLezer().lees(dicht))
        dicht.setReadable(true, false)
    }

    @Test fun tienduizendBestanden() {
        repeat(10_000) { File(map, "b$it.txt").createNewFile() }
        val start = System.nanoTime()
        val gelezen = namen()
        println("10.000 bestanden gelezen en gesorteerd in ${(System.nanoTime() - start) / 1_000_000} ms")
        assertEquals(List(10_000) { "b$it.txt" }, gelezen)
    }

    @Test fun boomOpenDichtEnVerversen() = runBlocking {
        File(map, "a/b/c.txt").maak("1")
        File(map, "z.txt").maak("2")
        val boom = Boom(MapLezer())
        fun rijen() = boom.staat.value.rijen.map { "${it.diepte}${it.naam}" }
        boom.begin(listOf(Opslag("x", "Telefoon", map)), emptyList(), null)
        assertEquals(listOf("0Telefoon", "1a", "1z.txt"), rijen())
        boom.tik(File(map, "a").path)
        boom.tik(File(map, "a/b").path)
        assertEquals(listOf("0Telefoon", "1a", "2b", "3c.txt", "1z.txt"), rijen())
        assertEquals(File(map, "a/b").path, boom.staat.value.huidigeMap)

        // bij het kiezen van een doelmap wordt een open map eerst de huidige en blijft hij open
        boom.tik(File(map, "a").path, eerstKiezen = true)
        assertEquals(5, rijen().size)
        assertEquals(File(map, "a").path, boom.staat.value.huidigeMap)

        // andere app gooit de huidige map weg
        boom.tik(File(map, "a/b").path, eerstKiezen = true)
        File(map, "a/b").deleteRecursively()
        boom.ververs()
        assertEquals(listOf("0Telefoon", "1a", "2Lege map", "1z.txt"), rijen())
        assertEquals(File(map, "a").path, boom.staat.value.huidigeMap)

        File(map, "a/.geheim").maak("x")
        boom.ververs()
        assertEquals("Alleen verborgen bestanden", boom.staat.value.rijen[2].naam)

        assertTrue(boom.terug())
        assertEquals(listOf("0Telefoon", "1a", "1z.txt"), rijen())
        assertEquals(false, boom.terug())
        assertEquals(boom.staat.value.rijen.size, boom.staat.value.rijen.map { it.sleutel }.toSet().size)
    }

    @Test fun boomToontDiepeMapEnOnthoudt() = runBlocking {
        File(map, "a/b/c/d.txt").maak("1")
        val opslag = listOf(Opslag("x", "Telefoon", map))
        val boom = Boom(MapLezer())
        boom.begin(opslag, emptyList(), null)
        boom.toon(File(map, "a/b/c").path)
        assertEquals(File(map, "a/b/c").path, boom.staat.value.huidigeMap)
        val nieuw = Boom(MapLezer())
        nieuw.begin(opslag, boom.openMappen(), boom.staat.value.huidigeMap)
        assertEquals(boom.staat.value, nieuw.staat.value)
        // de map is weg als de app opnieuw start
        File(map, "a").deleteRecursively()
        nieuw.begin(opslag, boom.openMappen(), boom.staat.value.huidigeMap)
        assertEquals(map.path, nieuw.staat.value.huidigeMap)
    }

    @Test fun naamRegels() {
        for (slecht in listOf("", " ", ".", "..", "a/b", "é".repeat(128), PRULLENBAK_MAP, "a:b.txt", "wat?")) assertNotNull(slecht, NaamRegels.fout(slecht, false))
        for (goed in listOf("foto 😀.jpg", "punt.", "é".repeat(127))) assertNull(goed, NaamRegels.fout(goed, false))
        assertNotNull(NaamRegels.fout("punt.", true))
        fun nr(naam: String, isMap: Boolean, vararg bezet: String) =
            NaamRegels.genummerd(naam, isMap) { it in bezet.map(NaamRegels::sleutel) }
        assertEquals("a (2).txt", nr("a.txt", false, "A.TXT"))
        assertEquals("a (3).txt", nr("a.txt", false, "a.txt", "a (2).TXT"))
        assertEquals("v1.2 (2)", nr("v1.2", true, "v1.2"))
        assertEquals(".profiel (2)", nr(".profiel", false, ".profiel"))
        assertNull(NaamRegels.fout(nr("😀".repeat(63) + ".jpg", false), false))
    }

    @Test fun zoekenEnRuimte() = runBlocking {
        File(map, "Ouders/Café foto.jpg").maak("12345")
        File(map, "Ouders/diep/factuur.pdf").maak("123")
        File(map, "$PRULLENBAK_MAP/items/x/inhoud").maak("weg")
        val raak = Zoeker().zoek(listOf(map), "CAFE fot", false).toList().flatten().map { it.naam }
        assertEquals(listOf("Café foto.jpg"), raak)
        assertEquals(emptyList<Any>(), Zoeker().zoek(listOf(map), "inhoud", true).toList())
        val ruimte = Ruimte.meet(map)!!
        assertEquals(MapGrootte(File(map, "Ouders").path, 8, 2), ruimte.van(File(map, "Ouders").path))
        assertEquals(listOf("Café foto.jpg" to 5L, "diep" to 3L), ruimte.kinderen(File(map, "Ouders")).map { it.first.naam to it.second })
        assertNull(Ruimte.meet(map, gestopt = { true }))
    }
}
