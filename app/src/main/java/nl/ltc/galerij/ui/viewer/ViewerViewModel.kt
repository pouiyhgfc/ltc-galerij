package nl.ltc.galerij.ui.viewer

import android.app.Application
import android.util.LruCache
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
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

    suspend fun laadItem(id: Long): MediaItem? {
        cache.get(id)?.let { return it }
        return dao.item(id)?.also { cache.put(id, it) }
    }
}
