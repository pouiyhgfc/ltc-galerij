package nl.ltc.bestanden.kern

import java.io.File
import java.io.IOException
import java.nio.file.Files
import java.nio.file.LinkOption.NOFOLLOW_LINKS

data class HerstelVerslag(
    val opdracht: Opdracht,
    /** Overschreven bestanden die weer op hun plek staan. */
    val teruggezet: List<File> = emptyList(),
    /** Bij verplaatsen: kopie klaar, maar het origineel staat er nog. */
    val dubbel: List<Pair<File, File>> = emptyList(),
    /** Het origineel was weg, dus het tijdelijke bestand kreeg een gewone naam. Het kan onvolledig zijn. */
    val gered: List<File> = emptyList(),
    /** De opslag is er niet, of opruimen lukte niet. Volgende keer weer. */
    val wacht: Boolean = false,
) {
    /** Alles waar andere apps misschien nog niets van weten. */
    val geraakt: List<File> get() = teruggezet + gered + opdracht.bronnen.map(::File) + opdracht.bronnen.map { File(opdracht.doelMap, File(it).name) }
}

enum class DubbelKeuze { BRON_NAAR_PRULLENBAK, BEIDE_HOUDEN }

/** Ruimt op na een opdracht die is afgebroken. Wist nooit iets van de gebruiker zelf. Nooit draaien terwijl er een opdracht loopt. */
class Herstel(private val logboek: Logboek, private val prullenbak: Prullenbak, private val opslagen: Opslagen) {

    fun voerUit(): List<HerstelVerslag> = logboek.open().map { open ->
        try {
            herstel(open)
        } catch (_: IOException) {
            HerstelVerslag(open.opdracht, wacht = true)
        }
    }

    private fun herstel(open: OpenOpdracht): HerstelVerslag {
        val opdracht = open.opdracht
        val opslag = opslagen.van(File(opdracht.doelMap))
        // een losgehaalde stick ziet eruit als een lege map: dan niets concluderen
        if (opslag == null || !opslag.wortel.isDirectory || opdracht.bronnen.any { opslagen.van(File(it))?.wortel?.isDirectory != true }) {
            return HerstelVerslag(opdracht, wacht = true)
        }
        val gered = ArrayList<File>()
        for ((bron, tijdelijk) in open.tijdelijk) {
            if (!staatEr(tijdelijk) || !tijdelijk.name.startsWith(TIJDELIJK_BEGIN + opdracht.id)) continue
            if (staatEr(bron)) wisBoom(tijdelijk) else gered += red(tijdelijk, bron)
        }
        val terug = prullenbak.alles(opslag).filter { it.meta?.opdrachtId == opdracht.id && it.meta.reden == Reden.OVERSCHREVEN }
            .filter { item -> item.oudePlek?.let { !staatEr(it) } == true }
            .map { prullenbak.zetTerug(it) }
        val dubbel = open.kopieKlaar.filter { (bron, doel) -> staatEr(bron) && staatEr(doel) }
        if (dubbel.isEmpty()) logboek.klaar(opdracht.id)
        return HerstelVerslag(opdracht, terug, dubbel, gered)
    }

    /** Onder zijn verborgen naam zou niemand het ooit terugvinden. */
    private fun red(tijdelijk: File, bron: File): File {
        val bezet = tijdelijk.parentFile.list().orEmpty().mapTo(HashSet()) { NaamRegels.sleutel(it) }
        val punt = bron.name.lastIndexOf('.').takeIf { it > 0 } ?: bron.name.length
        val naam = bron.name.substring(0, punt) + " (gered)" + bron.name.substring(punt)
        val doel = File(tijdelijk.parentFile, if (NaamRegels.sleutel(naam) in bezet) NaamRegels.genummerd(naam, false) { it in bezet } else naam)
        Hernoemer.hernoem(tijdelijk, doel)
        return doel
    }

    /** Het antwoord op [HerstelVerslag.dubbel]. Geeft terug welke originelen zijn blijven staan omdat ze niet meer gelijk zijn. */
    fun rondAf(opdrachtId: String, keuze: DubbelKeuze): List<File> {
        val open = logboek.open().firstOrNull { it.opdracht.id == opdrachtId } ?: return emptyList()
        val gebleven = ArrayList<File>()
        if (keuze == DubbelKeuze.BRON_NAAR_PRULLENBAK) {
            for ((bron, doel) in open.kopieKlaar) {
                if (!staatEr(bron)) continue
                if (gelijk(bron, doel)) prullenbak.weg(bron, Reden.VERWIJDERD) else gebleven += bron
            }
        }
        logboek.klaar(opdrachtId)
        return gebleven
    }

    private fun gelijk(a: File, b: File) = try {
        a.length() == b.length() && Kopieerder.somVan(a).contentEquals(Kopieerder.somVan(b))
    } catch (_: IOException) {
        false
    }

    private fun staatEr(bestand: File) = Files.exists(bestand.toPath(), NOFOLLOW_LINKS)
}
