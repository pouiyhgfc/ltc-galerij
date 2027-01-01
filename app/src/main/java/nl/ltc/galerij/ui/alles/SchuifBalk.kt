package nl.ltc.galerij.ui.alles

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import nl.ltc.galerij.ui.theme.LtcKleuren
import kotlin.math.abs
import kotlin.math.roundToInt

private val DUIM_HOOGTE = 52.dp
private const val DUIM_WEG_MS = 1_200L

/** Past het bijna in één keer op het scherm, dan is een schuifbalk alleen maar in de weg. */
private const val KLEINSTE_LENGTE = 1.5f

/** Wat er van een lijst in beeld is, gerekend in items. Een half zichtbaar item telt voor een half. */
internal data class Zicht(val erboven: Float, val inBeeld: Float, val totaal: Int) {
    val langGenoeg: Boolean get() = inBeeld > 0f && totaal > inBeeld * KLEINSTE_LENGTE

    /** 0 is helemaal boven, 1 helemaal onder */
    val fractie: Float get() = if (totaal > inBeeld) (erboven / (totaal - inBeeld)).coerceIn(0f, 1f) else 0f

    /** Het item dat bovenaan hoort te staan; helemaal onderaan altijd het laatste, dan is het eind ook echt te halen. */
    fun itemBij(fractie: Float): Int = when {
        totaal <= 0 -> 0
        fractie >= 0.995f -> totaal - 1
        else -> (fractie * (totaal - inBeeld)).roundToInt().coerceIn(0, totaal - 1)
    }

    companion object {
        /** [plekken]: boven- en onderkant van elk item in beeld, van boven naar beneden; [eerste] is het nummer van het eerste. */
        fun van(eerste: Int, totaal: Int, hoogte: Int, plekken: Iterable<IntRange>): Zicht {
            var boven = eerste.toFloat()
            var beeld = 0f
            for (plek in plekken) {
                val lengte = (plek.last - plek.first).coerceAtLeast(1).toFloat()
                boven += (-plek.first).coerceIn(0, lengte.toInt()) / lengte
                beeld += (minOf(plek.last, hoogte) - maxOf(plek.first, 0)).coerceAtLeast(0) / lengte
            }
            return Zicht(boven, beeld, totaal)
        }
    }
}

/** Een raster of lijst waar de schuifbalk bij kan. */
@Stable
class Schuifbaar internal constructor(
    internal val beweegt: () -> Boolean,
    internal val zicht: () -> Zicht,
    internal val naar: suspend (Int) -> Unit,
)

@Composable
fun rememberSchuifbaar(staat: LazyGridState): Schuifbaar = remember(staat) {
    Schuifbaar(
        beweegt = { staat.isScrollInProgress },
        zicht = {
            val beeld = staat.layoutInfo
            val items = beeld.visibleItemsInfo
            Zicht.van(items.firstOrNull()?.index ?: 0, beeld.totalItemsCount, beeld.viewportEndOffset, items.map { it.offset.y..it.offset.y + it.size.height })
        },
        naar = { staat.scrollToItem(it) },
    )
}

@Composable
fun rememberSchuifbaar(staat: LazyListState): Schuifbaar = remember(staat) {
    Schuifbaar(
        beweegt = { staat.isScrollInProgress },
        zicht = {
            val beeld = staat.layoutInfo
            val items = beeld.visibleItemsInfo
            Zicht.van(items.firstOrNull()?.index ?: 0, beeld.totalItemsCount, beeld.viewportEndOffset, items.map { it.offset..it.offset + it.size })
        },
        naar = { staat.scrollToItem(it) },
    )
}

/** Waar de duim staat, en of je hem vasthebt. */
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
 * [inhoud] met rechts een schuifbalk, alleen in beeld tijdens het scrollen. [label]: wat er tijdens het slepen naast de
 * duim staat bij het item met dit nummer, leeg voor niets en null als het nog niet bekend is.
 */
@Composable
fun MetSchuifbalk(lijst: Schuifbaar, label: (Int) -> String?, inhoud: @Composable BoxScope.() -> Unit) {
    val scope = rememberCoroutineScope()
    val staat = remember { SleepStaat() }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .sleepbaar(staat) { fractie ->
                scope.launch { lijst.naar(lijst.zicht().itemBij(fractie)) }
            },
    ) {
        inhoud()
        Duim(staat, lijst, label, Modifier.align(Alignment.CenterEnd))
    }
}

/**
 * Alleen de duim zelf pakt een sleep op, en alleen als hij in beeld is. De rest van de rand hoort gewoon bij de foto's:
 * daar tik en scrol je zoals overal.
 */
private fun Modifier.sleepbaar(staat: SleepStaat, naar: (Float) -> Unit): Modifier = pointerInput(staat, naar) {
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

@Composable
private fun Duim(staat: SleepStaat, lijst: Schuifbaar, label: (Int) -> String?, modifier: Modifier) {
    val duimHoogtePx = with(LocalDensity.current) { DUIM_HOOGTE.roundToPx() }
    val actueelLabel by rememberUpdatedState(label)
    var laatsteLabel by remember { mutableStateOf("") }

    val langGenoeg by remember(lijst) { derivedStateOf { lijst.zicht().langGenoeg } }
    val beweegt = langGenoeg && (lijst.beweegt() || staat.sleept)
    LaunchedEffect(beweegt) {
        if (beweegt) {
            staat.zichtbaar = true
        } else {
            delay(DUIM_WEG_MS)
            staat.zichtbaar = false
        }
    }
    val doorzicht by animateFloatAsState(if (staat.zichtbaar) 1f else 0f, label = "schuifbalk")

    val maxY = (staat.trackHoogte - duimHoogtePx).coerceAtLeast(0)
    val duimY by remember(lijst, maxY) {
        derivedStateOf { ((if (staat.sleept) staat.fractie else lijst.zicht().fractie) * maxY).roundToInt().coerceIn(0, maxY) }
    }
    SideEffect { staat.duimY = duimY }

    val gevonden by remember(lijst) {
        derivedStateOf { if (staat.sleept) actueelLabel(lijst.zicht().itemBij(staat.fractie)) else null }
    }
    gevonden?.let { laatsteLabel = it }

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
