package nl.ltc.galerij.ui.mappen

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.paging.Pager
import androidx.paging.PagingConfig
import androidx.paging.PagingData
import androidx.paging.cachedIn
import kotlinx.coroutines.flow.Flow
import nl.ltc.galerij.index.IndexDatabase
import nl.ltc.galerij.index.MediaItem

class MapViewModel(
    app: Application,
    savedStateHandle: SavedStateHandle,
) : AndroidViewModel(app) {
    private val dao = IndexDatabase.van(app).dao()

    val pad: String = savedStateHandle.get<String>("pad") ?: ""

    val fotos: Flow<PagingData<MediaItem>> = Pager(
        config = PagingConfig(pageSize = 200),
        pagingSourceFactory = { dao.inMap(pad) },
    ).flow.cachedIn(viewModelScope)
}
