package nl.ltc.galerij.ui.viewer

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.media3.common.C
import androidx.media3.common.Player
import kotlinx.coroutines.delay
import nl.ltc.galerij.R
import nl.ltc.galerij.ui.alles.formatteerDuur
import nl.ltc.galerij.ui.theme.LtcKleuren

/** Deel van de video dat al gespeeld is, 0..1. */
internal fun voortgang(positieMs: Long, duurMs: Long): Float =
    if (duurMs <= 0) 0f else (positieMs.toFloat() / duurMs).coerceIn(0f, 1f)

internal fun naarPositieMs(fractie: Float, duurMs: Long): Long =
    (fractie.coerceIn(0f, 1f) * duurMs).toLong()

/**
 * Bediening onderin: afspelen/pauze, verstreken tijd, schuifbalk om te spoelen, totale duur.
 * [reserveDuurMs] (uit de index) geldt zolang de speler de duur nog niet kent.
 */
@Composable
internal fun VideoBalk(
    player: Player,
    speeltAf: Boolean,
    reserveDuurMs: Long?,
    onAfspelenPauze: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var positieMs by remember { mutableLongStateOf(0L) }
    var duurMs by remember { mutableLongStateOf(reserveDuurMs ?: 0L) }
    var slepen by remember { mutableStateOf(false) }
    var sleepFractie by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(player) {
        while (true) {
            if (!slepen) positieMs = player.currentPosition.coerceAtLeast(0L)
            val bekend = player.duration
            if (bekend != C.TIME_UNSET && bekend > 0) duurMs = bekend
            delay(200)
        }
    }

    val fractie = if (slepen) sleepFractie else voortgang(positieMs, duurMs)
    val getoondeMs = if (slepen) naarPositieMs(sleepFractie, duurMs) else positieMs

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .background(LtcKleuren.vlak0.copy(alpha = 0.6f))
            // tikken op de balk zelf mag de video niet pauzeren
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}
            .navigationBarsPadding()
            .padding(horizontal = 4.dp, vertical = 4.dp),
    ) {
        IconButton(onClick = onAfspelenPauze) {
            Icon(
                painter = painterResource(if (speeltAf) R.drawable.ic_pauze else R.drawable.ic_afspelen),
                contentDescription = if (speeltAf) "Pauzeren" else "Afspelen",
                tint = LtcKleuren.tekst,
                modifier = Modifier.size(24.dp),
            )
        }
        Tijd(formatteerDuur(getoondeMs))
        Slider(
            value = fractie,
            onValueChange = {
                slepen = true
                sleepFractie = it
            },
            onValueChangeFinished = {
                val doel = naarPositieMs(sleepFractie, duurMs)
                player.seekTo(doel)
                positieMs = doel
                slepen = false
            },
            enabled = duurMs > 0,
            colors = SliderDefaults.colors(
                thumbColor = LtcKleuren.accent,
                activeTrackColor = LtcKleuren.accent,
                inactiveTrackColor = LtcKleuren.lijn,
            ),
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 8.dp),
        )
        Tijd(formatteerDuur(duurMs))
    }
}

@Composable
private fun Tijd(tekst: String) {
    Text(
        text = tekst,
        style = MaterialTheme.typography.labelMedium,
        color = LtcKleuren.tekst,
        textAlign = TextAlign.Center,
        modifier = Modifier.widthIn(min = 40.dp),
    )
}
