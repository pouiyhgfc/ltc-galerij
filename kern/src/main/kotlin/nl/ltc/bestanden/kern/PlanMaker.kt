package nl.ltc.bestanden.kern

import java.io.File
import java.io.IOException
import java.nio.file.Files
import java.nio.file.LinkOption.NOFOLLOW_LINKS
import java.nio.file.attribute.BasicFileAttributes
import java.util.UUID
import kotlinx.serialization.Serializable

enum class Soort { KOPIEER, VERPLAATS }

@Serializable
data class Opdracht(val id: String, val soort: Soort, val bronnen: List<String>, val doelMap: String) {
    companion object {
        fun nieuw(soort: Soort, bronnen: List<String>, doelMap: String) =
            Opdracht(UUID.randomUUID().toString().take(8), soort, bronnen, doelMap)
    }
}

enum class Keuze { OVERSLAAN, BEIDE, OVERSCHRIJVEN }

data class Conflict(val bron: File, val doel: File, val magOverschrijven: Boolean, val standaard: Keuze)

sealed interface Verkenning {
    /** [plan] is er meteen als er niets te vragen valt. */
    data class Goed(val conflicten: List<Conflict>, val plan: Plan?) : Verkenning
    data class Geweigerd(val uitleg: String) : Verkenning
}

sealed interface Handeling {
    data class MaakMap(val doel: File) : Handeling
    data class HernoemGeheel(val bron: File, val doel: File) : Handeling

    /** [hernoemen]: verplaatsen op dezelfde opslag. [vervangt]: het bestaande doel gaat eerst naar de prullenbak. */
    data class Bestand(val bron: File, val doel: File, val hernoemen: Boolean, val vervangt: Boolean) : Handeling
    data class RuimLegeMap(val bron: File) : Handeling
}

data class Plan(
    val opdracht: Opdracht,
    val handelingen: List<Handeling>,
    val overgeslagen: List<File>,
    val bytesNodig: Long,
    val andereOpslag: Boolean,
)

sealed interface PlanUitkomst {
    data class Goed(val plan: Plan) : PlanUitkomst
    data class Geweigerd(val uitleg: String) : PlanUitkomst
}

/** Bedenkt alle stappen en vragen vóórdat er iets op de opslag verandert. */
class PlanMaker(private val opslagen: Opslagen, private val vrij: (File) -> Long = File::getUsableSpace) {

    /** Welke vragen moet de gebruiker eerst beantwoorden? */
    fun verken(opdracht: Opdracht, gestopt: () -> Boolean = { false }): Verkenning = try {
        val werk = Werk(opdracht, null, gestopt).apply { loop() }
        Verkenning.Goed(werk.conflicten, if (werk.conflicten.isEmpty()) werk.plan() else null)
    } catch (fout: Weigering) {
        Verkenning.Geweigerd(fout.uitleg)
    }

    /** Met de antwoorden: alle stappen, met definitieve doelpaden. */
    fun maak(opdracht: Opdracht, keuzes: Map<Conflict, Keuze> = emptyMap()): PlanUitkomst = try {
        PlanUitkomst.Goed(Werk(opdracht, keuzes) { false }.apply { loop() }.plan())
    } catch (fout: Weigering) {
        PlanUitkomst.Geweigerd(fout.uitleg)
    }

    private class Weigering(val uitleg: String) : Exception(uitleg)

    /** Wat er al staat onder een naam. [bestand] is null als deze opdracht de naam net zelf heeft vergeven. */
    private class Bezet(val bestand: File?)

    private inner class Werk(val opdracht: Opdracht, val keuzes: Map<Conflict, Keuze>?, val gestopt: () -> Boolean) {
        val doelMap = File(opdracht.doelMap)
        val doelOpslag = opslagen.van(doelMap) ?: throw Weigering("De doelmap is er niet meer.")
        val handelingen = ArrayList<Handeling>()
        val conflicten = ArrayList<Conflict>()
        val overgeslagen = ArrayList<File>()
        var bytes = 0L
        var andereOpslag = false
        private val namen = HashMap<String, HashMap<String, Bezet>>()

        fun plan(): Plan {
            if (bytes > 0 && vrij(doelMap) < bytes + MARGE) throw Weigering("Er is te weinig ruimte op ${doelOpslag.naam}.")
            return Plan(opdracht, handelingen, overgeslagen, bytes, andereOpslag)
        }

        fun loop() {
            if (!doelMap.isDirectory) throw Weigering("De doelmap is er niet meer.")
            if (!doelMap.canWrite()) throw Weigering("In ${doelMap.name} mag niets bewaard worden.")
            // een map en iets daaruit allebei gekozen: de map neemt het al mee
            val bronnen = opdracht.bronnen.filter { pad -> opdracht.bronnen.none { it != pad && pad.ligtIn(it) } }.map(::File)
            for (bron in bronnen) if (isZelfdeOfEronder(doelMap, bron)) throw Weigering("${bron.name} kan niet in zichzelf.")
            val teDoen = if (opdracht.soort == Soort.VERPLAATS) bronnen.filterNot { zelfde(it.absoluteFile.parentFile, doelMap) } else bronnen
            if (teDoen.isEmpty()) throw Weigering("Dit staat al in ${doelMap.name}.")
            andereOpslag = teDoen.any { opslagen.van(it) != doelOpslag }
            for (bron in teDoen) verwerk(bron, doelMap, opslagen.van(bron) == doelOpslag)
        }

        private fun verwerk(bron: File, naar: File, zelfdeOpslag: Boolean) {
            if (gestopt()) throw java.util.concurrent.CancellationException("gestopt")
            val a = attributen(bron) ?: return
            val bezet = namenIn(naar)[NaamRegels.sleutel(bron.name)]
            if (bezet == null) return nieuw(bron, a, File(naar, bron.name), zelfdeOpslag)
            val daar = bezet.bestand
            if (daar == null || zelfde(bron, daar)) {
                return vraag(bron, a, daar ?: File(naar, bron.name), false, Keuze.BEIDE, naar, zelfdeOpslag)
            }
            val daarMap = daar.isDirectory
            when {
                a.isDirectory && daarMap -> {
                    for (kind in kinderen(bron)) verwerk(kind, daar, zelfdeOpslag)
                    if (opdracht.soort == Soort.VERPLAATS) handelingen += Handeling.RuimLegeMap(bron)
                }
                a.isDirectory != daarMap -> vraag(bron, a, daar, false, Keuze.OVERSLAAN, naar, zelfdeOpslag)
                else -> vraag(bron, a, daar, true, Keuze.OVERSLAAN, naar, zelfdeOpslag)
            }
        }

        private fun vraag(bron: File, a: BasicFileAttributes, daar: File, mag: Boolean, standaard: Keuze, naar: File, zelfdeOpslag: Boolean) {
            val conflict = Conflict(bron, daar, mag, standaard)
            conflicten += conflict
            if (keuzes == null) return // eerst alleen verkennen
            when ((keuzes[conflict] ?: standaard).let { if (it == Keuze.OVERSCHRIJVEN && !mag) Keuze.BEIDE else it }) {
                Keuze.OVERSLAAN -> overgeslagen += bron
                Keuze.BEIDE -> {
                    val naam = NaamRegels.genummerd(bron.name, a.isDirectory) { it in namenIn(naar) }
                    nieuw(bron, a, File(naar, naam), zelfdeOpslag)
                }
                Keuze.OVERSCHRIJVEN -> {
                    bestand(bron, a, daar, zelfdeOpslag, vervangt = true)
                    // een tweede bron met deze naam mag de eerste niet ook overschrijven
                    namenIn(naar)[NaamRegels.sleutel(daar.name)] = Bezet(null)
                }
            }
        }

        /** Het doel bestaat nog niet. */
        private fun nieuw(bron: File, a: BasicFileAttributes, doel: File, zelfdeOpslag: Boolean) {
            controleerNaam(doel)
            namenIn(doel.parentFile)[NaamRegels.sleutel(doel.name)] = Bezet(null)
            when {
                opdracht.soort == Soort.VERPLAATS && zelfdeOpslag -> handelingen += Handeling.HernoemGeheel(bron, doel)
                a.isDirectory -> {
                    handelingen += Handeling.MaakMap(doel)
                    namen[doel.path] = HashMap()
                    for (kind in kinderen(bron)) verwerk(kind, doel, zelfdeOpslag)
                    if (opdracht.soort == Soort.VERPLAATS) handelingen += Handeling.RuimLegeMap(bron)
                }
                else -> bestand(bron, a, doel, zelfdeOpslag, vervangt = false)
            }
        }

        private fun bestand(bron: File, a: BasicFileAttributes, doel: File, zelfdeOpslag: Boolean, vervangt: Boolean) {
            val hernoemen = opdracht.soort == Soort.VERPLAATS && zelfdeOpslag
            if (!hernoemen) {
                if (a.size() > doelOpslag.maxBestand) throw Weigering("${bron.name} is te groot voor deze USB-stick (hooguit 4 GB per bestand).")
                bytes += a.size()
            }
            handelingen += Handeling.Bestand(bron, doel, hernoemen, vervangt)
        }

        private fun controleerNaam(doel: File) {
            NaamRegels.fout(doel.name, doelOpslag.isFat)?.let { throw Weigering("${doel.name}: $it") }
        }

        private fun attributen(bestand: File): BasicFileAttributes? {
            val a = try {
                Files.readAttributes(bestand.toPath(), BasicFileAttributes::class.java, NOFOLLOW_LINKS)
            } catch (_: IOException) {
                null
            }
            if (a != null && (a.isDirectory || a.isRegularFile)) return a
            overgeslagen += bestand
            return null
        }

        private fun kinderen(map: File): List<File> {
            val lijst = map.listFiles() ?: throw Weigering("Geen toegang tot ${map.name}.")
            return lijst.filterNot { isEigenBestand(it.name) }.sortedWith { a, b -> NaamRegels.volgorde.compare(a.name, b.name) }
        }

        private fun namenIn(map: File) = namen.getOrPut(map.path) {
            map.listFiles().orEmpty().associateTo(HashMap()) { NaamRegels.sleutel(it.name) to Bezet(it) }
        }
    }

    private fun zelfde(a: File?, b: File) = a != null && try {
        Files.isSameFile(a.toPath(), b.toPath())
    } catch (_: IOException) {
        false
    }

    private fun isZelfdeOfEronder(map: File, boven: File): Boolean =
        boven.isDirectory && generateSequence(map.absoluteFile) { it.parentFile }.any { zelfde(it, boven) }

    private companion object {
        const val MARGE = 64L shl 20
    }
}
