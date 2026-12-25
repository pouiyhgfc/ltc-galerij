package nl.ltc.galerij.ui.viewer

import android.content.Context
import androidx.annotation.OptIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.platform.LocalView
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer

/**
 * De speler van de app. Andere muziek stopt zolang de video speelt, en de video stopt bij een telefoontje
 * of als je je oordopjes losmaakt. Werkt de snelle decoder niet, dan probeert hij een andere.
 */
@OptIn(UnstableApi::class)
internal fun maakSpeler(context: Context): ExoPlayer =
    ExoPlayer.Builder(context)
        .setRenderersFactory(DefaultRenderersFactory(context).setEnableDecoderFallback(true))
        .setAudioAttributes(
            AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_MOVIE).build(),
            true,
        )
        .setHandleAudioBecomingNoisy(true)
        .build()

/** Het scherm gaat niet vanzelf uit zolang [aan] waar is. */
@Composable
internal fun SchermAan(aan: Boolean) {
    val scherm = LocalView.current
    DisposableEffect(scherm, aan) {
        scherm.keepScreenOn = aan
        onDispose { scherm.keepScreenOn = false }
    }
}
