package nl.ltc.galerij.ui.mappen

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.paging.LoadState
import androidx.paging.compose.collectAsLazyPagingItems
import androidx.paging.compose.itemContentType
import androidx.paging.compose.itemKey
import java.time.ZoneId
import nl.ltc.galerij.miniatuur.VooruitLaden
import nl.ltc.galerij.ui.alles.FOTO_KOLOMMEN
import nl.ltc.galerij.ui.alles.FOTO_RUIMTE
import nl.ltc.galerij.ui.alles.MaandKop
import nl.ltc.galerij.ui.alles.MetSchuifbalk
import nl.ltc.galerij.ui.alles.labelBijIndex
import nl.ltc.galerij.ui.alles.miniatuurOp
import nl.ltc.galerij.ui.alles.MiniatuurCel
import nl.ltc.galerij.ui.alles.Terugkeer
import nl.ltc.galerij.ui.alles.TijdlijnRij
import nl.ltc.galerij.ui.alles.rememberSchuifbaar
import nl.ltc.galerij.ui.alles.toonFoto
import nl.ltc.galerij.ui.Keuze
import nl.ltc.galerij.ui.theme.LtcKleuren

@Composable
fun MapScherm(
    pad: String,
    terugkeer: Terugkeer,
    onOpen: (pad: String, id: Long) -> Unit,
    keuze: Keuze = Keuze.LEEG,
    onKies: (id: Long) -> Unit = {},
    onBeginKeuze: (id: Long) -> Unit = {},
) {
    val viewModel: MapViewModel = viewModel()
    val rijen = viewModel.rijen.collectAsLazyPagingItems()

    // de laatste foto verwijderd
    if (rijen.itemCount == 0 && rijen.loadState.refresh is LoadState.NotLoading) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(text = "Deze map is leeg", color = LtcKleuren.neutraal)
        }
        return
    }

    val gridState = rememberLazyGridState()
    LaunchedEffect(terugkeer) { terugkeer.neem()?.let { gridState.toonFoto(rijen, it) } }
    VooruitLaden(gridState, rijen.itemCount) { index -> rijen.miniatuurOp(index) }

    val zone = remember { ZoneId.systemDefault() }
    MetSchuifbalk(rememberSchuifbaar(gridState), label = { rijen.labelBijIndex(it, zone) }) {
        LazyVerticalGrid(
            columns = GridCells.Fixed(FOTO_KOLOMMEN),
            state = gridState,
            horizontalArrangement = Arrangement.spacedBy(FOTO_RUIMTE),
            verticalArrangement = Arrangement.spacedBy(FOTO_RUIMTE),
            modifier = Modifier.fillMaxSize(),
        ) {
            items(
                count = rijen.itemCount,
                key = rijen.itemKey { rij ->
                    when (rij) {
                        is TijdlijnRij.Foto -> "f${rij.item.id}"
                        is TijdlijnRij.Kop -> "k${rij.jaar}-${rij.maand}-${rij.eersteFotoId}"
                    }
                },
                contentType = rijen.itemContentType { rij ->
                    when (rij) {
                        is TijdlijnRij.Kop -> "maandkop"
                        is TijdlijnRij.Foto -> "foto"
                    }
                },
                span = { index ->
                    if (rijen.peek(index) is TijdlijnRij.Kop) {
                        GridItemSpan(maxLineSpan)
                    } else {
                        GridItemSpan(1)
                    }
                },
            ) { index ->
                when (val rij = rijen[index]) {
                    is TijdlijnRij.Kop -> MaandKop(rij.jaar, rij.maand)
                    is TijdlijnRij.Foto -> {
                        val id = rij.item.id
                        val gekozen = id in keuze
                        val actief = keuze.actief
                        val onFotoClick = remember(pad, id, actief, onOpen, onKies) {
                            { if (actief) onKies(id) else onOpen(pad, id) }
                        }
                        val onFotoLangKlik = remember(id, onBeginKeuze) { { onBeginKeuze(id) } }
                        MiniatuurCel(
                            item = rij.item,
                            onClick = onFotoClick,
                            gekozen = gekozen,
                            onLangKlik = onFotoLangKlik,
                        )
                    }
                    null -> {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(1f)
                                .background(LtcKleuren.vlak2),
                        )
                    }
                }
            }
        }
    }
}
