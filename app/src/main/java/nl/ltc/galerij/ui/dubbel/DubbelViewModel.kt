package nl.ltc.galerij.ui.dubbel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import nl.ltc.galerij.dubbel.DubbelGroep
import nl.ltc.galerij.dubbel.DubbelVoortgang
import nl.ltc.galerij.dubbel.DubbelZoeker
import nl.ltc.galerij.dubbel.aangevinkt
import nl.ltc.galerij.dubbel.mindere
import nl.ltc.galerij.dubbel.wissel
import nl.ltc.galerij.index.IndexDatabase

/** [groepen] is null zolang er nog niets gezocht is. */
class DubbelStaat(
    val groepen: List<DubbelGroep>? = null,
    val weg: Set<Long> = emptySet(),
)

@OptIn(FlowPreview::class)
class DubbelViewModel(app: Application) : AndroidViewModel(app) {
    private val zoeker = DubbelZoeker(app)

    private val _voortgang = MutableStateFlow<DubbelVoortgang?>(null)
    val voortgang: StateFlow<DubbelVoortgang?> = _voortgang.asStateFlow()

    private val groepen = MutableStateFlow<List<DubbelGroep>?>(null)
    private val keuze = MutableStateFlow<Map<Long, Boolean>>(emptyMap())

    val staat: StateFlow<DubbelStaat> = combine(groepen, keuze) { lijst, zelf ->
        DubbelStaat(lijst, if (lijst == null) emptySet() else aangevinkt(lijst, zelf))
    }.stateIn(viewModelScope, SharingStarted.Eagerly, DubbelStaat())

    init {
        // na verwijderen of terugzetten opnieuw; wat al bekeken is, gaat dan niet nog eens
        viewModelScope.launch {
            IndexDatabase.van(app).dao().aantalItems().distinctUntilChanged().debounce(300).collectLatest {
                try {
                    groepen.value = zoeker.zoek { _voortgang.value = it }
                } finally {
                    _voortgang.value = null
                }
            }
        }
    }

    /** Meteen uit de lijst; het opnieuw zoeken volgt vanzelf. */
    fun isWeg(ids: Set<Long>) = groepen.update { lijst ->
        lijst?.mapNotNull { groep ->
            groep.copy(items = groep.items.filter { it.id !in ids }).takeIf { it.items.size > 1 }
        }
    }

    fun tik(groep: DubbelGroep, id: Long) = keuze.update { it + wissel(groep, staat.value.weg, id) }

    /** Alles wat minder is aan (zie [mindere]), of alles uit. */
    fun zetAlles(welke: List<DubbelGroep>, aan: Boolean) = keuze.update { oud ->
        oud + welke.flatMap { groep ->
            val minder = mindere(groep)
            groep.items.map { it.id to (aan && it.id in minder) }
        }
    }
}
