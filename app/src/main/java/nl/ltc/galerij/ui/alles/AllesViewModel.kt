package nl.ltc.galerij.ui.alles

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.paging.Pager
import androidx.paging.PagingConfig
import androidx.paging.PagingData
import androidx.paging.cachedIn
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import nl.ltc.galerij.index.IndexDatabase

class AllesViewModel(app: Application) : AndroidViewModel(app) {
    private val dao = IndexDatabase.van(app).dao()

    val rijen: Flow<PagingData<TijdlijnRij>> = Pager(
        config = PagingConfig(pageSize = 200),
        pagingSourceFactory = { dao.alles() },
    ).flow
        .map { it.metMaandKoppen() }
        .cachedIn(viewModelScope)
}
