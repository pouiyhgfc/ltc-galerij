package nl.ltc.bestanden.ui

import android.app.Application
import android.content.Context
import android.os.FileObserver
import android.os.SystemClock
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.edit
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.launch
import nl.ltc.bestanden.kern.Boom
import nl.ltc.bestanden.kern.BoomRij
import nl.ltc.bestanden.kern.Conflict
import nl.ltc.bestanden.kern.Keuze
import nl.ltc.bestanden.kern.MapLezer
import nl.ltc.bestanden.kern.Opdracht
import nl.ltc.bestanden.kern.Plan
import nl.ltc.bestanden.kern.RijSoort
import nl.ltc.bestanden.kern.Soort
import nl.ltc.bestanden.kern.Sortering
import nl.ltc.bestanden.kern.Verkenning
import nl.ltc.bestanden.kern.Weergave
import nl.ltc.bestanden.kern.ligtIn
import nl.ltc.bestanden.ltc

/** Wat er over de tabs heen ligt. */
sealed interface Venster {
    data class Doel(val soort: Soort, val bronnen: List<String>) : Venster
    data class Conflicten(val opdracht: Opdracht, val conflicten: List<Conflict>) : Venster
    data class NieuweMap(val ouder: String, val inDoel: Doel? = null) : Venster
    data class Hernoem(val pad: String) : Venster
    data class Eigenschappen(val paden: List<String>) : Venster
    data class ZipBestand(val pad: String) : Venster
    data object Prullenbak : Venster
    data object Instellingen : Venster
}

/** Eén van de twee panelen. */
class Paneel(val nummer: Int, private val scope: CoroutineScope, private val bewaard: android.content.SharedPreferences, weergave: Weergave) {
    val boom = Boom(MapLezer(), weergave)
    var gekozen by mutableStateOf(emptySet<String>())
        private set
    private var kijker: FileObserver? = null
    private val wijziging = MutableSharedFlow<String>(extraBufferCapacity = 1, onBufferOverflow = BufferOverflow.DROP_OLDEST)

    @OptIn(FlowPreview::class)
    suspend fun begin(app: nl.ltc.bestanden.BestandenApp) {
        val open = bewaard.getString("open$nummer", "").orEmpty().split('\u0000').filter { it.isNotEmpty() }
        boom.begin(app.opslagen.alle(), open, bewaard.getString("huidig$nummer", null))
        scope.launch { boom.staat.distinctUntilChangedBy { it.huidigeMap }.collect { volg(it.huidigeMap) } }
        // even wachten: een andere app schrijft vaak veel bestanden achter elkaar
        scope.launch { wijziging.debounce(500).collect { boom.ververs(listOf(it)) } }
    }

    fun bewaar() = bewaard.edit {
        putString("open$nummer", boom.openMappen().joinToString("\u0000"))
        putString("huidig$nummer", boom.staat.value.huidigeMap)
    }

    fun kies(pad: String) {
        gekozen = if (pad in gekozen) gekozen - pad else gekozen + pad
    }

    fun kiesNiets() {
        gekozen = emptySet()
    }

    fun kiesAlles(paden: Collection<String>) {
        gekozen = gekozen + paden
    }

    /** Wat er niet meer is of dichtgeklapt is, blijft niet ongezien gekozen. */
    fun ruimKeuzeOp(rijen: List<BoomRij>) {
        if (gekozen.isEmpty()) return
        val zichtbaar = rijen.mapTo(HashSet()) { it.pad }
        val over = gekozen.filterTo(HashSet()) { it in zichtbaar }
        if (over.size != gekozen.size) gekozen = over
    }

    private fun volg(map: String) {
        kijker?.stopWatching()
        if (map.isEmpty()) return
        val wat = FileObserver.CREATE or FileObserver.DELETE or FileObserver.MOVED_FROM or FileObserver.MOVED_TO or FileObserver.CLOSE_WRITE
        kijker = object : FileObserver(File(map), wat) {
            override fun onEvent(event: Int, path: String?) {
                wijziging.tryEmit(map)
            }
        }.apply { startWatching() }
    }
}

class AppModel(app: Application) : AndroidViewModel(app) {
    private val ltc = app.ltc
    val motor = ltc.motor
    val opslagen = ltc.opslagen
    private val bewaard = app.getSharedPreferences("ltc", Context.MODE_PRIVATE)

    var weergave by mutableStateOf(
        Weergave(
            sortering = Sortering.entries.getOrElse(bewaard.getInt("sortering", 0)) { Sortering.NAAM },
            oplopend = bewaard.getBoolean("oplopend", true),
            metVerborgen = bewaard.getBoolean("verborgen", false),
        ),
    )
        private set
    val panelen = List(2) { Paneel(it, viewModelScope, bewaard, weergave) }
    var actief by mutableIntStateOf(bewaard.getInt("actief", 0))
        private set
    var tab by mutableStateOf(Tab.MAPPEN)
        private set
    var venster by mutableStateOf<Venster?>(null)
    var favorieten by mutableStateOf(bewaard.getString("favorieten", "").orEmpty().split('\u0000').filter { it.isNotEmpty() })
        private set
    var klaar by mutableStateOf(false)
        private set
    private var begonnen: Job? = null

    val paneel: Paneel get() = panelen[actief]
    val ander: Paneel get() = panelen[1 - actief]

    /** Pas als er toegang is. */
    fun begin() {
        if (begonnen != null) return
        begonnen = viewModelScope.launch {
            motor.begin().join()
            opslagen.ververs()
            panelen.forEach { it.begin(ltc) }
            klaar = true
            launch { opslagen.lijst.collect { lijst -> panelen.forEach { it.boom.zetOpslagen(lijst) } } }
            launch { motor.gewijzigd.collect { mappen -> panelen.forEach { it.boom.ververs(mappen) } } }
            for (p in panelen) launch { p.boom.staat.collect { p.ruimKeuzeOp(it.rijen) } }
            launch {
                motor.bericht.collectLatest { bericht ->
                    // met problemen erbij blijft hij staan tot je hem wegtikt
                    if (bericht == null || bericht.problemen.isNotEmpty()) return@collectLatest
                    delay(if (bericht.prullenbak.isEmpty()) 5_000 else 12_000)
                    motor.berichtWeg(bericht.nummer)
                }
            }
        }
    }

    /** Terug in de app: een andere app kan iets veranderd hebben. */
    suspend fun inBeeld() {
        begonnen?.join()
        panelen.forEach { it.boom.ververs() }
        while (true) {
            delay(3_000)
            opslagen.ververs()
        }
    }

    fun bewaar() {
        if (!klaar) return
        panelen.forEach { it.bewaar() }
        bewaard.edit { putInt("actief", actief) }
    }

    fun wordActief(nummer: Int) {
        actief = nummer
    }

    fun gaNaar(nieuw: Tab) {
        tab = nieuw
    }

    fun tik(rij: BoomRij, open: (String) -> Unit) {
        val p = paneel
        when {
            rij.soort == RijSoort.MELDING -> Unit
            p.gekozen.isNotEmpty() && rij.soort == RijSoort.BESTAND -> p.kies(rij.pad)
            rij.soort != RijSoort.BESTAND -> viewModelScope.launch {
                val start = SystemClock.elapsedRealtime()
                p.boom.tik(rij.pad)
                val duur = SystemClock.elapsedRealtime() - start
                if (duur > 100) Log.i("LTC", "map geopend in $duur ms")
            }
            rij.naam.endsWith(".zip", ignoreCase = true) -> venster = Venster.ZipBestand(rij.pad)
            else -> open(rij.pad)
        }
    }

    fun toonInMappen(pad: String) {
        tab = Tab.MAPPEN
        venster = null
        viewModelScope.launch { paneel.boom.toon(pad) }
    }

    /** Zonder dingen die al in een gekozen map zitten. */
    fun gekozenPaden(): List<String> = paneel.gekozen.let { alles -> alles.filter { pad -> alles.none { it != pad && pad.ligtIn(it) } } }

    fun verwijderGekozen() {
        motor.verwijder(gekozenPaden())
        paneel.kiesNiets()
    }

    fun vraagDoel(soort: Soort) {
        venster = Venster.Doel(soort, gekozenPaden())
    }

    /** @return uitleg als het niet kan */
    suspend fun voerUit(soort: Soort, bronnen: List<String>, doel: String): String? {
        val opdracht = Opdracht.nieuw(soort, bronnen, doel)
        when (val uitkomst = motor.verken(opdracht)) {
            is Verkenning.Geweigerd -> return uitkomst.uitleg
            is Verkenning.Goed ->
                if (uitkomst.conflicten.all { !it.magOverschrijven && it.standaard == Keuze.BEIDE }) {
                    start(opdracht, emptyMap(), uitkomst.plan)
                } else {
                    venster = Venster.Conflicten(opdracht, uitkomst.conflicten)
                }
        }
        return null
    }

    fun start(opdracht: Opdracht, keuzes: Map<Conflict, Keuze>, plan: Plan? = null) {
        motor.start(opdracht, keuzes, plan)
        paneel.kiesNiets()
        venster = null
    }

    fun zetWeergave(nieuw: Weergave) {
        weergave = nieuw
        bewaard.edit {
            putInt("sortering", nieuw.sortering.ordinal)
            putBoolean("oplopend", nieuw.oplopend)
            putBoolean("verborgen", nieuw.metVerborgen)
        }
        viewModelScope.launch { panelen.forEach { it.boom.zetWeergave(nieuw) } }
    }

    fun wisselFavoriet(pad: String) {
        favorieten = if (pad in favorieten) favorieten - pad else favorieten + pad
        bewaard.edit { putString("favorieten", favorieten.joinToString("\u0000")) }
    }
}
