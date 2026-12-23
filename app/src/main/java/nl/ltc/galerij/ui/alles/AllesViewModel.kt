package nl.ltc.galerij.ui.alles

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.paging.Pager
import androidx.paging.PagingConfig
import androidx.paging.PagingData
import androidx.paging.cachedIn
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import nl.ltc.galerij.index.IndexDatabase
import nl.ltc.galerij.regels.Voorkeuren

class AllesViewModel(app: Application) : AndroidViewModel(app) {
    private val dao = IndexDatabase.van(app).dao()

    @OptIn(ExperimentalCoroutinesApi::class)
    val rijen: Flow<PagingData<TijdlijnRij>> = Voorkeuren.van(app).appsInAlles
        .flatMapLatest { metApps ->
            Pager(
                config = PagingConfig(pageSize = 200),
                pagingSourceFactory = { dao.alles(metApps) },
            ).flow
        }
        .map { it.metMaandKoppen() }
        .cachedIn(viewModelScope)
}
