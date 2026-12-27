package nl.ltc.galerij.prullenbak

import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import nl.ltc.galerij.index.IndexDatabase
import nl.ltc.galerij.index.MediaItem
import nl.ltc.galerij.index.Wacht

/**
 * Verwijderen in twee stappen: eerst alleen uit beeld, en als de balk met Terugzetten weg is samen naar de prullenbak.
 * De lijst staat in de index, dus hij blijft staan als de app tussendoor gesloten wordt. Eén gedeelde instantie: [van].
 */
class Wachtrij private constructor(context: Context) {
    private val dao = IndexDatabase.van(context).dao()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    /** alles op volgorde: nooit iets terugzetten voordat het weggelegd is */
    private val slot = Mutex()

    private val _balk = MutableStateFlow(Balk())

    /** wat er met Terugzetten terug kan */
    val balk: StateFlow<Balk> = _balk.asStateFlow()

    private val _terug = MutableSharedFlow<List<MediaItem>>(extraBufferCapacity = 8)

    /** net teruggezet: de viewer zet ze weer op hun plek */
    val terug: SharedFlow<List<MediaItem>> = _terug.asSharedFlow()

    /** nu bij Android, op weg de prullenbak in */
    val gaatErin = MutableStateFlow<List<MediaItem>>(emptyList())

    /** nu bij Android, op weg eruit */
    var gaatEruit: List<MediaItem> = emptyList()

    /** Meteen uit beeld. [gedaan]: Android heeft het zelf gevraagd en hem al in de prullenbak gezet. */
    fun legWeg(item: MediaItem, gedaan: Boolean) {
        _balk.update { it.met(item, gedaan) }
        scope.launch { slot.withLock { dao.zetWacht(listOf(Wacht(item.id, gedaan))) } }
    }

    fun haalTerug(items: List<MediaItem>) {
        scope.launch {
            slot.withLock { dao.uitWacht(items.map { it.id }) }
            _terug.emit(items)
        }
    }

    fun sluitBalk() {
        _balk.value = Balk()
    }

    /** Wat nu naar de prullenbak mag. */
    suspend fun aanDeBeurt(): List<MediaItem> = slot.withLock {
        val nogTerug = _balk.value.items.mapTo(HashSet()) { it.id }
        dao.wachtend().filter { it.id !in nogTerug }
    }

    /** Het antwoord van Android. Lukte het niet, dan komen ze gewoon weer in beeld. */
    fun erinKlaar(gelukt: Boolean) {
        val items = gaatErin.value
        if (gelukt) {
            scope.launch {
                slot.withLock { dao.zetWacht(items.map { Wacht(it.id, gedaan = true) }) }
                gaatErin.value = emptyList()
            }
        } else {
            haalTerug(items)
            gaatErin.value = emptyList()
        }
    }

    companion object {
        @Volatile private var instantie: Wachtrij? = null

        fun van(context: Context): Wachtrij = instantie ?: synchronized(this) {
            instantie ?: Wachtrij(context.applicationContext).also { instantie = it }
        }
    }
}

/** De foto's waar de knop Terugzetten over gaat, in de volgorde waarin ze verwijderd zijn. */
data class Balk(val items: List<MediaItem> = emptyList(), val gedaan: Boolean = false) {
    fun met(item: MediaItem, isGedaan: Boolean): Balk = when {
        isGedaan != gedaan -> Balk(listOf(item), isGedaan)
        items.any { it.id == item.id } -> this
        else -> copy(items = items + item)
    }
}
