package nl.ltc.galerij.ui.viewer

import android.app.Application
import android.util.LruCache
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import nl.ltc.galerij.index.IndexDatabase
import nl.ltc.galerij.index.MediaItem
import nl.ltc.galerij.prullenbak.Wachtrij
import nl.ltc.galerij.regels.Voorkeuren
import nl.ltc.galerij.zoek.Zoeker

class ViewerViewModel(
    app: Application,
    savedStateHandle: SavedStateHandle,
) : AndroidViewModel(app) {
    private val dao = IndexDatabase.van(app).dao()

    val bron: Bron = Bron.vanRoute(savedStateHandle.get<String>("bron"))
    val startId: Long = savedStateHandle.get<Long>("id") ?: -1L

    private val _ids = MutableStateFlow<List<Long>?>(null)
    val ids: StateFlow<List<Long>?> = _ids.asStateFlow()

    private val cache = LruCache<Long, MediaItem>(64)

    init {
        viewModelScope.launch {
            _ids.value = when (val b = bron) {
                Bron.Alles -> dao.idsAlles(Voorkeuren.van(app).appsInAlles.value)
                is Bron.Map -> dao.idsInMap(b.pad)
                is Bron.Lijst -> b.ids
                Bron.Zoek -> Zoeker.van(app).laatsteIds.ifEmpty { listOf(startId) }
            }
        }
    }

    private class Weggehaald(val item: MediaItem, val plek: Int)

    /** in deze volgorde uit beeld gehaald; terugzetten gaat andersom, dan klopt elke plek weer */
    private val weggehaald = ArrayList<Weggehaald>()

    private val _naarPlek = Channel<Int>(Channel.CONFLATED)

    /** de bladzijde van een net teruggezette foto */
    val naarPlek: Flow<Int> = _naarPlek.receiveAsFlow()

    init {
        viewModelScope.launch { Wachtrij.van(app).terug.collect(::zetTerug) }
    }

    /** Uit beeld; de [Wachtrij] regelt de rest. */
    fun haalWeg(item: MediaItem) {
        val plek = _ids.value.orEmpty().indexOf(item.id)
        if (plek < 0) return
        weggehaald += Weggehaald(item, plek)
        cache.remove(item.id)
        _ids.update { it?.minus(item.id) }
    }

    private fun zetTerug(items: List<MediaItem>) {
        val terug = items.mapTo(HashSet()) { it.id }
        val hier = weggehaald.filter { it.item.id in terug }
        if (hier.isEmpty()) return
        weggehaald.removeAll(hier)
        for (weg in hier.asReversed()) {
            // de index volgt pas zo; tot die tijd is dit het item
            cache.put(weg.item.id, weg.item)
            _ids.update { it?.metOp(weg.plek, weg.item.id) }
        }
        _ids.value?.indexOf(hier.last().item.id)?.takeIf { it >= 0 }?.let(_naarPlek::trySend)
    }

    /** wacht op de vraag van Android; tot het antwoord er is, kan er niet nog een weg */
    private var gevraagd: MediaItem? = null

    fun begintVraag(item: MediaItem): Boolean {
        if (gevraagd != null) return false
        gevraagd = item
        return true
    }

    /** Het antwoord van Android; geeft de foto die nu echt in de prullenbak staat. */
    fun vraagKlaar(gelukt: Boolean): MediaItem? = gevraagd.takeIf { gelukt }.also { gevraagd = null }

    /** Zet de net bewaarde kopie [id] voor zijn origineel [bij]; geeft de bladzijde. */
    fun toonKopie(id: Long, bij: Long?): Int? {
        _ids.update { it?.metOp(it.indexOf(bij).coerceAtLeast(0), id) }
        return _ids.value?.indexOf(id)?.takeIf { it >= 0 }
    }

    suspend fun laadItem(id: Long): MediaItem? {
        cache.get(id)?.let { return it }
        return dao.item(id)?.also { cache.put(id, it) }
    }
}

/** Dezelfde lijst met [id] op [plek]; stond hij er nog in, dan verandert er niets. */
internal fun List<Long>.metOp(plek: Int, id: Long): List<Long> =
    if (id in this) this else toMutableList().apply { add(plek.coerceIn(0, size), id) }
