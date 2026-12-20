package nl.ltc.galerij.ui.mappen

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.paging.compose.collectAsLazyPagingItems
import androidx.paging.compose.itemContentType
import androidx.paging.compose.itemKey
import nl.ltc.galerij.ui.alles.MaandKop
import nl.ltc.galerij.ui.alles.MiniatuurCel
import nl.ltc.galerij.ui.alles.TijdlijnRij
import nl.ltc.galerij.ui.theme.LtcKleuren

@Composable
fun MapScherm(
    pad: String,
    onOpen: (pad: String, id: Long) -> Unit,
) {
    val viewModel: MapViewModel = viewModel()
    val rijen = viewModel.rijen.collectAsLazyPagingItems()
    val mapNaam = remember(pad) { pad.substringAfterLast('/').ifEmpty { pad } }
    val subpad = remember(pad) { pad.removePrefix("/storage/emulated/0/") }

    LazyVerticalGrid(
        columns = GridCells.Fixed(4),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        item(
            key = "kop",
            contentType = "kop",
            span = { GridItemSpan(maxLineSpan) },
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(LtcKleuren.vlak0)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
            ) {
                Text(
                    text = mapNaam,
                    style = MaterialTheme.typography.titleSmall,
                    color = LtcKleuren.tekst,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = subpad,
                    style = MaterialTheme.typography.bodySmall,
                    color = LtcKleuren.neutraal,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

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
                    val onFotoClick = remember(pad, rij.item.id, onOpen) { { onOpen(pad, rij.item.id) } }
                    MiniatuurCel(
                        item = rij.item,
                        onClick = onFotoClick,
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
