package nl.ltc.galerij.ui.alles

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.paging.LoadState
import androidx.paging.compose.LazyPagingItems
import androidx.paging.compose.collectAsLazyPagingItems
import androidx.paging.compose.itemContentType
import androidx.paging.compose.itemKey
import kotlinx.coroutines.launch
import nl.ltc.galerij.index.opnameZone
import nl.ltc.galerij.ui.theme.LtcKleuren
import java.time.ZoneId
import kotlin.math.roundToInt

@Composable
fun AllesScherm(onOpen: (id: Long) -> Unit) {
    val viewModel: AllesViewModel = viewModel()
    val items = viewModel.rijen.collectAsLazyPagingItems()
    val gridState = rememberLazyGridState()
    val zone = remember { ZoneId.systemDefault() }

    if (items.itemCount == 0 && items.loadState.refresh is LoadState.NotLoading) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = "Nog geen foto's gevonden",
                color = LtcKleuren.neutraal,
            )
        }
        return
    }

    Box(modifier = Modifier.fillMaxSize()) {
        LazyVerticalGrid(
            columns = GridCells.Fixed(4),
            state = gridState,
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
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
                items = items,
                gridState = gridState,
                zone = zone,
                modifier = Modifier.align(Alignment.CenterEnd),
            )
        }
    }
}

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
        Column(
            modifier = modifier
                .fillMaxWidth()
                .background(LtcKleuren.vlak1),
        ) {
            Text(
                text = laatsteBovenLabel,
                style = MaterialTheme.typography.labelLarge,
                color = LtcKleuren.accent,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 6.dp),
            )
            HorizontalDivider(color = LtcKleuren.lijn)
        }
    }
}

@Composable
fun MaandKop(jaar: Int, maand: Int) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(LtcKleuren.vlak0),
    ) {
        HorizontalDivider(color = LtcKleuren.lijn)
        Text(
            text = maandKopTekst(jaar, maand),
            style = MaterialTheme.typography.titleMedium,
            color = LtcKleuren.tekst,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
        )
    }
}

@Composable
private fun SleepBalk(
    items: LazyPagingItems<TijdlijnRij>,
    gridState: LazyGridState,
    zone: ZoneId,
    modifier: Modifier = Modifier,
) {
    val scope = rememberCoroutineScope()
    val actueelAantal by rememberUpdatedState(items.itemCount)
    val density = LocalDensity.current
    val duimHoogteDp = 52.dp
    val duimHoogtePx = with(density) { duimHoogteDp.roundToPx() }

    var trackHoogtePx by remember { mutableIntStateOf(0) }
    var sleept by remember { mutableStateOf(false) }
    var sleepFractie by remember { mutableFloatStateOf(0f) }
    var laatsteLabel by remember { mutableStateOf("") }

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

    val actieveFractie = if (sleept) sleepFractie else scrollFractie
    val maxY = (trackHoogtePx - duimHoogtePx).coerceAtLeast(0)
    val duimY = (actieveFractie * maxY).roundToInt().coerceIn(0, maxY)

    val gevondenLabel by remember(items, gridState, zone) {
        derivedStateOf {
            labelBijIndex(
                items = items,
                doelIndex = if (sleept && items.itemCount > 0) {
                    (sleepFractie * (items.itemCount - 1)).roundToInt().coerceIn(0, items.itemCount - 1)
                } else {
                    gridState.firstVisibleItemIndex
                },
                zone = zone,
            )
        }
    }
    gevondenLabel?.let { laatsteLabel = it }

    fun verwerkSleep(yPositie: Float) {
        val beschikbaar = (trackHoogtePx - duimHoogtePx).coerceAtLeast(1).toFloat()
        val fractie = ((yPositie - duimHoogtePx / 2f) / beschikbaar).coerceIn(0f, 1f)
        sleepFractie = fractie
        val totaal = actueelAantal
        if (totaal > 0) {
            val doel = (fractie * (totaal - 1)).roundToInt().coerceIn(0, totaal - 1)
            scope.launch {
                gridState.scrollToItem(doel)
            }
        }
    }

    val greepVorm = remember { RoundedCornerShape(topStart = 12.dp, bottomStart = 12.dp) }

    Box(
        modifier = modifier
            .fillMaxHeight()
            .padding(vertical = 8.dp),
    ) {
        if (sleept && laatsteLabel.isNotEmpty()) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(end = 52.dp)
                    .offset { IntOffset(0, duimY) }
                    .background(LtcKleuren.vlak3, RoundedCornerShape(8.dp))
                    .border(1.dp, LtcKleuren.accent, RoundedCornerShape(8.dp))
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
            modifier = Modifier
                .align(Alignment.TopEnd)
                .fillMaxHeight()
                .width(44.dp)
                .systemGestureExclusion()
                .onSizeChanged { trackHoogtePx = it.height }
                .pointerInput(duimHoogtePx) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        sleept = true
                        try {
                            verwerkSleep(down.position.y)
                            down.consume()
                            drag(down.id) { change ->
                                verwerkSleep(change.position.y)
                                change.consume()
                            }
                        } finally {
                            sleept = false
                        }
                    }
                },
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .offset { IntOffset(0, duimY) }
                    .width(22.dp)
                    .height(duimHoogteDp)
                    .background(
                        color = if (sleept) LtcKleuren.accent else LtcKleuren.vlak3,
                        shape = greepVorm,
                    )
                    .border(
                        width = 1.dp,
                        color = if (sleept) LtcKleuren.accent else LtcKleuren.lijn,
                        shape = greepVorm,
                    ),
            ) {
                Box(
                    modifier = Modifier
                        .width(3.dp)
                        .height(20.dp)
                        .background(
                            color = if (sleept) LtcKleuren.vlak0 else LtcKleuren.accent,
                            shape = RoundedCornerShape(2.dp),
                        ),
                )
            }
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
