package nl.ltc.galerij.ui.bewerk

import android.graphics.Bitmap
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import androidx.annotation.OptIn
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.RenderEffect
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.compose.ContentFrame
import androidx.media3.ui.compose.SURFACE_TYPE_TEXTURE_VIEW
import nl.ltc.galerij.R
import nl.ltc.galerij.bewerk.Bewerking
import nl.ltc.galerij.bewerk.eind
import nl.ltc.galerij.bewerk.heeftKleur
import nl.ltc.galerij.bewerk.heeftToon
import nl.ltc.galerij.bewerk.kleurMatrix
import nl.ltc.galerij.bewerk.vormMaat
import nl.ltc.galerij.bewerk.zoomVoorHoek
import nl.ltc.galerij.index.MediaItem
import nl.ltc.galerij.index.uri
import nl.ltc.galerij.ui.theme.LtcKleuren
import nl.ltc.galerij.ui.viewer.SchermAan
<<<<<<< HEAD
=======
import nl.ltc.galerij.ui.viewer.foutTekst
>>>>>>> fix/eerste-keer
import nl.ltc.galerij.ui.viewer.maakSpeler
import kotlin.math.min
import androidx.media3.common.MediaItem as ExoMediaItem

/** Een speler met [item] erin, of null bij een foto. */
@Composable
internal fun rememberVideoSpeler(item: MediaItem?): ExoPlayer? {
    val context = LocalContext.current
    var positie by rememberSaveable { mutableStateOf(0L) }
    val speler = remember(item?.id) {
        item?.let {
            maakSpeler(context).apply {
                setMediaItem(ExoMediaItem.fromUri(it.uri), positie)
                prepare()
            }
        }
    }
    DisposableEffect(speler) {
        onDispose { speler?.release() }
    }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) {
        if (speler != null) {
            positie = speler.currentPosition
            speler.pause()
        }
    }
    return speler
}

/** De video zoals hij bewaard wordt. Tikken is afspelen of pauze, vasthouden toont het origineel. */
@OptIn(UnstableApi::class)
@Composable
internal fun VideoVlak(
    speler: ExoPlayer?,
    stilBeeld: Bitmap?,
    bewerking: Bewerking,
    duurMs: Long,
    actief: Boolean,
    bezig: Boolean,
    fout: String?,
    onPositie: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    var speeltAf by remember { mutableStateOf(false) }
    var toonOrigineel by remember { mutableStateOf(false) }
<<<<<<< HEAD
=======
    var speelFout by remember { mutableStateOf<String?>(null) }
>>>>>>> fix/eerste-keer
    val knip by rememberUpdatedState(bewerking.knip)
    val meldPositie by rememberUpdatedState(onPositie)

    fun speelOfPauze() {
        val s = speler ?: return
        if (s.isPlaying) {
            s.pause()
        } else {
            // buiten het gekozen stuk, of aan het eind: vooraan beginnen
            if (s.currentPosition < knip.beginMs || s.currentPosition >= knip.eind(duurMs) - 100) s.seekTo(knip.beginMs)
            s.play()
        }
    }

    LaunchedEffect(speler, bewerking.knip.geluid) { speler?.volume = if (bewerking.knip.geluid) 1f else 0f }
    LaunchedEffect(speler) {
        val s = speler ?: return@LaunchedEffect
        while (true) {
            withFrameMillis { }
            speeltAf = s.isPlaying
<<<<<<< HEAD
=======
            speelFout = s.foutTekst()
>>>>>>> fix/eerste-keer
            meldPositie(s.currentPosition)
            val voorbij = s.isPlaying && knip.eindMs >= 0 && s.currentPosition >= knip.eindMs
            // het gekozen stuk blijft rondgaan
            if (voorbij || s.playbackState == Player.STATE_ENDED) s.seekTo(knip.beginMs)
        }
    }
    SchermAan(speeltAf)

    BoxWithConstraints(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .background(LtcKleuren.vlak0)
            .pointerInput(actief, speler) {
                if (!actief) return@pointerInput
                detectTapGestures(
                    onPress = {
                        tryAwaitRelease()
                        toonOrigineel = false
                    },
                    onLongPress = { toonOrigineel = true },
                    onTap = { speelOfPauze() },
                )
            }
            .padding(8.dp),
    ) {
        if (bezig) {
            CircularProgressIndicator(color = LtcKleuren.accent)
        } else if (fout != null) {
            Text(text = fout, style = MaterialTheme.typography.bodyMedium, color = LtcKleuren.neutraal)
        } else if (speler != null && stilBeeld != null) {
            val getoond = if (toonOrigineel) Bewerking() else bewerking
            val bronB = stilBeeld.width
            val bronH = stilBeeld.height
            val (uitB, uitH) = getoond.vormMaat(bronB, bronH)
            val schaal = min(constraints.maxWidth / uitB, constraints.maxHeight / uitH)
            val effect = remember(getoond.licht, getoond.contrast, getoond.kleur, getoond.warmte, getoond.schaduw, getoond.hooglicht) {
                kleurEffect(getoond)
            }
            with(LocalDensity.current) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size((uitB * schaal).toDp(), (uitH * schaal).toDp())
                        .clipToBounds()
                        .graphicsLayer { renderEffect = effect },
                ) {
                    val laag = Modifier
                        .requiredSize((bronB * schaal).toDp(), (bronH * schaal).toDp())
                        .graphicsLayer { zetVorm(getoond, bronB, bronH, schaal) }
                    ContentFrame(
                        player = speler,
                        surfaceType = SURFACE_TYPE_TEXTURE_VIEW,
                        contentScale = ContentScale.FillBounds,
                        shutter = {
                            Image(
                                bitmap = remember(stilBeeld) { stilBeeld.asImageBitmap() },
                                contentDescription = null,
                                contentScale = ContentScale.FillBounds,
                                modifier = laag,
                            )
                        },
                        modifier = laag,
                    )
                }
            }
<<<<<<< HEAD
            if (toonOrigineel) {
=======
            val nietTeSpelen = speelFout
            if (nietTeSpelen != null) {
                Melding(nietTeSpelen, Modifier.align(Alignment.Center))
            } else if (toonOrigineel) {
>>>>>>> fix/eerste-keer
                Melding("Origineel", Modifier.align(Alignment.TopCenter))
            } else if (!speeltAf && actief) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(56.dp)
                        .background(LtcKleuren.vlak0.copy(alpha = 0.65f), CircleShape),
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_afspelen),
                        contentDescription = "Afspelen",
                        tint = LtcKleuren.tekst,
                        modifier = Modifier.size(32.dp),
                    )
                }
            }
        }
    }
}

/** Zelfde vorm als vormMatrix, maar dan om het midden van het beeld. */
private fun androidx.compose.ui.graphics.GraphicsLayerScope.zetVorm(b: Bewerking, bronB: Int, bronH: Int, schaal: Float) {
    val gekanteld = b.kwartslagen % 2 != 0
    val gedraaidB = if (gekanteld) bronH else bronB
    val gedraaidH = if (gekanteld) bronB else bronH
    val zoom = zoomVoorHoek(gedraaidB, gedraaidH, b.hoek)
    // eerst schalen, dan draaien: na spiegelen draait een kwartslag dus de andere kant op
    scaleX = if (b.gespiegeld) -zoom else zoom
    scaleY = zoom
    rotationZ = b.hoek + (if (b.gespiegeld) -90f else 90f) * b.kwartslagen
    translationX = (0.5f - (b.uitsnede.links + b.uitsnede.rechts) / 2f) * gedraaidB * schaal
    translationY = (0.5f - (b.uitsnede.boven + b.uitsnede.onder) / 2f) * gedraaidH * schaal
}

private fun kleurEffect(b: Bewerking): RenderEffect? {
    val kleur = if (b.heeftKleur) {
        android.graphics.RenderEffect.createColorFilterEffect(ColorMatrixColorFilter(ColorMatrix(b.kleurMatrix())))
    } else {
        null
    }
    val toon = if (b.heeftToon) maakToonEffect(b) else null
    return when {
        kleur != null && toon != null -> android.graphics.RenderEffect.createChainEffect(toon, kleur)
        else -> toon ?: kleur
    }?.asComposeRenderEffect()
}
