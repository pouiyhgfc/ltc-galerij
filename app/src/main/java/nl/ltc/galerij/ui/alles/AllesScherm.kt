package nl.ltc.galerij.ui.alles

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.paging.LoadState
import androidx.paging.compose.LazyPagingItems
import androidx.paging.compose.collectAsLazyPagingItems
import androidx.paging.compose.itemContentType
import androidx.paging.compose.itemKey
import nl.ltc.galerij.index.Indexeerder
import nl.ltc.galerij.index.opnameZone
import nl.ltc.galerij.miniatuur.Miniatuur
import nl.ltc.galerij.miniatuur.VooruitLaden
import nl.ltc.galerij.ui.Keuze
import nl.ltc.galerij.ui.theme.LtcKleuren
import java.time.ZoneId

/** foto's naast elkaar in Alles, een map en Structuur */
const val FOTO_KOLOMMEN = 3
val FOTO_RUIMTE = 3.dp

@Composable
fun AllesScherm(
    terugkeer: Terugkeer,
    onOpen: (id: Long) -> Unit,
    keuze: Keuze = Keuze.LEEG,
    onKies: (id: Long) -> Unit = {},
    onBeginKeuze: (id: Long) -> Unit = {},
) {
    val viewModel: AllesViewModel = viewModel()
    val items = viewModel.rijen.collectAsLazyPagingItems()
    val gridState = rememberLazyGridState()
    val zone = remember { ZoneId.systemDefault() }

    if (items.itemCount == 0 && items.loadState.refresh is LoadState.NotLoading) {
        val indexeerder = Indexeerder.van(LocalContext.current)
        val bezig by indexeerder.bezig.collectAsState()
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = if (bezig || !indexeerder.ooitIngelezen) "Foto's laden…" else "Nog geen foto's gevonden",
                color = LtcKleuren.neutraal,
            )
        }
        return
    }

    LaunchedEffect(terugkeer) { terugkeer.neem()?.let { gridState.toonFoto(items, it) } }
    VooruitLaden(gridState, items.itemCount) { index -> items.miniatuurOp(index) }

    MetSchuifbalk(rememberSchuifbaar(gridState), label = { items.labelBijIndex(it, zone) }) {
        LazyVerticalGrid(
            columns = GridCells.Fixed(FOTO_KOLOMMEN),
            state = gridState,
            horizontalArrangement = Arrangement.spacedBy(FOTO_RUIMTE),
            verticalArrangement = Arrangement.spacedBy(FOTO_RUIMTE),
            modifier = Modifier.fillMaxSize(),
        ) {
            items(
                count = items.itemCount,
                key = items.itemKey { rij ->
                    when (rij) {
                        is TijdlijnRij.Foto -> "f${rij.item.id}"
                        is TijdlijnRij.Kop -> "k${rij.jaar}-${rij.maand}-${rij.eersteFotoId}"
                    }
                },
                contentType = items.itemContentType { rij ->
                    when (rij) {
                        is TijdlijnRij.Kop -> "kop"
                        is TijdlijnRij.Foto -> "foto"
                    }
                },
                span = { index ->
                    if (items.peek(index) is TijdlijnRij.Kop) {
                        GridItemSpan(maxLineSpan)
                    } else {
                        GridItemSpan(1)
                    }
                },
            ) { index ->
                when (val rij = items[index]) {
                    is TijdlijnRij.Kop -> MaandKop(rij.jaar, rij.maand)
                    is TijdlijnRij.Foto -> {
                        val id = rij.item.id
                        val gekozen = id in keuze
                        val actief = keuze.actief
                        val onFotoClick = remember(id, actief, onOpen, onKies) {
                            { if (actief) onKies(id) else onOpen(id) }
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

        if (items.itemCount > 0) {
            BovenMaandBalk(
                items = items,
                gridState = gridState,
                zone = zone,
                modifier = Modifier.align(Alignment.TopCenter),
            )
        }
    }
}

/** De miniatuur op deze plek, of null bij een kop of als de rij nog niet geladen is. */
fun LazyPagingItems<TijdlijnRij>.miniatuurOp(index: Int): Miniatuur? =
    if (index < itemCount) (peek(index) as? TijdlijnRij.Foto)?.let { Miniatuur(it.item) } else null

@Composable
private fun BovenMaandBalk(
    items: LazyPagingItems<TijdlijnRij>,
    gridState: LazyGridState,
    zone: ZoneId,
    modifier: Modifier = Modifier,
) {
    var laatsteBovenLabel by remember { mutableStateOf("") }
    val bovenGevonden by remember(items, gridState, zone) {
        derivedStateOf {
            if (items.itemCount > 0) {
                items.labelBijIndex(gridState.firstVisibleItemIndex, zone)
            } else {
                null
            }
        }
    }
    bovenGevonden?.let { laatsteBovenLabel = it }

    val toonStickyKop by remember(items, gridState) {
        derivedStateOf {
            val aantal = items.itemCount
            val eerste = gridState.firstVisibleItemIndex
            aantal > 0 && eerste > 0 && items.peek(eerste) !is TijdlijnRij.Kop
        }
    }
    if (toonStickyKop && laatsteBovenLabel.isNotEmpty()) {
        Text(
            text = maandOpgemaakt(laatsteBovenLabel),
            style = MaterialTheme.typography.titleLarge,
            color = LtcKleuren.tekst,
            modifier = modifier
                .fillMaxWidth()
                .background(LtcKleuren.vlak0)
                .padding(start = 18.dp, end = 18.dp, top = 4.dp, bottom = 10.dp),
        )
    }
}

@Composable
fun MaandKop(jaar: Int, maand: Int) {
    Text(
        text = maandOpgemaakt(maandKopTekst(jaar, maand)),
        style = MaterialTheme.typography.titleLarge,
        color = LtcKleuren.tekst,
        modifier = Modifier
            .fillMaxWidth()
            .background(LtcKleuren.vlak0)
            .padding(start = 18.dp, end = 18.dp, top = 20.dp, bottom = 10.dp),
    )
}

/** "december 2026" met het jaar in grijs. */
private fun maandOpgemaakt(tekst: String): AnnotatedString = buildAnnotatedString {
    append(tekst.substringBeforeLast(' '))
    if (' ' in tekst) {
        append(' ')
        withStyle(SpanStyle(color = LtcKleuren.neutraal, fontWeight = FontWeight.Medium)) {
            append(tekst.substringAfterLast(' '))
        }
    }
}

/** De maand bij deze rij, of null als daar nog niets geladen is. */
fun LazyPagingItems<TijdlijnRij>.labelBijIndex(doelIndex: Int, zone: ZoneId): String? {
    val aantal = itemCount
    if (aantal <= 0) return null
    val begrensd = doelIndex.coerceIn(0, aantal - 1)
    for (afstand in 0..8) {
        val vooruit = begrensd + afstand
        if (vooruit < aantal) {
            labelVanRij(peek(vooruit), zone)?.let { return it }
        }
        if (afstand > 0) {
            val achteruit = begrensd - afstand
            if (achteruit >= 0) {
                labelVanRij(peek(achteruit), zone)?.let { return it }
            }
        }
    }
    return null
}

private fun labelVanRij(rij: TijdlijnRij?, zone: ZoneId): String? = when (rij) {
    is TijdlijnRij.Kop -> maandKopTekst(rij.jaar, rij.maand)
    is TijdlijnRij.Foto -> {
        val (jaar, maand) = maandSleutel(rij.item.momentUtc, rij.item.opnameZone(zone))
        maandKopTekst(jaar, maand)
    }
    null -> null
}
