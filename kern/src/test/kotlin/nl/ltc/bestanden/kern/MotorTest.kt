package nl.ltc.bestanden.kern

import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.CancellationException
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class MotorTest {
    private val o = Omgeving()
    private val a = o.a
    private fun f(pad: String, tekst: String = pad) = File(a, pad).maak(tekst)
    private fun d(pad: String) = File(a, pad).apply { mkdirs() }
    private fun geenRommel() {
        assertEquals(emptyList<File>(), a.walkTopDown().filter { it.name.startsWith(TIJDELIJK_BEGIN) }.toList())
        assertEquals(emptyList<OpenOpdracht>(), o.logboek.open())
    }

    @Test fun hernoemenOverschrijftNooit() {
        val x = f("x"); val y = f("y")
        assertThrows(BestaatAlFout::class.java) { Hernoemer.hernoem(x, y) }
        assertEquals("x", x.readText()); assertEquals("y", y.readText())
        Hernoemer.hernoem(x, File(a, "z"))
        assertEquals("x", File(a, "z").readText()); assertFalse(x.exists())
    }

    @Test fun kopierenBehoudtInhoudEnDatum() {
        val bron = f("van/groot.bin").apply { writeBytes(ByteArray(3_500_000) { (it * 7).toByte() }); setLastModified(1_600_000_000_000) }
        val leeg = f("van/leeg", "")
        val v = o.doe(Soort.KOPIEER, listOf(bron, leeg), d("naar"))
        assertEquals(2, v.gelukt)
        assertEquals(File(a, "van").foto(), File(a, "naar").foto())
        assertEquals(1_600_000_000_000, File(a, "naar/groot.bin").lastModified())
        geenRommel()
    }

    @Test fun stoppenLaatNietsHalfs() {
        val bron = f("groot").apply { writeBytes(ByteArray(5_000_000)) }
        val tmp = File(a, "tmp")
        var blokken = 0
        assertThrows(CancellationException::class.java) { Kopieerder().schrijf(bron, tmp, true, { blokken++ }, { blokken >= 2 }) }
        assertFalse(tmp.exists()); assertTrue(bron.exists())
    }

    @Test fun bronDieVerandertWordtNietGekopieerd() {
        val bron = f("film")
        val k = Kopieerder { if (it == Stap.TMP_HALF) FileOutputStream(bron, true).use { s -> s.write(1) } }
        assertThrows(BronVeranderdFout::class.java) { k.schrijf(bron, File(a, "tmp"), false, {}, { false }) }
        assertFalse(File(a, "tmp").exists())
    }

    @Test fun beschadigdeKopieWordtOntdekt() {
        val bron = f("foto", "abcdef")
        val k = Kopieerder { if (it == Stap.TMP_KLAAR) File(a, "tmp").writeText("abcdeX") }
        assertThrows(ControleFout::class.java) { k.schrijf(bron, File(a, "tmp"), true, {}, { false }) }
        assertFalse(File(a, "tmp").exists())
    }

    @Test fun prullenbakHeenEnTerug() {
        f("reis/dag1/a.jpg"); f("reis/b.jpg")
        val voor = File(a, "reis").foto()
        val item = o.prullenbak.weg(File(a, "reis"), Reden.VERWIJDERD)
        assertFalse(File(a, "reis").exists())
        assertEquals(listOf("reis"), o.prullenbak.alles(o.opslagA).map { it.naam })
        o.prullenbak.zetTerug(item)
        assertEquals(voor, File(a, "reis").foto())
        assertTrue(o.prullenbak.alles(o.opslagA).isEmpty())
    }

    @Test fun prullenbakRandgevallen() {
        val oud = o.prullenbak.weg(f("m/x", "1"), Reden.VERWIJDERD)
        val nieuw = o.prullenbak.weg(f("m/x", "2"), Reden.VERWIJDERD)
        File(a, "m").delete()
        o.prullenbak.zetTerug(oud) // maakt map m opnieuw
        assertEquals("1", File(a, "m/x").readText())
        assertThrows(BestaatAlFout::class.java) { o.prullenbak.zetTerug(nieuw) }
        assertEquals("2", nieuw.inhoud.readText())
        // beschadigde gegevens: het bestand blijft zichtbaar, zonder oude plek
        File(nieuw.map, "meta.json").writeText("{kapot")
        assertEquals(listOf(null), o.prullenbak.alles(o.opslagA).map { it.meta })
        // een oude plek buiten de opslag wordt niet vertrouwd
        File(nieuw.map, "meta.json").writeText("""{"id":"x","oudPad":"../../etc/x","isMap":false,"grootte":1,"verwijderdOp":1,"reden":"VERWIJDERD"}""")
        assertEquals(listOf(null), o.prullenbak.alles(o.opslagA).map { it.meta })
        for (plek in listOf(a, File(a, PRULLENBAK_MAP), nieuw.inhoud)) {
            assertThrows(KanNietWegFout::class.java) { o.prullenbak.weg(plek, Reden.VERWIJDERD) }
        }
        val buiten = f("buiten")
        assertThrows(java.io.IOException::class.java) { o.prullenbak.wisDefinitief(PrulItem(null, a, buiten, o.opslagA)) }
        assertTrue(buiten.exists())
        o.prullenbak.wisDefinitief(nieuw)
        assertTrue(o.prullenbak.alles(o.opslagA).isEmpty())
    }

    @Test fun wissenVolgtGeenKoppelingen() {
        val veilig = f("veilig/foto")
        val map = d("weg")
        java.nio.file.Files.createSymbolicLink(File(map, "link").toPath(), File(a, "veilig").toPath())
        o.prullenbak.wisDefinitief(o.prullenbak.weg(map, Reden.VERWIJDERD))
        assertTrue(veilig.exists())
    }

    @Test fun plannenDieGeweigerdWorden() {
        f("m/sub/x"); f("los")
        assertNotNull(o.weigering(Soort.KOPIEER, listOf(File(a, "m")), File(a, "m/sub")))
        assertNotNull(o.weigering(Soort.VERPLAATS, listOf(File(a, "m")), File(a, "m")))
        assertNotNull(o.weigering(Soort.VERPLAATS, listOf(File(a, "los")), a))
        assertNotNull(o.weigering(Soort.KOPIEER, listOf(File(a, "los")), File(a, "bestaat niet")))
        val krap = PlanMaker(o.opslagen) { 1000 }
        assertTrue(krap.maak(Opdracht.nieuw(Soort.KOPIEER, listOf(File(a, "los").path), File(a, "m").path)) is PlanUitkomst.Geweigerd)
        val stick = proefMap()
        val metStick = Omgeving(a, stick, bFat = true)
        assertNotNull(metStick.weigering(Soort.KOPIEER, listOf(f("reis.")), stick))
    }

    @Test fun naarEigenMapGeeftTweedeKopie() {
        f("reis/dag/a"); f("reis/b")
        val voor = File(a, "reis").foto()
        o.doe(Soort.KOPIEER, listOf(File(a, "reis")), a)
        assertEquals(voor, File(a, "reis").foto()); assertEquals(voor, File(a, "reis (2)").foto())
        // "overschrijven" mag hier niet eens als iemand het kiest
        o.doe(Soort.KOPIEER, listOf(File(a, "reis/b")), File(a, "reis")) { Keuze.OVERSCHRIJVEN }
        assertEquals("reis/b", File(a, "reis/b").readText()); assertEquals("reis/b", File(a, "reis/b (2)").readText())
        geenRommel()
    }

    @Test fun tweeBronnenMetDezelfdeNaam() {
        o.doe(Soort.VERPLAATS, listOf(f("een/x", "1"), f("twee/X", "2")), d("naar"))
        assertEquals(setOf("1", "2"), File(a, "naar").listFiles()!!.map { it.readText() }.toSet())
    }

    @Test fun samenvoegenMetElkeKeuze() {
        for (soort in Soort.entries) {
            val o = Omgeving(); val a = o.a
            fun f(p: String, t: String) = File(a, p).maak(t)
            f("van/m/over", "nieuw1"); f("van/m/beide", "nieuw2"); f("van/m/sla", "nieuw3"); f("van/m/uniek", "nieuw4"); f("van/m/sub/u", "nieuw5")
            f("naar/m/over", "oud1"); f("naar/m/beide", "oud2"); f("naar/m/sla", "oud3"); f("naar/m/eigen", "oud4")
            val v = o.doe(soort, listOf(File(a, "van/m")), File(a, "naar")) {
                when (it.bron.name) { "over" -> Keuze.OVERSCHRIJVEN; "beide" -> Keuze.BEIDE; else -> Keuze.OVERSLAAN }
            }
            val na = File(a, "naar/m").walkTopDown().filter { it.isFile }.associate { it.relativeTo(File(a, "naar/m")).path to it.readText() }
            assertEquals(
                mapOf("over" to "nieuw1", "beide" to "oud2", "beide (2)" to "nieuw2", "sla" to "oud3", "uniek" to "nieuw4", "sub/u" to "nieuw5", "eigen" to "oud4"),
                na,
            )
            assertEquals(listOf("sla"), v.overgeslagen.map { it.name })
            assertEquals(emptyList<Any>(), v.mislukt)
            val oud = o.prullenbak.alles(o.opslagA).single()
            assertEquals("oud1", oud.inhoud.readText()); assertEquals(Reden.OVERSCHREVEN, oud.meta!!.reden)
            // bij verplaatsen blijft alleen het overgeslagen bestand achter
            val over = File(a, "van").walkTopDown().filter { it.isFile }.map { it.name }.toSet()
            assertEquals(if (soort == Soort.VERPLAATS) setOf("sla") else setOf("over", "beide", "sla", "uniek", "u"), over)
        }
    }

    @Test fun tweeBronnenOverschrijvenElkaarNiet() {
        for (soort in Soort.entries) {
            val o = Omgeving(); val a = o.a
            val bronnen = listOf(File(a, "een/x.jpg").maak("1"), File(a, "twee/X.jpg").maak("2"))
            File(a, "naar/x.jpg").maak("oud")
            o.doe(soort, bronnen, File(a, "naar")) { if (it.magOverschrijven) Keuze.OVERSCHRIJVEN else it.standaard }
            assertEquals(setOf("1", "2"), File(a, "naar").listFiles()!!.map { it.readText() }.toSet())
            assertEquals(listOf("oud"), o.prullenbak.alles(o.opslagA).map { it.inhoud.readText() })
        }
    }

    @Test fun mapEnIetsDaaruitAllebeiGekozen() {
        f("van/m/x"); f("van/m/y")
        val v = o.doe(Soort.VERPLAATS, listOf(File(a, "van/m/x"), File(a, "van/m")), d("naar"))
        assertEquals(emptyList<Any>(), v.mislukt); assertEquals(setOf("m/x", "m/y"), File(a, "naar").foto().keys)
    }

    @Test fun kijkenMaaktGeenPrullenbak() {
        assertTrue(o.prullenbak.alles(o.opslagA).isEmpty()); assertEquals(0, a.list()!!.size)
    }

    @Test fun bestandTegenoverMap() {
        f("van/x", "bestand"); f("naar/x/y", "in map")
        o.doe(Soort.KOPIEER, listOf(File(a, "van/x")), File(a, "naar")) { assertFalse(it.magOverschrijven); Keuze.BEIDE }
        assertEquals("bestand", File(a, "naar/x (2)").readText()); assertEquals("in map", File(a, "naar/x/y").readText())
    }

    @Test fun nieuwBestandTijdensDeOpdracht() {
        val bron = f("van/x", "mijn")
        d("naar")
        val u = Uitvoerder(o.logboek, o.prullenbak, o.opslagen, opStap = { if (it == Stap.GECONTROLEERD) File(a, "naar/x").writeText("van een andere app") })
        val v = o.doe(Soort.KOPIEER, listOf(bron), File(a, "naar"), u)
        assertEquals(1, v.mislukt.size)
        assertEquals("van een andere app", File(a, "naar/x").readText()); assertEquals("mijn", bron.readText())
        geenRommel()
    }

    @Test fun oudBestandTerugAlsHernoemenMislukt() {
        val bron = f("van/x", "nieuw"); f("naar/x", "oud")
        // de kopie verdwijnt nadat het oude bestand al in de prullenbak zit
        val u = Uitvoerder(o.logboek, o.prullenbak, o.opslagen, opStap = {
            if (it == Stap.OUD_IN_PRULLENBAK) File(a, "naar").listFiles()!!.first { f -> f.name.startsWith(TIJDELIJK_BEGIN) }.delete()
        })
        val v = o.doe(Soort.KOPIEER, listOf(bron), File(a, "naar"), u) { Keuze.OVERSCHRIJVEN }
        assertEquals(1, v.mislukt.size)
        assertEquals("oud", File(a, "naar/x").readText()); assertEquals("nieuw", bron.readText())
        assertTrue(o.prullenbak.alles(o.opslagA).isEmpty())
    }

    @Test fun logboekNegeertHalveRegel() {
        val opdracht = Opdracht.nieuw(Soort.KOPIEER, listOf("/a"), "/b")
        o.logboek.begin(opdracht, listOf(File("/a") to File("/b/tmp")))
        FileOutputStream(File(o.logMap, "${opdracht.id}.opdracht"), true).use { it.write("""{"wat":"klaar","bron":"/a""".toByteArray()) }
        assertEquals(listOf(OpenOpdracht(opdracht, listOf(File("/a") to File("/b/tmp")), emptyList())), o.logboek.open())
        assertThrows(java.io.IOException::class.java) { o.logboek.begin(opdracht) }
    }

    @Test fun herstelBewaartEnigExemplaar() {
        val opdracht = Opdracht.nieuw(Soort.VERPLAATS, listOf(File(a, "weg").path), d("naar").path)
        val metBron = f("naar/$TIJDELIJK_BEGIN${opdracht.id}-1"); val zonderBron = f("naar/$TIJDELIJK_BEGIN${opdracht.id}-2")
        o.logboek.begin(opdracht, listOf(f("bron") to metBron, File(a, "weg.jpg") to zonderBron))
        val v = Herstel(o.logboek, o.prullenbak, o.opslagen).voerUit().single()
        assertFalse(metBron.exists()); assertFalse(zonderBron.exists())
        assertEquals(listOf(File(a, "naar/weg (gered).jpg")), v.gered); assertTrue(v.gered.single().exists())
        assertTrue(o.logboek.open().isEmpty())
    }

    private fun zip(naam: String, vararg regels: Pair<String, String>) = File(a, naam).also { doel ->
        ZipOutputStream(doel.outputStream()).use { z -> regels.forEach { (n, t) -> z.putNextEntry(ZipEntry(n)); z.write(t.toByteArray()); z.closeEntry() } }
    }

    @Test fun zipUitpakken() {
        val zip = Zip(o.logboek, o.opslagen)
        val doel = zip.pakUit(zip("reis.zip", "a.txt" to "1", "m/b.txt" to "2", "leeg/" to ""))
        assertEquals("reis", doel.name)
        assertEquals("1", File(doel, "a.txt").readText()); assertEquals("2", File(doel, "m/b.txt").readText()); assertTrue(File(doel, "leeg").isDirectory)
        assertEquals("reis (2)", zip.pakUit(File(a, "reis.zip")).name)
        geenRommel()
    }

    @Test fun zipDieNietMag() {
        val zip = Zip(o.logboek, o.opslagen)
        val slecht = listOf(
            zip("uit.zip", "goed" to "1", "../../buiten.txt" to "x"),
            zip("abs.zip", "/etc/x" to "x"),
            zip("dubbel.zip", "a" to "1", "a/b" to "2"),
            f("nep.zip", "geen zip"),
        )
        val beschadigd = zip("stuk.zip", "a.txt" to "hallo hallo hallo hallo").apply {
            // één teken in de ingepakte gegevens omzetten
            val b = readBytes(); val i = 30 + "a.txt".length + 2; b[i] = (b[i].toInt() xor 1).toByte(); writeBytes(b)
        }
        for (z in slecht + beschadigd) assertThrows(z.name, java.io.IOException::class.java) { zip.pakUit(z) }
        assertEquals(slecht.map { it.name }.toSet() + "stuk.zip", a.list()!!.toSet())
        geenRommel()
        assertFalse(File(a.parentFile, "buiten.txt").exists())
    }
}
