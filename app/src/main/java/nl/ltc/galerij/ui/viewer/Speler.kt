package nl.ltc.galerij.ui.viewer

import android.content.Context
import androidx.annotation.OptIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.platform.LocalView
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
<<<<<<< HEAD
=======
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
>>>>>>> fix/eerste-keer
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

<<<<<<< HEAD
=======
/**
 * Waarom een video niet speelt, of null als hij gewoon speelt. Kan de telefoon het beeld niet aan (vaak 4K op een
 * goedkoper toestel), dan geeft de speler soms geen fout maar alleen geluid; dat telt dus ook.
 */
@OptIn(UnstableApi::class)
internal fun Player.foutTekst(): String? {
    val fout = playerError
    val nietTeTonen = currentTracks.containsType(C.TRACK_TYPE_VIDEO) && !currentTracks.isTypeSupported(C.TRACK_TYPE_VIDEO, true)
    return when {
        nietTeTonen || fout?.errorCode in DECODER_FOUTEN -> "Deze telefoon kan deze video niet aan"
        fout != null -> "Deze video kan niet worden afgespeeld"
        else -> null
    }
}

private val DECODER_FOUTEN = PlaybackException.ERROR_CODE_DECODER_INIT_FAILED..PlaybackException.ERROR_CODE_DECODING_RESOURCES_RECLAIMED

>>>>>>> fix/eerste-keer
/** Het scherm gaat niet vanzelf uit zolang [aan] waar is. */
@Composable
internal fun SchermAan(aan: Boolean) {
    val scherm = LocalView.current
    DisposableEffect(scherm, aan) {
        scherm.keepScreenOn = aan
        onDispose { scherm.keepScreenOn = false }
    }
}
