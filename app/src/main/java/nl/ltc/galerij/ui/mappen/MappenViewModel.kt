package nl.ltc.galerij.ui.mappen

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import nl.ltc.galerij.index.IndexDatabase
import nl.ltc.galerij.index.MapInfo

class MappenViewModel(app: Application) : AndroidViewModel(app) {
    private val dao = IndexDatabase.van(app).dao()

    val mappen: StateFlow<List<MapInfo>?> = dao.mappen()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = null,
        )
}
