package nl.ltc.bestanden.kern

import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext

enum class RijSoort { OPSLAG, MAP, BESTAND, MELDING }

data class BoomRij(
    val pad: String,
    val naam: String,
    val soort: RijSoort,
    val diepte: Int,
    val grootte: Long = 0,
    val gewijzigd: Long = 0,
    val open: Boolean = false,
    val huidig: Boolean = false,
) {
    /** Uniek binnen de boom, ook voor een melding onder een map. */
    val sleutel: String get() = if (soort == RijSoort.MELDING) "$pad\u0000" else pad
}

data class BoomStaat(val rijen: List<BoomRij> = emptyList(), val huidigeMap: String = "")

/** De mappenboom van één paneel. Alle opslagen staan onder elkaar als takken. */
class Boom(private val lezer: MapLezer, weergave: Weergave = Weergave()) {
    private val slot = Any()
    private var opslagen: List<Opslag> = emptyList()
    private var weergave = weergave
    private val open = LinkedHashSet<String>()
    private val inhoud = HashMap<String, MapInhoud>()
    private var huidig = ""

    private val _staat = MutableStateFlow(BoomStaat())
    val staat: StateFlow<BoomStaat> = _staat.asStateFlow()

    fun openMappen(): List<String> = synchronized(slot) { open.toList() }

    /** Eerste keer vullen, met de mappen die de vorige keer open stonden. */
    suspend fun begin(opslagen: List<Opslag>, eerderOpen: List<String>, eerderHuidig: String?) {
        val eerste = opslagen.firstOrNull()?.wortel?.path ?: return
        val mappen = (listOf(eerste) + eerderOpen).distinct().filter { pad -> opslagen.any { pad.ligtIn(it.wortel.path) } }
        val gelezen = lees(mappen)
        synchronized(slot) {
            this.opslagen = opslagen
            open.clear()
            inhoud.clear()
            for ((pad, wat) in gelezen) {
                if (wat is MapInhoud.Goed || pad == eerste) {
                    open += pad
                    inhoud[pad] = wat
                }
            }
            huidig = eerderHuidig?.takeIf { it in open } ?: eerste
            publiceer()
        }
    }

    fun zetOpslagen(nieuw: List<Opslag>) = synchronized(slot) {
        if (nieuw == opslagen) return@synchronized
        opslagen = nieuw
        open.removeAll { pad -> nieuw.none { pad.ligtIn(it.wortel.path) } }
        inhoud.keys.retainAll(open)
        if (huidig !in open) huidig = nieuw.firstOrNull()?.wortel?.path.orEmpty()
        publiceer()
    }

    /** Een dichte map gaat open en een open map gaat dicht. Met [eerstKiezen] wordt een open map eerst de huidige. */
    suspend fun tik(pad: String, eerstKiezen: Boolean = false) {
        val moetLezen = synchronized(slot) {
            when {
                pad !in open -> true
                eerstKiezen && pad != huidig -> { huidig = pad; publiceer(); false }
                else -> { sluit(pad); publiceer(); false }
            }
        }
        if (moetLezen) klapOpen(pad)
    }

    suspend fun klapOpen(pad: String) {
        val gelezen = lees(listOf(pad))
        synchronized(slot) {
            open += pad
            inhoud[pad] = gelezen.getValue(pad)
            huidig = pad
            publiceer()
        }
    }

    /** Terug: de huidige map dicht. Geeft false als alleen de opslag zelf nog open is. */
    fun terug(): Boolean = synchronized(slot) {
        if (opslagen.any { it.wortel.path == huidig }) return@synchronized false
        sluit(huidig)
        publiceer()
        true
    }

    /** Opent alles boven [pad] en maakt de map eromheen de huidige. */
    suspend fun toon(pad: String) {
        val wortel = synchronized(slot) { opslagen.firstOrNull { pad.ligtIn(it.wortel.path) }?.wortel?.path } ?: return
        val keten = generateSequence(File(pad)) { it.parentFile }.map { it.path }.takeWhile { it.ligtIn(wortel) }.toList().reversed()
        val gelezen = lees(keten)
        synchronized(slot) {
            var laatste = wortel
            for (map in keten) {
                val wat = gelezen.getValue(map)
                if (wat !is MapInhoud.Goed) break
                open += map
                inhoud[map] = wat
                laatste = map
            }
            huidig = laatste
            publiceer()
        }
    }

    /** Leest alleen de open mappen uit [paden] opnieuw; zonder [paden] alle open mappen. */
    suspend fun ververs(paden: Collection<String>? = null) {
        val mappen = synchronized(slot) { if (paden == null) open.toList() else paden.filter { it in open }.distinct() }
        if (mappen.isEmpty()) return
        val gelezen = lees(mappen)
        synchronized(slot) {
            for ((pad, wat) in gelezen) {
                if (pad !in open) continue // intussen dichtgeklapt
                if (wat == MapInhoud.Weg) sluit(pad) else inhoud[pad] = wat
            }
            publiceer()
        }
    }

    suspend fun zetWeergave(nieuw: Weergave) {
        synchronized(slot) { weergave = nieuw }
        ververs()
    }

    private suspend fun lees(mappen: List<String>): Map<String, MapInhoud> = withContext(Dispatchers.IO) {
        val hoe = synchronized(slot) { weergave }
        mappen.associateWith { lezer.lees(File(it), hoe) }
    }

    private fun sluit(pad: String) {
        open.removeAll { it.ligtIn(pad) }
        inhoud.keys.retainAll(open)
        if (huidig.ligtIn(pad)) {
            huidig = generateSequence(File(pad).parentFile) { it.parentFile }.map { it.path }.firstOrNull { it in open }
                ?: opslagen.firstOrNull { pad.ligtIn(it.wortel.path) }?.wortel?.path.orEmpty()
        }
    }

    private fun publiceer() {
        val rijen = ArrayList<BoomRij>()
        for (opslag in opslagen) {
            val pad = opslag.wortel.path
            rijen += BoomRij(pad, opslag.naam, RijSoort.OPSLAG, 0, open = pad in open, huidig = pad == huidig)
            if (pad in open) kinderen(pad, 1, rijen)
        }
        _staat.value = BoomStaat(rijen, huidig)
    }

    private fun kinderen(map: String, diepte: Int, naar: MutableList<BoomRij>) {
        val wat = inhoud[map]
        if (wat == MapInhoud.GeenToegang) return melding(map, "Geen toegang", diepte, naar)
        val items = (wat as? MapInhoud.Goed ?: return).items
        if (items.isEmpty()) return melding(map, if (wat.verborgen == 0) "Lege map" else "Alleen verborgen bestanden", diepte, naar)
        for (item in items) {
            val isOpen = item.isMap && item.pad in open
            naar += BoomRij(
                pad = item.pad,
                naam = item.naam,
                soort = if (item.isMap) RijSoort.MAP else RijSoort.BESTAND,
                diepte = diepte,
                grootte = item.grootte,
                gewijzigd = item.gewijzigd,
                open = isOpen,
                huidig = item.pad == huidig,
            )
            if (isOpen) kinderen(item.pad, diepte + 1, naar)
        }
    }

    private fun melding(map: String, tekst: String, diepte: Int, naar: MutableList<BoomRij>) {
        naar += BoomRij(map, tekst, RijSoort.MELDING, diepte)
    }
}
