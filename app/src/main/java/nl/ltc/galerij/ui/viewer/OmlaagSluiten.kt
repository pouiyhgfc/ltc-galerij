package nl.ltc.galerij.ui.viewer

import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.abs

/** Een veeg omlaag: de foto volgt je vinger, en laat je ver of snel genoeg los, dan gaat hij dicht. */
@Stable
internal class OmlaagSluiten(private val scope: CoroutineScope) {
    private var plek by mutableStateOf(Offset.Zero)
    private var doorzicht by mutableFloatStateOf(1f)
    private var beweging: Job? = null

    /** 1 is stil, 0 is weg: voor de balken en knoppen */
    fun balkDoorzicht(ruimte: Float): Float = (1f - plek.y / ruimte).coerceIn(0f, 1f)

    fun modifier(aan: () -> Boolean, onSluit: () -> Unit): Modifier = Modifier
        .pointerInput(this) {
            awaitEachGesture {
                val eerste = awaitFirstDown(requireUnconsumed = false)
                var som = Offset.Zero
                var laatste = eerste
                do {
                    val gebeurtenis = awaitPointerEvent()
                    val vinger = gebeurtenis.changes.firstOrNull { it.id == eerste.id }
                    // twee vingers is inzoomen, en iemand anders kan de beweging al hebben
                    if (vinger == null || gebeurtenis.changes.size > 1 || vinger.isConsumed || vinger.changedToUpIgnoreConsumed()) {
                        return@awaitEachGesture
                    }
                    som += vinger.positionChange()
                    laatste = vinger
                } while (som.getDistance() < viewConfiguration.touchSlop)
                // opzij is bladeren
                if (!isRechtop(som)) return@awaitEachGesture
                // vanaf hier is het geen tik meer, dus de balken blijven zoals ze waren
                laatste.consume()
                if (som.y < 0f || !aan()) return@awaitEachGesture

                beweging?.cancel()
                val snelheid = VelocityTracker()
                som = Offset.Zero
                val losgelaten = drag(eerste.id) { vinger ->
                    som += vinger.positionChange()
                    snelheid.addPosition(vinger.uptimeMillis, vinger.position)
                    vinger.consume()
                    plek = Offset(som.x, som.y.coerceAtLeast(0f))
                }
                val vaart = snelheid.calculateVelocity().y
                if (losgelaten && gaatDicht(som.y, vaart, density)) sluit(size.height / 3f, onSluit) else terug()
            }
        }
        .graphicsLayer {
            translationX = plek.x
            translationY = plek.y
            val kleiner = 1f - 0.35f * (plek.y / size.height.coerceAtLeast(1f)).coerceIn(0f, 1f)
            scaleX = kleiner
            scaleY = kleiner
            alpha = doorzicht
        }

    private fun sluit(verder: Float, onSluit: () -> Unit) {
        val van = plek
        beweging = scope.launch {
            animate(0f, 1f, animationSpec = tween(130)) { deel, _ ->
                plek = van.copy(y = van.y + verder * deel)
                doorzicht = 1f - deel
            }
            onSluit()
        }
    }

    private fun terug() {
        val van = plek
        beweging = scope.launch {
            animate(1f, 0f, animationSpec = tween(180)) { deel, _ -> plek = van * deel }
        }
    }
}

/** Duidelijk omhoog of omlaag, dus niet schuin naar de volgende foto. */
internal fun isRechtop(som: Offset): Boolean = abs(som.y) > 1.5f * abs(som.x)

/** Ver genoeg, of een korte snelle veeg. Terugduwen voor het loslaten betekent: toch niet. */
internal fun gaatDicht(afstand: Float, vaart: Float, density: Float): Boolean =
    vaart > -200f * density && (afstand > 110f * density || (afstand > 24f * density && vaart > 700f * density))

@Composable
internal fun rememberOmlaagSluiten(): OmlaagSluiten {
    val scope = rememberCoroutineScope()
    return remember(scope) { OmlaagSluiten(scope) }
}
