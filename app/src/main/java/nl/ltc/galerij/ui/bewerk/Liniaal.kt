package nl.ltc.galerij.ui.bewerk

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import nl.ltc.galerij.ui.theme.LtcKleuren
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.roundToInt

/** Hoe een liniaal loopt: van -[max] tot [max] in stappen van [stap]. */
enum class Schaal(val max: Float, val stap: Float, val eenheid: Dp, val streep: Float, val streepGroot: Int) {
    KLEUR(max = 100f, stap = 1f, eenheid = 3.dp, streep = 5f, streepGroot = 5),
    HOEK(max = 45f, stap = 0.5f, eenheid = 7.dp, streep = 1.5f, streepGroot = 10),
}

/** Dichtstbijzijnde stap binnen het bereik, nooit -0. */
fun Schaal.rondAf(waarde: Float): Float {
    val afgerond = (waarde.coerceIn(-max, max) / stap).roundToInt() * stap
    return if (afgerond == 0f) 0f else afgerond
}

/**
 * Liniaal die je onder een vaste naald door schuift. Dubbeltikken zet hem op 0.
 * [onKlaar] komt na elke sleep en na dubbeltikken, zodat dat één stap in de geschiedenis is.
 */
@Composable
internal fun Liniaal(
    naam: String,
    waarde: Float,
    tekst: String,
    schaal: Schaal,
    actief: Boolean,
    onWaarde: (Float) -> Unit,
    onKlaar: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val pxPerEenheid = with(LocalDensity.current) { schaal.eenheid.toPx() }
    val trilling = LocalHapticFeedback.current
    val huidigeWaarde by rememberUpdatedState(waarde)
    val zet by rememberUpdatedState(onWaarde)
    val klaar by rememberUpdatedState(onKlaar)
    var ruw by remember { mutableFloatStateOf(0f) }

    fun schuif(nieuw: Float) {
        val afgerond = schaal.rondAf(nieuw)
        if (afgerond == huidigeWaarde) return
        // voelbaar tikje op het nulpunt
        if (afgerond == 0f || afgerond * huidigeWaarde < 0f) {
            trilling.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
        zet(afgerond)
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {
                contentDescription = naam
                stateDescription = tekst
                progressBarRangeInfo = ProgressBarRangeInfo(waarde, -schaal.max..schaal.max)
                setProgress { doel ->
                    if (!actief) return@setProgress false
                    zet(schaal.rondAf(doel))
                    klaar()
                    true
                }
            }
            .pointerInput(actief, schaal) {
                if (actief) {
                    detectTapGestures(
                        onDoubleTap = {
                            schuif(0f)
                            klaar()
                        },
                    )
                }
            }
            .draggable(
                state = rememberDraggableState { delta ->
                    ruw = (ruw - delta / pxPerEenheid).coerceIn(-schaal.max, schaal.max)
                    schuif(ruw)
                },
                orientation = Orientation.Horizontal,
                enabled = actief,
                onDragStarted = { ruw = huidigeWaarde },
                onDragStopped = { klaar() },
            ),
    ) {
        Text(
            text = tekst,
            style = MaterialTheme.typography.titleLarge.copy(fontFeatureSettings = "tnum"),
            color = if (waarde == 0f) LtcKleuren.neutraal else LtcKleuren.tekst,
        )
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp),
        ) {
            val midden = size.width / 2f
            val onder = size.height - 14.dp.toPx()
            val aantal = floor(schaal.max / schaal.streep).toInt()
            for (i in -aantal..aantal) {
                val plek = i * schaal.streep
                val x = midden + (plek - waarde) * pxPerEenheid
                if (x < 0f || x > size.width) continue
                val isNul = i == 0
                val isGroot = i % schaal.streepGroot == 0
                val gevuld = (plek > 0f && plek <= waarde) || (plek < 0f && plek >= waarde)
                val kleur = when {
                    gevuld -> LtcKleuren.accent
                    isNul -> LtcKleuren.tekst
                    isGroot -> LtcKleuren.neutraal
                    else -> LtcKleuren.neutraal.copy(alpha = 0.6f)
                }
                val hoogte = (if (isNul) 24 else if (isGroot) 18 else 11).dp.toPx()
                // naar de randen toe vervagen
                val rand = 1f - abs(x - midden) / midden
                drawLine(
                    color = kleur.copy(alpha = kleur.alpha * (rand * 2.2f).coerceIn(0f, 1f)),
                    start = Offset(x, onder - hoogte),
                    end = Offset(x, onder),
                    strokeWidth = 2.dp.toPx(),
                    cap = StrokeCap.Round,
                )
            }
            drawLine(
                color = LtcKleuren.accent,
                start = Offset(midden, onder - 30.dp.toPx()),
                end = Offset(midden, onder + 4.dp.toPx()),
                strokeWidth = 3.dp.toPx(),
                cap = StrokeCap.Round,
            )
        }
    }
}
