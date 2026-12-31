package nl.ltc.bestanden.kern

import java.io.File
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.channels.trySendBlocking
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.flowOn

/** Loopt door alle mappen onder een begin, met een paar draden tegelijk. Telkens [perMap] met wat er in die map staat. */
internal class Loper(private val metVerborgen: Boolean) {
    fun loop(begin: List<File>, gestopt: () -> Boolean, perMap: (map: File, items: List<Item>) -> Unit) {
        val rij = LinkedBlockingQueue<File>(begin)
        val bezig = AtomicInteger(begin.size)
        val fout = java.util.concurrent.atomic.AtomicReference<Throwable>()
        val werkers = List(DRADEN) {
            Thread {
                while (bezig.get() > 0 && fout.get() == null && !gestopt()) {
                    val map = rij.poll(20, java.util.concurrent.TimeUnit.MILLISECONDS) ?: continue
                    try {
                        val items = map.list().orEmpty().mapNotNull { naam ->
                            if (isEigenBestand(naam) || (!metVerborgen && naam.startsWith('.'))) null else MapLezer.item(File(map, naam))
                        }
                        perMap(map, items)
                        for (item in items) if (item.isMap) {
                            bezig.incrementAndGet()
                            rij += item.bestand
                        }
                    } catch (e: Throwable) {
                        fout.compareAndSet(null, e)
                    } finally {
                        bezig.decrementAndGet()
                    }
                }
            }.apply { isDaemon = true; start() }
        }
        werkers.forEach { it.join() }
        fout.get()?.let { throw it }
    }

    private companion object {
        const val DRADEN = 4
    }
}

class Zoeker {
    /** Alles met [tekst] in de naam, in groepjes per map. Accenten en hoofdletters tellen niet mee. */
    fun zoek(begin: List<File>, tekst: String, metVerborgen: Boolean): Flow<List<Item>> = callbackFlow {
        val woorden = vlak(tekst).split(' ').filter { it.isNotEmpty() }
        val draad = Thread {
            try {
                if (woorden.isNotEmpty()) {
                    Loper(metVerborgen).loop(begin, { !isActiveNu() }) { _, items ->
                        val raak = items.filter { item -> vlak(item.naam).let { naam -> woorden.all { it in naam } } }
                        if (raak.isNotEmpty()) trySendBlocking(raak)
                    }
                }
                close()
            } catch (e: Throwable) {
                close(e)
            }
        }
        draad.start()
        awaitClose { }
    }.flowOn(Dispatchers.IO)

    private fun kotlinx.coroutines.channels.ProducerScope<*>.isActiveNu() = !channel.isClosedForSend

    companion object {
        private val ACCENTEN = Regex("\\p{Mn}+")

        fun vlak(tekst: String): String =
            java.text.Normalizer.normalize(tekst, java.text.Normalizer.Form.NFD).replace(ACCENTEN, "").lowercase(java.util.Locale.ROOT)
    }
}

data class MapGrootte(val pad: String, val bytes: Long, val bestanden: Int)

/** Hoeveel ruimte elke map inneemt, met alles wat eronder zit. */
class Ruimte private constructor(private val totalen: Map<String, MapGrootte>) {
    fun van(pad: String): MapGrootte? = totalen[pad]

    /** De mappen en bestanden in [map], grootste eerst. */
    fun kinderen(map: File, lezer: MapLezer = MapLezer()): List<Pair<Item, Long>> {
        val inhoud = lezer.lees(map, Weergave(metVerborgen = true)) as? MapInhoud.Goed ?: return emptyList()
        return inhoud.items.map { it to if (it.isMap) totalen[it.pad]?.bytes ?: 0 else it.grootte }.sortedByDescending { it.second }
    }

    companion object {
        fun meet(wortel: File, gestopt: () -> Boolean = { false }, bezig: (bytes: Long) -> Unit = {}): Ruimte? {
            val eigen = ConcurrentHashMap<String, MapGrootte>()
            val som = java.util.concurrent.atomic.AtomicLong()
            Loper(metVerborgen = true).loop(listOf(wortel), gestopt) { map, items ->
                val bestanden = items.filter { !it.isMap }
                val bytes = bestanden.sumOf { it.grootte }
                eigen[map.path] = MapGrootte(map.path, bytes, bestanden.size)
                bezig(som.addAndGet(bytes))
            }
            if (gestopt()) return null
            // diepste eerst optellen bij de map erboven
            val totaal = HashMap<String, MapGrootte>(eigen)
            for (pad in eigen.keys.sortedByDescending { p -> p.count { it == '/' } }) {
                if (pad == wortel.path) continue
                val dit = totaal.getValue(pad)
                totaal.computeIfPresent(pad.substringBeforeLast('/')) { p, boven -> MapGrootte(p, boven.bytes + dit.bytes, boven.bestanden + dit.bestanden) }
            }
            return Ruimte(totaal)
        }
    }
}
