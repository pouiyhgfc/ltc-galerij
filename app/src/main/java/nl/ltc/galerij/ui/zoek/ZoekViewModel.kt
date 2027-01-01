package nl.ltc.galerij.ui.zoek

import android.app.Application
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext
import nl.ltc.galerij.index.IndexDatabase
import nl.ltc.galerij.index.MapInfo
import nl.ltc.galerij.tijd.parseZoneId
import nl.ltc.galerij.ui.kaart.LandGroep
import nl.ltc.galerij.ui.kaart.LandZoeker
import nl.ltc.galerij.ui.kaart.groepeerLanden
import nl.ltc.galerij.zoek.Periode
import nl.ltc.galerij.zoek.Plaats
import nl.ltc.galerij.zoek.Soort
import nl.ltc.galerij.zoek.Voorbeeld
import nl.ltc.galerij.zoek.ZoekIndexeerder
import nl.ltc.galerij.zoek.ZoekResultaat
import nl.ltc.galerij.zoek.ZoekVoortgang
import nl.ltc.galerij.zoek.ZoekVraag
import nl.ltc.galerij.zoek.Zoeker
import nl.ltc.galerij.zoek.leesPlaatsen
import nl.ltc.galerij.zoek.leesZoekVraag
import nl.ltc.galerij.zoek.normaliseer
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** Wat er met de knoppen gekozen is; dat gaat voor op wat er getypt is. */
data class Keuzes(
    val periode: Periode? = null,
    val land: String? = null,
    val soort: Soort? = null,
    val map: String? = null,
    /** filters die uitdrukkelijk op Alles staan, ook als er iets getypt is */
    val alles: Set<Filter> = emptySet(),
)

data class ZoekStaat(
    val vraag: ZoekVraag = ZoekVraag(),
    val voorbeeld: Voorbeeld? = null,
    val resultaat: ZoekResultaat? = null,
    val mislukt: Boolean = false,
)

@OptIn(FlowPreview::class, ExperimentalCoroutinesApi::class)
class ZoekViewModel(app: Application, savedStateHandle: SavedStateHandle) : AndroidViewModel(app) {
    private val dao = IndexDatabase.van(app).dao()
    private val zoeker = Zoeker.van(app)

    private val _invoer = MutableStateFlow("")
    val invoer: StateFlow<String> = _invoer.asStateFlow()

    private val _keuzes = MutableStateFlow(Keuzes())
    val keuzes: StateFlow<Keuzes> = _keuzes.asStateFlow()

    private val _voorbeeld = MutableStateFlow<Voorbeeld?>(
        savedStateHandle.get<Long>("lijkt")?.takeIf { it >= 0 }?.let(Voorbeeld::Eigen),
    )
    val voorbeeld: StateFlow<Voorbeeld?> = _voorbeeld.asStateFlow()

    val voortgang: StateFlow<ZoekVoortgang> = ZoekIndexeerder.van(app).voortgang

    val mappen: StateFlow<List<MapInfo>> = dao.mappen()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val landen: StateFlow<List<LandGroep>> = dao.kaartPunten()
        .map { punten -> withContext(Dispatchers.Default) { groepeerLanden(punten, LandZoeker.van(app)::zoek) } }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    /** Hoeveel foto's en video's er per dag zijn, voor de stippen in de kalender. Alleen uitgerekend als die open is. */
    val fotoDagen: StateFlow<Map<LocalDate, Int>> = dao.aantalItems()
        .mapLatest {
            withContext(Dispatchers.Default) {
                dao.dagTijden().groupingBy { Instant.ofEpochMilli(it.momentUtc).atZone(parseZoneId(it.tijdzoneId) ?: ZoneId.systemDefault()).toLocalDate() }.eachCount()
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyMap())

    private val plaatsen: StateFlow<Map<String, Plaats>> = dao.kaartPunten()
        .map { punten ->
            withContext(Dispatchers.IO) {
                app.assets.open("zoek/plaatsen.tsv").bufferedReader().useLines { leesPlaatsen(it, punten) }
            }
        }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyMap())

    /** Wat er getypt is samen met de knoppen, meteen bijgewerkt. */
    val vraag: StateFlow<ZoekVraag> = combine(_invoer, _keuzes, landen, plaatsen) { tekst, gekozen, land, plaats ->
        val getypt = leesZoekVraag(tekst, LocalDate.now(), land.associate { normaliseer(it.naam) to it.code }, plaats)
        getypt.copy(
            periode = gekozen.periode ?: getypt.periode.takeIf { Filter.DATUM !in gekozen.alles },
            maand = getypt.maand.takeIf { gekozen.periode == null && Filter.DATUM !in gekozen.alles },
            land = gekozen.land ?: getypt.land.takeIf { Filter.LAND !in gekozen.alles },
            plaats = getypt.plaats.takeIf { gekozen.land == null && Filter.LAND !in gekozen.alles },
            soort = gekozen.soort ?: getypt.soort.takeIf { Filter.SOORT !in gekozen.alles },
            map = gekozen.map,
        )
    }.stateIn(viewModelScope, SharingStarted.Eagerly, ZoekVraag())

    // het aantal hoort erbij: na verwijderen of terugzetten klopt het vorige resultaat niet meer
    val staat: StateFlow<ZoekStaat> = combine(vraag, _voorbeeld, dao.aantalItems(), ::Triple)
        .distinctUntilChanged()
        .debounce(300)
        .mapLatest { (v, vb) ->
            try {
                ZoekStaat(v, vb, zoeker.zoek(v, vb))
            } catch (fout: CancellationException) {
                throw fout
            } catch (fout: Exception) {
                Log.w("LtcZoek", "zoeken mislukt", fout)
                ZoekStaat(v, vb, mislukt = true)
            }
        }
        .stateIn(viewModelScope, SharingStarted.Eagerly, ZoekStaat())

    /** Bij terugkomen uit de viewer niet weer het toetsenbord openen. */
    var eersteKeer = _voorbeeld.value == null

    fun typ(tekst: String) {
        _invoer.value = tekst
        _keuzes.update { it.copy(alles = emptySet()) }
        if (tekst.isNotEmpty()) _voorbeeld.value = null
    }

    fun kiesPeriode(periode: Periode?) = _keuzes.update { it.copy(periode = periode, alles = it.alles.met(Filter.DATUM, periode)) }
    fun kiesLand(land: String?) = _keuzes.update { it.copy(land = land, alles = it.alles.met(Filter.LAND, land)) }
    fun kiesSoort(soort: Soort?) = _keuzes.update { it.copy(soort = soort, alles = it.alles.met(Filter.SOORT, soort)) }
    fun kiesMap(map: String?) = _keuzes.update { it.copy(map = map) }

    private fun Set<Filter>.met(filter: Filter, waarde: Any?): Set<Filter> = if (waarde == null) this + filter else this - filter

    fun kiesVoorbeeld(nieuw: Voorbeeld?) {
        _voorbeeld.value = nieuw
        if (nieuw != null) _invoer.value = ""
    }

    init {
        zoeker.warmOp()
    }

    override fun onCleared() = zoeker.sluit()
}
