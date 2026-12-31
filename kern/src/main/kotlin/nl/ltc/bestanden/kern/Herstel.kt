package nl.ltc.bestanden.kern

import java.io.File
import java.io.IOException
import java.nio.file.Files
import java.nio.file.LinkOption.NOFOLLOW_LINKS

data class HerstelVerslag(
    val opdracht: Opdracht,
    /** Overschreven bestanden die weer op hun plek staan. */
    val teruggezet: List<File>,
    /** Bij verplaatsen: kopie klaar, maar het origineel staat er nog. */
    val dubbel: List<Pair<File, File>>,
    /** Tijdelijke bestanden waarvan het origineel weg is. Die blijven staan. */
    val enigExemplaar: List<File>,
    val wachtOpOpslag: Boolean,
)

enum class DubbelKeuze { BRON_NAAR_PRULLENBAK, BEIDE_HOUDEN }

/** Ruimt op na een opdracht die is afgebroken. Wist nooit iets van de gebruiker zelf. Nooit draaien terwijl er een opdracht loopt. */
class Herstel(private val logboek: Logboek, private val prullenbak: Prullenbak, private val opslagen: Opslagen) {

    fun voerUit(): List<HerstelVerslag> = logboek.open().map { open ->
        val opslag = opslagen.van(File(open.opdracht.doelMap))
        // een losgehaalde stick ziet eruit als een lege map: dan niets concluderen
        if (opslag == null || !opslag.wortel.isDirectory || open.opdracht.bronnen.any { opslagen.van(File(it)) == null }) {
            return@map HerstelVerslag(open.opdracht, emptyList(), emptyList(), emptyList(), wachtOpOpslag = true)
        }
        val enig = ArrayList<File>()
        for ((bron, tijdelijk) in open.tijdelijk) {
            if (!staatEr(tijdelijk)) continue
            if (tijdelijk.name.startsWith(TIJDELIJK_BEGIN + open.opdracht.id) && staatEr(bron)) wisBoom(tijdelijk) else enig += tijdelijk
        }
        val terug = prullenbak.alles(opslag).filter { it.meta?.opdrachtId == open.opdracht.id && it.meta.reden == Reden.OVERSCHREVEN }
            .mapNotNull { item ->
                val plek = item.oudePlek ?: return@mapNotNull null
                if (staatEr(plek)) return@mapNotNull null
                try {
                    prullenbak.zetTerug(item)
                } catch (_: IOException) {
                    null
                }
            }
        val dubbel = open.kopieKlaar.filter { (bron, doel) -> staatEr(bron) && staatEr(doel) }
        if (dubbel.isEmpty() && enig.isEmpty()) logboek.klaar(open.opdracht.id)
        HerstelVerslag(open.opdracht, terug, dubbel, enig, wachtOpOpslag = false)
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
