package nl.ltc.galerij.ui.structuur

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.paging.compose.collectAsLazyPagingItems
import androidx.paging.compose.itemContentType
import androidx.paging.compose.itemKey
import coil3.compose.AsyncImage
import nl.ltc.galerij.mappen.Knoop
import nl.ltc.galerij.regels.Verbergregel
import nl.ltc.galerij.ui.alles.MaandKop
import nl.ltc.galerij.ui.alles.MiniatuurCel
import nl.ltc.galerij.ui.alles.TijdlijnRij
import nl.ltc.galerij.ui.theme.LtcKleuren

@Composable
fun StructuurScherm(
    pad: String,
    onMap: (String) -> Unit,
    onKruimel: (String) -> Unit,
    onOpen: (pad: String, id: Long) -> Unit,
) {
    val viewModel: StructuurViewModel = viewModel()
    val boom by viewModel.boom.collectAsState()
    val rijen = viewModel.rijen.collectAsLazyPagingItems()

    val huidigeBoom = boom ?: return

    if (!huidigeBoom.bestaat(Verbergregel.BIBLIOTHEEK)) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = "Nog geen Fotobibliotheek op deze telefoon — zet hem erop via de LTC-app.",
                color = LtcKleuren.neutraal,
                textAlign = TextAlign.Center,
            )
        }
        return
    }

    val kruimels = huidigeBoom.kruimels(pad, Verbergregel.BIBLIOTHEEK)
    val kinderen = huidigeBoom.kinderen(pad)

    LazyVerticalGrid(
        columns = GridCells.Fixed(4),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        item(
            key = "kruimels",
            contentType = "kruimels",
            span = { GridItemSpan(maxLineSpan) },
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .background(LtcKleuren.vlak0)
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 12.dp, vertical = 10.dp),
            ) {
                kruimels.forEachIndexed { index, (naam, kruimelPad) ->
                    val isLaatste = index == kruimels.lastIndex
                    if (index > 0) {
                        Text(
                            text = " › ",
                            style = MaterialTheme.typography.bodyMedium,
                            color = LtcKleuren.neutraal,
                        )
                    }
                    Text(
                        text = naam,
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (isLaatste) LtcKleuren.accent else LtcKleuren.tekst,
                        modifier = if (isLaatste) {
                            Modifier
                        } else {
                            Modifier.clickable { onKruimel(kruimelPad) }
                        },
                    )
                }
            }
        }

        items(
            items = kinderen,
            key = { "m${it.pad}" },
            contentType = { "map" },
            span = { GridItemSpan(2) },
        ) { knoop ->
            SubmapTegel(
                knoop = knoop,
                onClick = { onMap(knoop.pad) },
            )
        }

        if (kinderen.isNotEmpty() && rijen.itemCount > 0) {
            item(
                key = "scheiding",
                contentType = "scheiding",
                span = { GridItemSpan(maxLineSpan) },
            ) {
                Spacer(modifier = Modifier.height(6.dp))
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
                    MiniatuurCel(
                        item = rij.item,
                        onClick = { onOpen(pad, rij.item.id) },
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

@Composable
private fun SubmapTegel(
    knoop: Knoop,
    onClick: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(LtcKleuren.vlak1)
            .clickable(onClick = onClick),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .background(LtcKleuren.vlak2),
        ) {
            AsyncImage(
                model = knoop.omslag,
                contentDescription = knoop.naam,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
        ) {
            Text(
                text = knoop.naam,
                style = MaterialTheme.typography.bodyMedium,
                color = LtcKleuren.tekst,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = if (knoop.totaal == 1) "1 item" else "${knoop.totaal} items",
                style = MaterialTheme.typography.labelSmall,
                color = LtcKleuren.neutraal,
                maxLines = 1,
            )
        }
    }
}
