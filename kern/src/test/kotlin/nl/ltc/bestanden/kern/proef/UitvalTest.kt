package nl.ltc.bestanden.kern.proef

import java.io.File
import java.util.concurrent.TimeUnit
import kotlin.random.Random
import nl.ltc.bestanden.kern.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

/** Een apart proces dat een echte opdracht uitvoert, zodat de test het hard kan afschieten. */
object KindProces {
    @JvmStatic
    fun main(args: Array<String>) {
        val (a, b, log, soort, stop) = args
        val opslagen = ProefOpslagen(opslag(File(a)), opslag(File(b), fat = true))
        val stopBij = Stap.entries.firstOrNull { it.name == stop }
        val uitvoerder = Uitvoerder(Logboek(File(log)), Prullenbak(opslagen), opslagen, opStap = { stap ->
            if (stap == stopBij) {
                println("STAP $stap")
                Thread.sleep(60_000)
            }
        })
        val doel = args[5]
        val opdracht = Opdracht.nieuw(Soort.valueOf(soort), listOf(File(a, "bron").path), doel)
        val maker = PlanMaker(opslagen) { Long.MAX_VALUE }
        val vragen = (maker.verken(opdracht) as Verkenning.Goed).conflicten
        val plan = (maker.maak(opdracht, vragen.associateWith { Keuze.OVERSCHRIJVEN }) as PlanUitkomst.Goed).plan
        println("BEGIN")
        val verslag = uitvoerder.voerUit(plan)
        println("KLAAR ${verslag.gelukt} ${verslag.mislukt} ${verslag.gestopt}")
    }
}

/** Draait met een echte tweede opslag (LTC_PROEFOPSLAG, een kleine FAT-schijf). */
class UitvalTest {
    private val stick: File = File(
        System.getenv("LTC_PROEFOPSLAG") ?: throw AssertionError("LTC_PROEFOPSLAG ontbreekt: deze test heeft een tweede opslag nodig"),
    )

    private fun leegStick() {
        stick.listFiles().orEmpty().forEach { it.deleteRecursively() }
        assertNotEquals("de proefopslag is geen aparte opslag", java.nio.file.Files.getFileStore(stick.toPath()), java.nio.file.Files.getFileStore(proefMap().toPath()))
    }

    private fun start(o: Omgeving, soort: Soort, doel: File, stop: String): Process {
        val java = File(System.getProperty("java.home"), "bin/java").path
        return ProcessBuilder(
            java, "-cp", System.getProperty("java.class.path"), KindProces::class.java.name,
            o.a.path, o.b!!.path, o.logMap.path, soort.name, stop, doel.path,
        ).redirectError(ProcessBuilder.Redirect.DISCARD).start()
    }

    private val basis = listOf(Stap.TMP_GEMAAKT, Stap.TMP_HALF, Stap.TMP_KLAAR, Stap.GECONTROLEERD, Stap.HERNOEMD)

    /** Alle inhoud die nog ergens gewoon te vinden is, dus niet in tijdelijke bestanden. */
    private fun zichtbaar(o: Omgeving): Set<String> = (o.a.foto() + o.b!!.foto().mapKeys { "b/" + it.key })
        .filterKeys { pad -> pad.split('/').none { it.startsWith(TIJDELIJK_BEGIN) } && !pad.endsWith("meta.json") && !pad.endsWith(".nomedia") }.values.toSet()

    private fun controleer(o: Omgeving, vooraf: Set<String>, wat: String) {
        fun toets(wanneer: String) = zichtbaar(o).let { nu ->
            assertEquals("$wat, $wanneer: kwijt", emptySet<String>(), vooraf - nu)
            assertEquals("$wat, $wanneer: half bestand onder een echte naam", emptySet<String>(), nu - vooraf)
        }
        toets("vlak na de uitval")
        val herstel = Herstel(o.logboek, o.prullenbak, o.opslagen)
        herstel.voerUit()
        toets("na herstel")
        val rommel = (o.a.walkTopDown() + o.b!!.walkTopDown()).filter { it.name.startsWith(TIJDELIJK_BEGIN) }.toList()
        assertEquals("$wat: rommel", emptyList<File>(), rommel)
        val stand = o.a.foto() to o.b.foto()
        herstel.voerUit()
        assertEquals("$wat: twee keer herstellen verandert iets", stand, o.a.foto() to o.b.foto())
    }

    @Test fun afgebrokenBijElkeStap() {
        val gevallen = listOf(
            Triple(Soort.KOPIEER, false, basis),
            Triple(Soort.KOPIEER, true, basis + Stap.OUD_IN_PRULLENBAK),
            Triple(Soort.VERPLAATS, false, basis + Stap.GEMELD + Stap.BRON_WEG),
            Triple(Soort.VERPLAATS, true, basis + Stap.OUD_IN_PRULLENBAK + Stap.GEMELD + Stap.BRON_WEG),
        )
        var aantal = 0
        for ((soort, overschrijf, stappen) in gevallen) for (stap in stappen) {
            leegStick()
            val o = Omgeving(proefMap(), stick, bFat = true)
            File(o.a, "bron/een.bin").maak("").writeBytes(Random(1).nextBytes(2_500_000))
            File(o.a, "bron/m/twee.txt").maak("twee")
            if (overschrijf) File(stick, "bron/een.bin").maak("oude inhoud")
            val vooraf = zichtbaar(o)
            val kind = start(o, soort, stick, stap.name)
            val gezien = kind.inputStream.bufferedReader().lineSequence().firstOrNull { it.startsWith("STAP") || it.startsWith("KLAAR") }
            assertEquals("stap niet bereikt", "STAP $stap", gezien)
            kind.destroyForcibly().waitFor()
            controleer(o, vooraf, "$soort overschrijf=$overschrijf bij $stap")
            aantal++
        }
        println("Bij elke stap afgebroken: $aantal keer, 0 bestanden kwijt")
    }

    @Test fun afgebrokenOpWillekeurigMoment() {
        val zaad = System.getenv("LTC_ZAAD")?.toLong() ?: System.nanoTime()
        println("Willekeur met LTC_ZAAD=$zaad")
        val r = Random(zaad)
        var halverwege = 0
        repeat(KEREN) { keer ->
            leegStick()
            val o = Omgeving(proefMap(), stick, bFat = true)
            repeat(60) { File(o.a, "bron/m${it % 5}/b$it").maak("").writeBytes(r.nextBytes(if (it % 10 == 0) 1_500_000 else r.nextInt(1, 40_000))) }
            repeat(15) { File(stick, "bron/m${it % 5}/b$it").maak("").writeBytes(r.nextBytes(500)) }
            val vooraf = zichtbaar(o)
            val kind = start(o, if (keer % 3 == 0) Soort.KOPIEER else Soort.VERPLAATS, stick, "-")
            val uit = kind.inputStream.bufferedReader()
            assertEquals("BEGIN", uit.readLine())
            Thread.sleep(r.nextLong(0, 250))
            if (kind.isAlive) halverwege++
            kind.destroyForcibly().waitFor(10, TimeUnit.SECONDS)
            controleer(o, vooraf, "keer $keer (zaad $zaad)")
        }
        println("Op een willekeurig moment afgebroken: $halverwege van $KEREN keer halverwege, 0 bestanden kwijt")
        assertTrue("te weinig keer halverwege afgebroken om iets te bewijzen", halverwege >= KEREN / 3)
    }

    @Test fun volleOpslag() {
        leegStick()
        val o = Omgeving(proefMap(), stick, bFat = true)
        val groot = File(o.a, "groot").maak("").apply { writeBytes(ByteArray((stick.usableSpace + 5_000_000).toInt())) }
        val daarna = File(o.a, "klein").maak("klein")
        assertTrue("vooraf al geweigerd", o.weigering(Soort.VERPLAATS, listOf(groot), stick)!!.contains("ruimte"))
        // de controle vooraf omzeilen: de opslag loopt pas vol tijdens het schrijven
        val opdracht = Opdracht.nieuw(Soort.VERPLAATS, listOf(groot.path, daarna.path), stick.path)
        val plan = (PlanMaker(o.opslagen) { Long.MAX_VALUE }.maak(opdracht) as PlanUitkomst.Goed).plan
        val v = Uitvoerder(o.logboek, o.prullenbak, o.opslagen).voerUit(plan)
        assertEquals("De opslag is vol.", v.gestopt)
        assertTrue(groot.exists() && daarna.exists())
        assertEquals(emptyList<String>(), stick.list()!!.filter { it != PRULLENBAK_MAP })
    }

    @Test fun andereOpslagEnGeenBevestiging() {
        leegStick()
        val o = Omgeving(proefMap(), stick, bFat = true)
        val x = File(o.a, "x").maak("x")
        assertThrows(AndereOpslagFout::class.java) { Hernoemer.hernoem(x, File(stick, "x")) }
        assertTrue(x.exists()); assertFalse(File(stick, "x").exists())
        // kan de opslag niet bevestigen dat de kopie bewaard is, dan blijft het origineel staan
        val v = o.doe(Soort.VERPLAATS, listOf(x), stick, Uitvoerder(o.logboek, o.prullenbak, o.opslagen, syncMap = { false }))
        assertEquals(1, v.mislukt.size)
        assertTrue(x.exists()); assertEquals("x", File(stick, "x").readText())
        // andere apps moeten de kopie wel te zien krijgen
        assertTrue(File(stick, "x") in v.geraakt)
    }

    /** De stick eruit midden in een opdracht en later weer erin. */
    @Test fun stickEruitEnWeerErin() {
        for (stap in listOf(Stap.TMP_HALF, Stap.OUD_IN_PRULLENBAK)) {
            leegStick()
            val s = File(stick, "stick").apply { mkdir() }
            val weg = File(stick, "weg")
            val o = Omgeving(proefMap(), s, bFat = true)
            val bron = File(o.a, "x").maak("").apply { writeBytes(ByteArray(3_000_000) { 1 }) }
            File(s, "x").maak("oud")
            val u = Uitvoerder(o.logboek, o.prullenbak, o.opslagen, opStap = { if (it == stap) check(s.renameTo(weg)) })
            val v = o.doe(Soort.VERPLAATS, listOf(bron), s, u) { Keuze.OVERSCHRIJVEN }
            assertEquals("De opslag is er niet meer.", v.gestopt)
            assertTrue(Herstel(o.logboek, o.prullenbak, o.opslagen).voerUit().single().wacht)
            check(weg.renameTo(s))
            Herstel(o.logboek, o.prullenbak, o.opslagen).voerUit()
            assertTrue(bron.exists()); assertEquals("oud", File(s, "x").readText())
            assertTrue(s.list()!!.none { it.startsWith(TIJDELIJK_BEGIN) }); assertTrue(o.logboek.open().isEmpty())
        }
    }

    @Test fun bronStickEruit() {
        leegStick()
        val s = File(stick, "stick").apply { mkdir() }
        val o = Omgeving(s, proefMap())
        repeat(50) { File(s, "m/f$it").maak("x") }
        var n = 0
        val u = Uitvoerder(o.logboek, o.prullenbak, o.opslagen, opStap = { if (it == Stap.HERNOEMD && ++n == 3) s.renameTo(File(stick, "weg")) })
        val v = o.doe(Soort.KOPIEER, listOf(File(s, "m")), o.b!!, u)
        assertEquals("De opslag is er niet meer.", v.gestopt); assertEquals(1, v.mislukt.size)
    }

    @Test fun bronVerandertVlakVoorHetWissen() {
        leegStick()
        val o = Omgeving(proefMap(), stick, bFat = true)
        val x = File(o.a, "x").maak("x")
        val u = Uitvoerder(o.logboek, o.prullenbak, o.opslagen, opStap = { if (it == Stap.GEMELD) x.appendText("meer") })
        val v = o.doe(Soort.VERPLAATS, listOf(x), stick, u)
        assertEquals(1, v.mislukt.size); assertEquals("xmeer", x.readText())
    }

    @Test fun andereHoofdletters() {
        leegStick()
        val o = Omgeving(proefMap(), stick, bFat = true)
        File(stick, "foto.jpg").maak("oud")
        o.doe(Soort.KOPIEER, listOf(File(o.a, "FOTO.jpg").maak("nieuw")), stick) { Keuze.BEIDE }
        assertEquals(setOf("oud", "nieuw"), stick.listFiles()!!.filter { it.isFile }.map { it.readText() }.toSet())
        Hernoemer.hernoem(File(stick, "foto.jpg"), File(stick, "Foto.jpg"))
        assertTrue("Foto.jpg" in stick.list()!!)
    }

    @Test fun herstelWachtOpDeStick() {
        leegStick()
        val o = Omgeving(proefMap(), stick, bFat = true)
        val opdracht = Opdracht.nieuw(Soort.VERPLAATS, listOf(File(o.a, "x").maak("x").path), stick.path)
        val tmp = File(stick, "$TIJDELIJK_BEGIN${opdracht.id}-0").maak("half")
        o.logboek.begin(opdracht, listOf(File(o.a, "x") to tmp))
        val herstel = Herstel(o.logboek, o.prullenbak, o.opslagen)
        o.opslagen.haalWeg(o.opslagB!!)
        assertTrue(herstel.voerUit().single().wacht)
        assertTrue(tmp.exists()); assertEquals(1, o.logboek.open().size)
    }

    private companion object {
        val KEREN = System.getenv("LTC_KEREN")?.toInt() ?: 50
    }
}
