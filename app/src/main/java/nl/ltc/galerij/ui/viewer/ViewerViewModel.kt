package nl.ltc.galerij.ui.viewer

import android.app.Application
import android.util.LruCache
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import nl.ltc.galerij.index.IndexDatabase
import nl.ltc.galerij.index.MediaItem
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

    /** Net naar de prullenbak: dan staat er even een knop om hem terug te zetten. */
    class Weggegooid(val item: MediaItem, val plek: Int)

    /** wacht op antwoord van Android; tot dat er is, kan er niet nog een weg */
    private var gaatWeg: Weggegooid? = null
    private var gaatTerug: Weggegooid? = null
    private val _weggegooid = MutableStateFlow<Weggegooid?>(null)
    val weggegooid: StateFlow<Weggegooid?> = _weggegooid.asStateFlow()

    /** Vlak voor de opdracht aan Android. [direct]: er komt geen vraag, dus hij mag meteen uit beeld. */
    fun begintWeg(item: MediaItem, direct: Boolean): Boolean {
        if (gaatWeg != null) return false
        val weg = Weggegooid(item, _ids.value.orEmpty().indexOf(item.id).coerceAtLeast(0))
        gaatWeg = weg
        if (direct) haalWeg(weg)
        return true
    }

    /** Het antwoord van Android. Ging het niet door en was hij al uit beeld, dan komt hier de bladzijde waar hij weer staat. */
    fun wegKlaar(gelukt: Boolean): Int? {
        val weg = gaatWeg ?: return null
        gaatWeg = null
        if (gelukt) {
            haalWeg(weg)
            return null
        }
        if (_weggegooid.value === weg) _weggegooid.value = null
        return if (weg.item.id in _ids.value.orEmpty()) null else zetOpPlek(weg)
    }

    private fun haalWeg(weg: Weggegooid) {
        if (weg.item.id !in _ids.value.orEmpty()) return
        cache.remove(weg.item.id)
        _ids.update { it?.minus(weg.item.id) }
        _weggegooid.value = weg
    }

    /** Vlak voordat hij terug mag. Apart onthouden: een vraag van Android mag langer openstaan dan de melding. */
    fun begintTerug(weg: Weggegooid) {
        gaatTerug = weg
        _weggegooid.value = null
    }

    /** Android heeft hem teruggezet; geeft de bladzijde waar hij weer staat. */
    fun terugKlaar(): Int? {
        val weg = gaatTerug ?: return null
        gaatTerug = null
        return zetOpPlek(weg)
    }

    private fun zetOpPlek(weg: Weggegooid): Int? {
        // de index volgt pas zo; tot die tijd is dit het item
        cache.put(weg.item.id, weg.item)
        _ids.update { it?.metOp(weg.plek, weg.item.id) }
        return _ids.value?.indexOf(weg.item.id)?.takeIf { it >= 0 }
    }

    /** Zet de net bewaarde kopie [id] voor zijn origineel [bij]; geeft de bladzijde. */
    fun toonKopie(id: Long, bij: Long?): Int? {
        _ids.update { it?.metOp(it.indexOf(bij).coerceAtLeast(0), id) }
        return _ids.value?.indexOf(id)?.takeIf { it >= 0 }
    }

    fun vergeetWeggegooid() {
        _weggegooid.value = null
    }

    suspend fun laadItem(id: Long): MediaItem? {
        cache.get(id)?.let { return it }
        return dao.item(id)?.also { cache.put(id, it) }
    }
}

/** Dezelfde lijst met [id] op [plek]; stond hij er nog in, dan verandert er niets. */
internal fun List<Long>.metOp(plek: Int, id: Long): List<Long> =
    if (id in this) this else toMutableList().apply { add(plek.coerceIn(0, size), id) }
