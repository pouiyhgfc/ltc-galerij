package nl.ltc.bestanden.kern

import java.io.File
import java.nio.file.Files

internal fun proefMap(waar: File? = null): File =
    (if (waar == null) Files.createTempDirectory("ltc") else Files.createTempDirectory(waar.toPath(), "ltc")).toFile()

internal fun File.maak(tekst: String): File = apply { parentFile.mkdirs(); writeText(tekst) }

internal class ProefOpslagen(vararg opslagen: Opslag) : Opslagen {
    private val lijst = opslagen.toMutableList()
    override fun alle(): List<Opslag> = lijst
    fun haalWeg(opslag: Opslag) { lijst.remove(opslag) }
}

internal fun opslag(wortel: File, fat: Boolean = false) = Opslag(wortel.name, wortel.name, wortel, isFat = fat, verwijderbaar = fat)

/** Alle bestanden onder een map met hun inhoud, met pad ten opzichte van de map. */
internal fun File.foto(): Map<String, String> =
    walkTopDown().filter { it.isFile }.associate { it.relativeTo(this).path to Kopieerder.somVan(it).joinToString("") { b -> "%02x".format(b) } }

internal class Omgeving(val a: File = proefMap(), val b: File? = null, bFat: Boolean = false) {
    val opslagA = opslag(a)
    val opslagB = b?.let { opslag(it, bFat) }
    val opslagen = ProefOpslagen(*listOfNotNull(opslagA, opslagB).toTypedArray())
    val logMap = proefMap()
    val logboek = Logboek(logMap)
    val prullenbak = Prullenbak(opslagen)
    // de proefschijf is kleiner dan de marge die de app vrij wil houden
    val planMaker = if (b == null) PlanMaker(opslagen) else PlanMaker(opslagen) { it.usableSpace + (64L shl 20) }

    fun doe(
        soort: Soort,
        bronnen: List<File>,
        doel: File,
        uitvoerder: Uitvoerder = Uitvoerder(logboek, prullenbak, opslagen),
        keuze: (Conflict) -> Keuze = { it.standaard },
    ): Verslag {
        val opdracht = Opdracht.nieuw(soort, bronnen.map { it.path }, doel.path)
        val vragen = (planMaker.verken(opdracht) as Verkenning.Goed).conflicten
        val plan = (planMaker.maak(opdracht, vragen.associateWith(keuze)) as PlanUitkomst.Goed).plan
        return uitvoerder.voerUit(plan)
    }

    fun weigering(soort: Soort, bronnen: List<File>, doel: File): String? {
        val opdracht = Opdracht.nieuw(soort, bronnen.map { it.path }, doel.path)
        (planMaker.verken(opdracht) as? Verkenning.Geweigerd)?.let { return it.uitleg }
        return (planMaker.maak(opdracht) as? PlanUitkomst.Geweigerd)?.uitleg
    }
}
