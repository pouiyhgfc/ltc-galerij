package nl.ltc.galerij.ui.structuur

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.paging.compose.collectAsLazyPagingItems
import androidx.paging.compose.itemContentType
import androidx.paging.compose.itemKey
import java.time.ZoneId
import nl.ltc.galerij.regels.Verbergregel
import nl.ltc.galerij.ui.alles.FOTO_KOLOMMEN
import nl.ltc.galerij.ui.alles.FOTO_RUIMTE
import nl.ltc.galerij.ui.alles.MaandKop
import nl.ltc.galerij.ui.alles.MetSchuifbalk
import nl.ltc.galerij.ui.alles.MiniatuurCel
import nl.ltc.galerij.ui.alles.Terugkeer
import nl.ltc.galerij.ui.alles.TijdlijnRij
import nl.ltc.galerij.ui.alles.labelBijIndex
import nl.ltc.galerij.ui.alles.rememberSchuifbaar
import nl.ltc.galerij.ui.alles.toonFoto
import nl.ltc.galerij.ui.mappen.MapTegel
import nl.ltc.galerij.ui.mappen.formatteerAantal
import nl.ltc.galerij.ui.Keuze
import nl.ltc.galerij.ui.theme.LtcKleuren

@Composable
fun StructuurScherm(
    pad: String,
    terugkeer: Terugkeer,
    onMap: (String) -> Unit,
    onKruimel: (String) -> Unit,
    onOpen: (pad: String, id: Long) -> Unit,
    keuze: Keuze = Keuze.LEEG,
    onKies: (id: Long) -> Unit = {},
    onBeginKeuze: (id: Long) -> Unit = {},
) {
    val viewModel: StructuurViewModel = viewModel()
    val boom by viewModel.boom.collectAsState()
    val rijen = viewModel.rijen.collectAsLazyPagingItems()

    val huidigeBoom = boom ?: return

    // het beginscherm heeft altijd het pad van de Fotobibliotheek, ook als die er niet is
    val wortel = huidigeBoom.wortel()
    val hier = if (pad == Verbergregel.BIBLIOTHEEK) wortel else pad

    if (!huidigeBoom.bestaat(wortel)) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = "Nog geen foto's gevonden.",
                color = LtcKleuren.neutraal,
                textAlign = TextAlign.Center,
            )
        }
        return
    }

    val kruimels = huidigeBoom.kruimels(hier, wortel)
    val kinderen = huidigeBoom.kinderen(hier)

    val gridState = rememberLazyGridState()
    // de kruimels, de mappen en de scheiding staan boven de foto's
    val eerder = if (kinderen.isEmpty()) 1 else kinderen.size + 2
    LaunchedEffect(terugkeer) { terugkeer.neem()?.let { gridState.toonFoto(rijen, it, eerder) } }
    val zone = remember { ZoneId.systemDefault() }
    MetSchuifbalk(rememberSchuifbaar(gridState), label = { if (it < eerder) "" else rijen.labelBijIndex(it - eerder, zone) }) {
        LazyVerticalGrid(
            columns = GridCells.Fixed(FOTO_KOLOMMEN * 2),
            state = gridState,
            horizontalArrangement = Arrangement.spacedBy(FOTO_RUIMTE),
            verticalArrangement = Arrangement.spacedBy(FOTO_RUIMTE),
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
                        .padding(start = 18.dp, end = 18.dp, top = 2.dp, bottom = 12.dp),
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
                                Modifier.clickable { onKruimel(if (kruimelPad == wortel) Verbergregel.BIBLIOTHEEK else kruimelPad) }
                            },
                        )
                    }
                }
            }

            itemsIndexed(
                items = kinderen,
                key = { _, knoop -> "m${knoop.pad}" },
                contentType = { _, _ -> "map" },
                span = { _, _ -> GridItemSpan(FOTO_KOLOMMEN) },
            ) { index, knoop ->
                // de foto's lopen tot de rand, de tegels niet
                val isLinks = index % 2 == 0
                MapTegel(
                    omslag = knoop.omslag,
                    naam = knoop.naam,
                    onderregel = formatteerAantal(knoop.totaal),
                    onClick = { onMap(knoop.pad) },
                    modifier = Modifier.padding(
                        start = if (isLinks) 16.dp else 4.dp,
                        end = if (isLinks) 4.dp else 16.dp,
                        bottom = 10.dp,
                    ),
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
                        GridItemSpan(2)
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
