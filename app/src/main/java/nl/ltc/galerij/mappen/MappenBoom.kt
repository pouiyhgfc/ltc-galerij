package nl.ltc.galerij.mappen

import nl.ltc.galerij.index.MapInfo
import nl.ltc.galerij.miniatuur.Miniatuur
import nl.ltc.galerij.miniatuur.omslag
import nl.ltc.galerij.regels.Verbergregel

/** Een map in de boom, met tellingen inclusief alle submappen. */
data class Knoop(
    val pad: String,
    val naam: String,
    /** items in deze map plus alle submappen */
    val totaal: Int,
    val nieuwsteUtc: Long,
    /** nieuwste item in deze map of eronder; `AsyncImage(model = knoop.omslag)` */
    val omslag: Miniatuur,
)

/**
 * Mappenstructuur opgebouwd uit de platte [MapInfo]-lijst van de index.
 * Paden worden exact vergeleken: `Japan` en `japan` zijn twee mappen.
 */
class MappenBoom(mappen: List<MapInfo>) {
    private class Telling(var totaal: Int, var nieuwsteUtc: Long, var omslag: Miniatuur)

    private val tellingen = HashMap<String, Telling>()
    private val kinderenVan = HashMap<String, MutableSet<String>>()

    init {
        for (info in mappen) {
            var pad = info.pad
            while (true) {
                val t = tellingen.getOrPut(pad) { Telling(0, Long.MIN_VALUE, Miniatuur(-1, false, 0)) }
                t.totaal += info.aantal
                if (info.nieuwsteUtc > t.nieuwsteUtc || (info.nieuwsteUtc == t.nieuwsteUtc && info.omslagId > t.omslag.id)) {
                    t.nieuwsteUtc = info.nieuwsteUtc
                    t.omslag = info.omslag
                }
                val ouder = ouder(pad) ?: break
                kinderenVan.getOrPut(ouder) { HashSet() } += pad
                pad = ouder
            }
        }
    }

    /** Directe submappen; jaartallen (4 cijfers) eerst aflopend, daarna nieuwste eerst, dan op naam. */
    fun kinderen(pad: String): List<Knoop> =
        kinderenVan[pad].orEmpty().map { knoop(it) }.sortedWith(VOLGORDE)

    /** Waar als deze map, of een map eronder, foto's bevat. */
    fun bestaat(pad: String): Boolean = pad in tellingen

    /** De map waar Structuur begint: de Fotobibliotheek, en zonder bibliotheek de hele telefoon. */
    fun wortel(): String = if (bestaat(Verbergregel.BIBLIOTHEEK)) Verbergregel.BIBLIOTHEEK else TELEFOON

    fun knoopVan(pad: String): Knoop? = if (bestaat(pad)) knoop(pad) else null

    /** (naam, pad) van [wortel] tot en met [pad]; leeg als [pad] niet onder [wortel] ligt. */
    fun kruimels(pad: String, wortel: String): List<Pair<String, String>> {
        if (pad != wortel && !pad.startsWith("$wortel/")) return emptyList()
        val lijst = mutableListOf(naam(wortel) to wortel)
        var huidig = wortel
        pad.removePrefix(wortel).split('/').filter { it.isNotEmpty() }.forEach { deel ->
            huidig = "$huidig/$deel"
            lijst += deel to huidig
        }
        return lijst
    }

    private fun knoop(pad: String): Knoop {
        val t = tellingen.getValue(pad)
        return Knoop(pad, naam(pad), t.totaal, t.nieuwsteUtc, t.omslag)
    }

    companion object {
        const val TELEFOON = "/storage/emulated/0"

        private val JAAR = Regex("""\d{4}""")

        private fun naam(pad: String) = if (pad == TELEFOON) "Telefoon" else pad.substringAfterLast('/')

        private fun ouder(pad: String): String? {
            val i = pad.lastIndexOf('/')
            return if (i <= 0) null else pad.substring(0, i)
        }

        private val VOLGORDE: Comparator<Knoop> = Comparator { a, b ->
            val aJaar = JAAR.matches(a.naam)
            val bJaar = JAAR.matches(b.naam)
            when {
                aJaar && bJaar -> b.naam.compareTo(a.naam)
                aJaar -> -1
                bJaar -> 1
                a.nieuwsteUtc != b.nieuwsteUtc -> b.nieuwsteUtc.compareTo(a.nieuwsteUtc)
                else -> a.naam.compareTo(b.naam)
            }
        }
    }
}
