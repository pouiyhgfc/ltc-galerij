package nl.ltc.galerij.ui.kaart

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import nl.ltc.galerij.index.IndexDatabase
import nl.ltc.galerij.index.KaartPunt
import nl.ltc.galerij.index.MediaItem

class KaartViewModel(app: Application) : AndroidViewModel(app) {
    private val dao = IndexDatabase.van(app).dao()

    val punten: StateFlow<List<KaartPunt>?> = dao.kaartPunten()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = null,
        )

    val geoJson: StateFlow<String?> = punten
        .filterNotNull()
        .map { lijst -> withContext(Dispatchers.Default) { bouwGeoJson(lijst) } }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = null,
        )

    var laatsteCamera: StartCamera? = null

    private val _geselecteerdeItems = MutableStateFlow<List<MediaItem>>(emptyList())
    val geselecteerdeItems: StateFlow<List<MediaItem>> = _geselecteerdeItems.asStateFlow()

    private val _totaalInGroep = MutableStateFlow(0)
    val totaalInGroep: StateFlow<Int> = _totaalInGroep.asStateFlow()

    private var selectieJob: Job? = null

    fun selecteerGroep(ids: List<Long>, totaal: Int) {
        val beperkt = ids.distinct().take(MAX_GROEP_ITEMS)
        if (beperkt.isEmpty()) {
            sluitGroep()
            return
        }
        selectieJob?.cancel()
        selectieJob = viewModelScope.launch {
            val items = withContext(Dispatchers.IO) { dao.itemsOpIds(beperkt) }
            _totaalInGroep.value = totaal
            _geselecteerdeItems.value = items
        }
    }

    fun sluitGroep() {
        selectieJob?.cancel()
        _totaalInGroep.value = 0
        _geselecteerdeItems.value = emptyList()
    }
}
