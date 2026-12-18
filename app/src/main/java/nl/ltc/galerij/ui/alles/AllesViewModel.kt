package nl.ltc.galerij.ui.alles

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.paging.Pager
import androidx.paging.PagingConfig
import androidx.paging.PagingData
import androidx.paging.cachedIn
import androidx.paging.insertSeparators
import androidx.paging.map
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import nl.ltc.galerij.index.IndexDatabase
import java.time.ZoneId

class AllesViewModel(app: Application) : AndroidViewModel(app) {
    private val dao = IndexDatabase.van(app).dao()

    val rijen: Flow<PagingData<TijdlijnRij>> = Pager(
        config = PagingConfig(pageSize = 200),
        pagingSourceFactory = { dao.alles() },
    ).flow
        .map { pagina ->
            val zone = ZoneId.systemDefault()
            pagina
                .map { TijdlijnRij.Foto(it) }
                .insertSeparators<TijdlijnRij.Foto, TijdlijnRij> { voor, na ->
                    if (na == null) return@insertSeparators null
                    val sleutelNa = maandSleutel(na.item.momentUtc, zone)
                    if (voor == null || maandSleutel(voor.item.momentUtc, zone) != sleutelNa) {
                        TijdlijnRij.Kop(sleutelNa.first, sleutelNa.second)
                    } else {
                        null
                    }
                }
        }
        .cachedIn(viewModelScope)
}
