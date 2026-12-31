package nl.ltc.bestanden.kern

import java.io.File
import java.io.IOException
import java.util.concurrent.CancellationException

data class Verslag(
    val gelukt: Int,
    val overgeslagen: List<File>,
    val mislukt: List<Pair<File, String>>,
    /** Waarom de hele opdracht stopte, of null als hij is afgemaakt. */
    val gestopt: String?,
    /** Oude en nieuwe plekken, zodat andere apps bijgewerkt kunnen worden. */
    val geraakt: Set<File>,
)

/** Voert een [Plan] uit. Mislukt er één bestand, dan blijft de bron staan en gaat hij door met het volgende. */
class Uitvoerder(
    private val logboek: Logboek,
    private val prullenbak: Prullenbak,
    private val opslagen: Opslagen,
    private val syncMap: (File) -> Boolean = ::syncMapOpSchijf,
    private val opStap: (Stap) -> Unit = {},
) {
    private val kopieerder = Kopieerder(opStap)

    fun voerUit(plan: Plan, bytesKlaar: (Long) -> Unit = {}, bezigMet: (File) -> Unit = {}, gestopt: () -> Boolean = { false }): Verslag {
        val id = plan.opdracht.id
        val doelMap = File(plan.opdracht.doelMap)
        val verplaats = plan.opdracht.soort == Soort.VERPLAATS
        val mislukt = ArrayList<Pair<File, String>>()
        val geraakt = LinkedHashSet<File>()
        var gelukt = 0
        var einde: String? = null
        logboek.begin(plan.opdracht)
        for ((nummer, stap) in plan.handelingen.withIndex()) {
            if (gestopt()) {
                einde = GESTOPT
                break
            }
            try {
                when (stap) {
                    is Handeling.MaakMap -> {
                        if (!stap.doel.isDirectory && !stap.doel.mkdir()) throw IOException("De map kan niet gemaakt worden")
                        geraakt += stap.doel
                    }
                    is Handeling.HernoemGeheel -> {
                        bezigMet(stap.bron)
                        Hernoemer.hernoem(stap.bron, stap.doel)
                        geraakt += stap.bron
                        geraakt += stap.doel
                        gelukt++
                    }
                    is Handeling.Bestand -> {
                        bezigMet(stap.bron)
                        if (stap.hernoemen) {
                            zetNeer(stap.bron, stap, id)
                        } else {
                            kopieer(stap, nummer, plan, verplaats, bytesKlaar, gestopt)
                        }
                        if (verplaats) geraakt += stap.bron
                        geraakt += stap.doel
                        gelukt++
                    }
                    // delete doet niets als er nog iets in staat
                    is Handeling.RuimLegeMap -> if (stap.bron.delete()) geraakt += stap.bron
                }
            } catch (_: CancellationException) {
                einde = GESTOPT
                break
            } catch (fout: IOException) {
                val waarover = when (stap) {
                    is Handeling.MaakMap -> stap.doel
                    is Handeling.HernoemGeheel -> stap.bron
                    is Handeling.Bestand -> stap.bron
                    is Handeling.RuimLegeMap -> stap.bron
                }
                mislukt += waarover to uitleg(fout)
                einde = waaromStoppen(fout, doelMap)
                if (einde != null) break
            }
        }
        logboek.klaar(id)
        return Verslag(gelukt, plan.overgeslagen, mislukt, einde, geraakt)
    }

    private fun kopieer(stap: Handeling.Bestand, nummer: Int, plan: Plan, verplaats: Boolean, bytesKlaar: (Long) -> Unit, gestopt: () -> Boolean) {
        val id = plan.opdracht.id
        val map = stap.doel.absoluteFile.parentFile
        val tijdelijk = kopieerder.tijdelijkPad(map, id, nummer)
        logboek.tijdelijk(id, stap.bron, tijdelijk)
        val stand = kopieerder.schrijf(stap.bron, tijdelijk, plan.andereOpslag, bytesKlaar, gestopt)
        try {
            zetNeer(tijdelijk, stap, id)
        } catch (fout: IOException) {
            tijdelijk.delete()
            throw fout
        }
        if (!verplaats) return
        // pas als de kopie zeker staat, mag de bron weg
        if (!syncMap(map)) throw IOException("Gekopieerd, maar het origineel blijft staan: deze opslag kan niet bevestigen dat de kopie bewaard is")
        logboek.kopieKlaar(id, stap.bron, stap.doel)
        opStap(Stap.GEMELD)
        if (stand(stap.bron) != stand) throw BronVeranderdFout(stap.bron)
        if (!stap.bron.delete()) throw IOException("Gekopieerd, maar het origineel kon niet weg")
        opStap(Stap.BRON_WEG)
    }

    /** Geeft [klaar] zijn echte naam. Bij overschrijven gaat het oude bestand eerst naar de prullenbak, en terug als het misgaat. */
    private fun zetNeer(klaar: File, stap: Handeling.Bestand, id: String) {
        val oud = if (stap.vervangt) prullenbak.weg(stap.doel, Reden.OVERSCHREVEN, id) else null
        if (oud != null) opStap(Stap.OUD_IN_PRULLENBAK)
        try {
            Hernoemer.hernoem(klaar, stap.doel)
        } catch (fout: IOException) {
            if (oud != null) runCatching { prullenbak.zetTerug(oud, stap.doel) }
            throw fout
        }
        opStap(Stap.HERNOEMD)
    }

    private fun waaromStoppen(fout: IOException, doelMap: File): String? = when {
        fout.isVol() -> "De opslag is vol."
        opslagen.van(doelMap)?.wortel?.isDirectory != true || !doelMap.isDirectory -> "De opslag is er niet meer."
        else -> null
    }

    private fun uitleg(fout: IOException): String = when {
        fout.isVol() -> "De opslag is vol"
        "EFBIG" in fout.message.orEmpty() || "File too large" in fout.message.orEmpty() -> "Te groot voor deze USB-stick (hooguit 4 GB per bestand)"
        fout is java.nio.file.NoSuchFileException || fout is java.io.FileNotFoundException -> "Niet gevonden of geen toegang"
        fout is java.nio.file.AccessDeniedException -> "Geen toegang"
        else -> fout.message ?: "Onbekende fout"
    }

    private companion object {
        const val GESTOPT = "Gestopt."
    }
}

internal fun IOException.isVol() = generateSequence<Throwable>(this) { it.cause }.any { oorzaak ->
    oorzaak.message.orEmpty().let { "ENOSPC" in it || "No space left" in it }
}
