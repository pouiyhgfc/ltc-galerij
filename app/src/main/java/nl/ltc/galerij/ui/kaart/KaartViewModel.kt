package nl.ltc.galerij.ui.kaart

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import nl.ltc.galerij.index.IndexDatabase
import nl.ltc.galerij.index.KaartPunt
import nl.ltc.galerij.index.MediaItem
import nl.ltc.galerij.index.effectiefMomentUtc
import nl.ltc.galerij.index.opnameZone
import java.time.Instant

/** Wat er in het paneel onderin staat. */
data class KaartGroep(
    val items: List<MediaItem>,
    val totaal: Int,
    val land: String?,
    val periode: String,
)

class KaartViewModel(app: Application) : AndroidViewModel(app) {
    private val dao = IndexDatabase.van(app).dao()

    val punten: StateFlow<List<KaartPunt>?> = dao.kaartPunten().bewaard()

    val geoJson: StateFlow<String?> = punten
        .filterNotNull()
        .map { lijst -> withContext(Dispatchers.Default) { bouwGeoJson(lijst) } }
        .bewaard()

    val landen: StateFlow<List<LandGroep>?> = punten
        .filterNotNull()
        .map { lijst -> withContext(Dispatchers.Default) { groepeerLanden(lijst, LandZoeker.van(app)::zoek) } }
        .bewaard()

    var laatsteCamera: StartCamera? = null

    private val _groep = MutableStateFlow<KaartGroep?>(null)
    val groep: StateFlow<KaartGroep?> = _groep.asStateFlow()

    private var selectieJob: Job? = null

    private var gekozen: List<Long> = emptyList()

    fun selecteerGroep(ids: List<Long>, totaal: Int) {
        val beperkt = ids.distinct().take(MAX_GROEP_ITEMS)
        if (beperkt.isEmpty()) {
            sluitGroep()
            return
        }
        selectieJob?.cancel()
        gekozen = beperkt
        selectieJob = viewModelScope.launch {
            _groep.value = withContext(Dispatchers.IO) { leesGroep(beperkt, totaal) }
        }
    }

    private suspend fun leesGroep(ids: List<Long>, totaal: Int): KaartGroep? {
        val items = dao.itemsOpIds(ids)
        if (items.isEmpty()) return null
        val zoeker = LandZoeker.van(getApplication())
        val land = items.firstNotNullOfOrNull { item ->
            val lat = item.lat ?: return@firstNotNullOfOrNull null
            val lon = item.lon ?: return@firstNotNullOfOrNull null
            zoeker.zoek(lat, lon)
        }
        val dagen = items.map { Instant.ofEpochMilli(it.effectiefMomentUtc).atZone(it.opnameZone()).toLocalDate() }
        return KaartGroep(items, totaal, land, formatteerPeriode(dagen.min(), dagen.max()))
    }

    init {
        // iets verwijderd terwijl het paneel open was: dan hoort het daar ook niet meer in
        viewModelScope.launch {
            dao.aantalItems().drop(1).collect {
                val open = _groep.value ?: return@collect
                // alles van de aangetikte plek: wat teruggezet is, komt zo ook weer terug
                val nog = withContext(Dispatchers.IO) { leesGroep(gekozen, open.totaal) }
                _groep.value = nog?.copy(totaal = open.totaal - (open.items.size - nog.items.size))
            }
        }
    }

    fun sluitGroep() {
        selectieJob?.cancel()
        _groep.value = null
    }

    private fun <T> Flow<T>.bewaard(): StateFlow<T?> =
        stateIn(scope = viewModelScope, started = SharingStarted.WhileSubscribed(5_000), initialValue = null)
}
