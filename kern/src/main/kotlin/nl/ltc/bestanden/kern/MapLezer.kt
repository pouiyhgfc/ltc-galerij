package nl.ltc.bestanden.kern

import java.io.File
import java.io.IOException
import java.nio.file.Files
import java.nio.file.LinkOption.NOFOLLOW_LINKS
import java.nio.file.attribute.BasicFileAttributes
import java.util.stream.IntStream

data class Item(
    val pad: String,
    val naam: String,
    val isMap: Boolean,
    val grootte: Long,
    val gewijzigd: Long,
) {
    val bestand: File get() = File(pad)
}

enum class Sortering { NAAM, DATUM, GROOTTE }

data class Weergave(
    val sortering: Sortering = Sortering.NAAM,
    val oplopend: Boolean = true,
    val metVerborgen: Boolean = false,
)

sealed interface MapInhoud {
    /** [verborgen]: hoeveel er is weggelaten omdat de naam met een punt begint. */
    data class Goed(val items: List<Item>, val verborgen: Int = 0) : MapInhoud
    data object GeenToegang : MapInhoud
    data object Weg : MapInhoud
}

/**
 * Leest één map. Elke vraag aan de opslag kost op Android tijd, omdat die langs een apart proces gaat.
 * Daarom: één keer de namen, en per bestand precies één vraag voor soort, grootte en datum samen.
 */
class MapLezer {
    fun lees(map: File, weergave: Weergave = Weergave()): MapInhoud {
        val namen = map.list()
            ?: return if (Files.notExists(map.toPath())) MapInhoud.Weg else MapInhoud.GeenToegang
        val alles = namen.filterNot(::isEigenBestand)
        val zichtbaar = if (weergave.metVerborgen) alles else alles.filterNot { it.startsWith('.') }
        val items = arrayOfNulls<Item>(zichtbaar.size)
        val reeks = IntStream.range(0, zichtbaar.size)
        // het opslagproces beantwoordt meerdere vragen tegelijk; bij een kleine map kost verdelen meer dan het oplevert
        (if (zichtbaar.size >= VEEL) reeks.parallel() else reeks).forEach { i ->
            items[i] = item(File(map, zichtbaar[i]))
        }
        return MapInhoud.Goed(items.filterNotNull().sortedWith(vergelijker(weergave)), alles.size - zichtbaar.size)
    }

    companion object {
        private const val VEEL = 200

        /** null als het bestand intussen weg is. */
        fun item(bestand: File): Item? = try {
            val a = Files.readAttributes(bestand.toPath(), BasicFileAttributes::class.java, NOFOLLOW_LINKS)
            Item(bestand.path, bestand.name, a.isDirectory, if (a.isDirectory) 0 else a.size(), a.lastModifiedTime().toMillis())
        } catch (_: IOException) {
            null
        }

        fun vergelijker(weergave: Weergave): Comparator<Item> {
            val opNaam = Comparator<Item> { a, b -> NaamRegels.volgorde.compare(a.naam, b.naam) }
            val basis = when (weergave.sortering) {
                Sortering.NAAM -> opNaam
                Sortering.DATUM -> compareBy<Item> { it.gewijzigd }.then(opNaam)
                Sortering.GROOTTE -> compareBy<Item> { it.grootte }.then(opNaam)
            }
            return compareByDescending<Item> { it.isMap }.then(if (weergave.oplopend) basis else basis.reversed())
        }
    }
}
