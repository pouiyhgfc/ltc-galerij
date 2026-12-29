package nl.ltc.galerij.ui.alles

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.paging.LoadState
import androidx.paging.compose.LazyPagingItems
import androidx.paging.compose.collectAsLazyPagingItems
import androidx.paging.compose.itemContentType
import androidx.paging.compose.itemKey
import kotlin.math.abs
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import nl.ltc.galerij.index.Indexeerder
import nl.ltc.galerij.index.opnameZone
import nl.ltc.galerij.miniatuur.Miniatuur
import nl.ltc.galerij.miniatuur.VooruitLaden
import nl.ltc.galerij.ui.theme.LtcKleuren
import java.time.ZoneId
import kotlin.math.roundToInt

/** foto's naast elkaar in Alles, een map en Structuur */
const val FOTO_KOLOMMEN = 3
val FOTO_RUIMTE = 3.dp

@Composable
fun AllesScherm(terugkeer: Terugkeer, onOpen: (id: Long) -> Unit) {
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

    val scope = rememberCoroutineScope()
    val sleep = remember { SleepStaat() }
    val aantal by rememberUpdatedState(items.itemCount)
    Box(
        modifier = Modifier
            .fillMaxSize()
            .sleepbaar(sleep) { fractie ->
                if (aantal > 0) scope.launch { gridState.scrollToItem((fractie * (aantal - 1)).roundToInt()) }
            },
    ) {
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
                        val onFotoClick = remember(rij.item.id, onOpen) { { onOpen(rij.item.id) } }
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

        if (items.itemCount > 0) {
            BovenMaandBalk(
                items = items,
                gridState = gridState,
                zone = zone,
                modifier = Modifier.align(Alignment.TopCenter),
            )
            SleepBalk(
                staat = sleep,
                items = items,
                gridState = gridState,
                zone = zone,
                modifier = Modifier.align(Alignment.CenterEnd),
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
                labelBijIndex(items, gridState.firstVisibleItemIndex, zone)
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

/** Waar de duim van de schuifbalk staat, en of je hem vasthebt. */
@Stable
private class SleepStaat {
    var zichtbaar by mutableStateOf(false)
    var sleept by mutableStateOf(false)
    var fractie by mutableFloatStateOf(0f)
    var trackBoven by mutableFloatStateOf(0f)
    var trackHoogte by mutableIntStateOf(0)
    var duimY by mutableIntStateOf(0)
}

/**
 * Alleen de duim zelf pakt een sleep op, en alleen als hij in beeld is. De rest van de rand hoort gewoon bij de foto's:
 * daar tik en scrol je zoals overal.
 */
private fun Modifier.sleepbaar(staat: SleepStaat, naar: (Float) -> Unit): Modifier = pointerInput(staat) {
    val breedte = 40.dp.toPx()
    val duim = DUIM_HOOGTE.toPx()
    val speling = 10.dp.toPx()
    awaitEachGesture {
        // eerder dan het raster, anders scrolt dat al
        val eerste = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        val boven = staat.trackBoven + staat.duimY
        val raakt = staat.zichtbaar && eerste.position.x > size.width - breedte && eerste.position.y in (boven - speling)..(boven + duim + speling)
        if (!raakt) return@awaitEachGesture
        val greep = eerste.position.y - boven
        try {
            while (true) {
                val vinger = awaitPointerEvent(PointerEventPass.Initial).changes.firstOrNull { it.id == eerste.id } ?: break
                if (!vinger.pressed) break
                if (!staat.sleept && abs(vinger.position.y - eerste.position.y) < viewConfiguration.touchSlop) continue
                staat.sleept = true
                vinger.consume()
                val ruimte = (staat.trackHoogte - duim).coerceAtLeast(1f)
                staat.fractie = ((vinger.position.y - greep - staat.trackBoven) / ruimte).coerceIn(0f, 1f)
                naar(staat.fractie)
            }
        } finally {
            staat.sleept = false
        }
    }
}

private val DUIM_HOOGTE = 52.dp
private const val DUIM_WEG_MS = 1_200L

@Composable
private fun SleepBalk(
    staat: SleepStaat,
    items: LazyPagingItems<TijdlijnRij>,
    gridState: LazyGridState,
    zone: ZoneId,
    modifier: Modifier = Modifier,
) {
    val duimHoogtePx = with(LocalDensity.current) { DUIM_HOOGTE.roundToPx() }
    var laatsteLabel by remember { mutableStateOf("") }

    // alleen tijdens het scrollen in beeld
    val beweegt = gridState.isScrollInProgress || staat.sleept
    LaunchedEffect(beweegt) {
        if (beweegt) {
            staat.zichtbaar = true
        } else {
            delay(DUIM_WEG_MS)
            staat.zichtbaar = false
        }
    }
    val doorzicht by animateFloatAsState(if (staat.zichtbaar) 1f else 0f, label = "schuifbalk")

    val scrollFractie by remember {
        derivedStateOf {
            val aantal = items.itemCount
            if (aantal <= 1) {
                0f
            } else {
                (gridState.firstVisibleItemIndex.toFloat() / (aantal - 1).toFloat()).coerceIn(0f, 1f)
            }
        }
    }
    val maxY = (staat.trackHoogte - duimHoogtePx).coerceAtLeast(0)
    val duimY = ((if (staat.sleept) staat.fractie else scrollFractie) * maxY).roundToInt().coerceIn(0, maxY)
    SideEffect { staat.duimY = duimY }

    val gevondenLabel by remember(items, gridState, zone) {
        derivedStateOf {
            labelBijIndex(
                items = items,
                doelIndex = if (staat.sleept && items.itemCount > 0) {
                    (staat.fractie * (items.itemCount - 1)).roundToInt().coerceIn(0, items.itemCount - 1)
                } else {
                    gridState.firstVisibleItemIndex
                },
                zone = zone,
            )
        }
    }
    gevondenLabel?.let { laatsteLabel = it }

    Box(
        modifier = modifier
            .fillMaxHeight()
            .padding(vertical = 8.dp)
            .onGloballyPositioned { plek ->
                staat.trackHoogte = plek.size.height
                staat.trackBoven = plek.positionInParent().y
            }
            .graphicsLayer { alpha = doorzicht },
    ) {
        if (staat.sleept && laatsteLabel.isNotEmpty()) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(end = 52.dp)
                    .offset { IntOffset(0, duimY) }
                    .background(LtcKleuren.vlak3, RoundedCornerShape(18.dp))
                    .padding(horizontal = 14.dp, vertical = 8.dp),
            ) {
                Text(
                    text = laatsteLabel,
                    style = MaterialTheme.typography.titleSmall,
                    color = LtcKleuren.tekst,
                )
            }
        }
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .offset { IntOffset(0, duimY) }
                .width(16.dp)
                .height(DUIM_HOOGTE),
        ) {
            Box(
                modifier = Modifier
                    .width(7.dp)
                    .height(DUIM_HOOGTE)
                    .background(LtcKleuren.vlak0.copy(alpha = 0.5f), RoundedCornerShape(4.dp))
                    .padding(1.dp)
                    .background(
                        color = if (staat.sleept) LtcKleuren.accent else LtcKleuren.tekst,
                        shape = RoundedCornerShape(3.dp),
                    ),
            )
        }
    }
}

private fun labelBijIndex(
    items: LazyPagingItems<TijdlijnRij>,
    doelIndex: Int,
    zone: ZoneId,
): String? {
    val aantal = items.itemCount
    if (aantal <= 0) return null
    val begrensd = doelIndex.coerceIn(0, aantal - 1)
    for (afstand in 0..8) {
        val vooruit = begrensd + afstand
        if (vooruit < aantal) {
            labelVanRij(items.peek(vooruit), zone)?.let { return it }
        }
        if (afstand > 0) {
            val achteruit = begrensd - afstand
            if (achteruit >= 0) {
                labelVanRij(items.peek(achteruit), zone)?.let { return it }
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
