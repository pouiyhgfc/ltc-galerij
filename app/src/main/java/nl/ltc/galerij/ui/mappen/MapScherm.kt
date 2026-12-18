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
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.paging.compose.collectAsLazyPagingItems
import androidx.paging.compose.itemContentType
import androidx.paging.compose.itemKey
import nl.ltc.galerij.ui.alles.MiniatuurCel
import nl.ltc.galerij.ui.theme.LtcKleuren

@Composable
fun MapScherm(
    pad: String,
    onOpen: (pad: String, id: Long) -> Unit,
) {
    val viewModel: MapViewModel = viewModel()
    val fotos = viewModel.fotos.collectAsLazyPagingItems()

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
                    text = pad.substringAfterLast('/').ifEmpty { pad },
                    style = MaterialTheme.typography.titleSmall,
                    color = LtcKleuren.tekst,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = pad.removePrefix("/storage/emulated/0/"),
                    style = MaterialTheme.typography.bodySmall,
                    color = LtcKleuren.neutraal,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        items(
            count = fotos.itemCount,
            key = fotos.itemKey { "f${it.id}" },
            contentType = fotos.itemContentType { "foto" },
        ) { index ->
            val item = fotos[index]
            if (item != null) {
                MiniatuurCel(
                    item = item,
                    onClick = { onOpen(pad, item.id) },
                )
            } else {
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
