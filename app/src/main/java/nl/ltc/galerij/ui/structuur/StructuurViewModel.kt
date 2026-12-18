package nl.ltc.galerij.ui.structuur

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.paging.Pager
import androidx.paging.PagingConfig
import androidx.paging.PagingData
import androidx.paging.cachedIn
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import nl.ltc.galerij.index.IndexDatabase
import nl.ltc.galerij.index.MediaItem
import nl.ltc.galerij.mappen.MappenBoom
import nl.ltc.galerij.regels.Verbergregel

class StructuurViewModel(
    app: Application,
    savedStateHandle: SavedStateHandle,
) : AndroidViewModel(app) {
    private val dao = IndexDatabase.van(app).dao()

    val pad: String = savedStateHandle.get<String>("pad") ?: Verbergregel.BIBLIOTHEEK

    val boom: StateFlow<MappenBoom?> = dao.mappen()
        .map { MappenBoom(it) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = null,
        )

    val fotos: Flow<PagingData<MediaItem>> = Pager(
        config = PagingConfig(pageSize = 200),
        pagingSourceFactory = { dao.inMap(pad) },
    ).flow.cachedIn(viewModelScope)
}
