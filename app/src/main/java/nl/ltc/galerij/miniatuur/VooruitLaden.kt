package nl.ltc.galerij.miniatuur

import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.platform.LocalContext
import coil3.SingletonImageLoader
import coil3.request.ImageRequest
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged

private const val VOORUIT = 24

/** Welke vakken alvast geladen worden: verder in de richting waarin gescrold wordt. */
fun vooruitTeLaden(eerste: Int, laatste: Int, omlaag: Boolean, aantal: Int): List<Int> =
    (if (omlaag) (laatste + 1)..(laatste + VOORUIT) else (eerste - 1) downTo (eerste - VOORUIT))
        .filter { it in 0 until aantal }

/** Zet de miniaturen net buiten beeld klaar in het geheugen. [miniatuurOp] geeft null voor koppen. */
@Composable
fun VooruitLaden(gridState: LazyGridState, aantal: Int, miniatuurOp: (Int) -> Miniatuur?) {
    val context = LocalContext.current
    val huidigAantal by rememberUpdatedState(aantal)
    val opvragen by rememberUpdatedState(miniatuurOp)
    LaunchedEffect(gridState, context) {
        val lader = SingletonImageLoader.get(context)
        var vorigeEerste = 0
        snapshotFlow {
            val zichtbaar = gridState.layoutInfo.visibleItemsInfo
            if (zichtbaar.isEmpty()) null else zichtbaar.first().index to zichtbaar.last().index
        }
            .distinctUntilChanged()
            // scrolt hij verder, dan stopt het laden van de vorige plek
            .collectLatest { bereik ->
                val (eerste, laatste) = bereik ?: return@collectLatest
                val omlaag = eerste >= vorigeEerste
                vorigeEerste = eerste
                for (index in vooruitTeLaden(eerste, laatste, omlaag, huidigAantal)) {
                    val miniatuur = opvragen(index) ?: continue
                    lader.execute(ImageRequest.Builder(context).data(miniatuur).size(MINIATUUR_PX).build())
                }
            }
    }
}
