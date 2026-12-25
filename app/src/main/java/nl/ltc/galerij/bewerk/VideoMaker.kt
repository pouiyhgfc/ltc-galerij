package nl.ltc.galerij.bewerk

import android.content.Context
import android.media.MediaCodecList
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.SystemClock
import android.util.Log
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.MediaItem.ClippingConfiguration
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.ExperimentalApi
import androidx.media3.common.util.UnstableApi
import androidx.media3.container.Mp4LocationData
import androidx.media3.container.Mp4TimestampData
import androidx.media3.transformer.Composition
import androidx.media3.transformer.DefaultEncoderFactory
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.EditedMediaItemSequence
import androidx.media3.transformer.Effects
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.InAppMp4Muxer
import androidx.media3.transformer.ProgressHolder
import androidx.media3.transformer.Transformer
import androidx.media3.transformer.VideoEncoderSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import nl.ltc.galerij.index.MediaItem
import nl.ltc.galerij.index.effectiefMomentUtc
import nl.ltc.galerij.index.uri
import java.io.File
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.math.roundToInt
import androidx.media3.common.MediaItem as ExoMediaItem

private const val TAG = "LtcVideo"
private const val LAAGSTE_BITRATE = 2_000_000f

/**
 * Maakt [doel] van [item] volgens [bewerking]. Het origineel wordt alleen gelezen.
 * Zonder beeldbewerking worden de beelden zo veel mogelijk gekopieerd in plaats van opnieuw gemaakt.
 */
@OptIn(UnstableApi::class, ExperimentalApi::class)
internal suspend fun maakVideo(
    context: Context,
    item: MediaItem,
    bewerking: Bewerking,
    doel: File,
    voortgang: (Int) -> Unit,
) {
    val effecten = videoEffecten(bewerking)
    val alleenGedraaid = bewerking.copy(kwartslagen = 0, knip = Knip()) == Bewerking()
    val bron = withContext(Dispatchers.IO) { leesBron(context, item.uri) }
    val bitrate = if (alleenGedraaid) null else bron.bitrateVoor(bewerking)

    // Transformer wil steeds vanaf dezelfde thread aangesproken worden
    withContext(Dispatchers.Main) {
        val knip = bewerking.knip
        val video = ExoMediaItem.Builder().setUri(item.uri)
        if (knip.isIngekort) {
            val stuk = ClippingConfiguration.Builder().setStartPositionMs(knip.beginMs)
            if (knip.eindMs != TOT_EIND) stuk.setEndPositionMs(knip.eindMs)
            video.setClippingConfiguration(stuk.build())
        }
        val bewerkt = EditedMediaItem.Builder(video.build())
            .setRemoveAudio(!knip.geluid)
            .setEffects(Effects(emptyList(), effecten))
            .build()
        // zonder deze controle krijgt een stille video een leeg geluidsspoor
        val soorten = if (knip.geluid && bron.heeftGeluid) setOf(C.TRACK_TYPE_AUDIO, C.TRACK_TYPE_VIDEO) else setOf(C.TRACK_TYPE_VIDEO)
        val compositie = Composition.Builder(EditedMediaItemSequence.Builder(soorten).addItem(bewerkt).build())
            .setHdrMode(
                if (alleenGedraaid) Composition.HDR_MODE_KEEP_HDR else Composition.HDR_MODE_TONE_MAP_HDR_TO_SDR_USING_OPEN_GL,
            )
            .build()
        val bouwer = Transformer.Builder(context)
            // knippen zonder alles opnieuw te coderen; lukt dat niet, dan doet Transformer het gewoon
            .experimentalSetTrimOptimizationEnabled(alleenGedraaid && knip.beginMs > 0)
            .setMuxerFactory(InAppMp4Muxer.Factory { gegevens -> gegevens.zetOpname(item) })
        // ALLEEN SCHERMTEST: softwaredecoder
        bouwer.setAssetLoaderFactory(androidx.media3.transformer.DefaultAssetLoaderFactory(context,
            androidx.media3.transformer.DefaultDecoderFactory.Builder(context).setMediaCodecSelector { mime, veilig, tunnel ->
                androidx.media3.exoplayer.mediacodec.MediaCodecUtil.getDecoderInfos(mime, veilig, tunnel).filter { it.softwareOnly && "goldfish" !in it.name }
            }.build(), androidx.media3.common.util.Clock.DEFAULT, null))
        if (bitrate != null) {
            bouwer.setEncoderFactory(
                DefaultEncoderFactory.Builder(context)
                    .setRequestedVideoEncoderSettings(VideoEncoderSettings.Builder().setBitrate(bitrate).build())
                    .build(),
            )
        }
        // liever een ander formaat dan een kleiner beeld
        if ((bitrate != null || knip.beginMs > 0) && !bron.kanTelefoonMaken) bouwer.setVideoMimeType(MimeTypes.VIDEO_H264)
        val maker = bouwer.build()
        val begin = SystemClock.elapsedRealtime()
        val uitslag = coroutineScope {
            val teller = launch {
                val stand = ProgressHolder()
                while (true) {
                    delay(250)
                    if (maker.getProgress(stand) == Transformer.PROGRESS_STATE_AVAILABLE) voortgang(stand.progress)
                }
            }
            try {
                maker.voerUit(compositie, doel)
            } finally {
                teller.cancel()
            }
        }
        Log.i(TAG, "bewaard in ${SystemClock.elapsedRealtime() - begin} ms, snel knippen: ${uitslag.optimizationResult}, ${doel.length()} bytes")
    }
}

@OptIn(UnstableApi::class)
private suspend fun Transformer.voerUit(compositie: Composition, doel: File): ExportResult =
    suspendCancellableCoroutine { wacht ->
        addListener(object : Transformer.Listener {
            override fun onCompleted(composition: Composition, exportResult: ExportResult) {
                if (wacht.isActive) wacht.resume(exportResult)
            }

            override fun onError(composition: Composition, exportResult: ExportResult, exportException: ExportException) {
                Log.w(TAG, "video maken mislukt: ${exportException.errorCodeName}", exportException)
                if (wacht.isActive) wacht.resumeWithException(exportException)
            }
        })
        wacht.invokeOnCancellation { cancel() }
        start(compositie, doel.path)
    }

/** De kopie krijgt de tijd en de plek die de app al bij het origineel toont. */
@OptIn(UnstableApi::class)
private fun MutableSet<androidx.media3.common.Metadata.Entry>.zetOpname(item: MediaItem) {
    removeAll { it is Mp4TimestampData || it is Mp4LocationData }
    val seconden = Mp4TimestampData.unixTimeToMp4TimeSeconds(item.effectiefMomentUtc)
    add(Mp4TimestampData(seconden, seconden))
    val lat = item.lat
    val lon = item.lon
    if (lat != null && lon != null) add(Mp4LocationData(lat.toFloat(), lon.toFloat()))
}

private class Bron(val heeftGeluid: Boolean, val bitrate: Float?, val kanTelefoonMaken: Boolean)

private fun leesBron(context: Context, uri: Uri): Bron = MediaMetadataRetriever().use { lezer ->
    lezer.setDataSource(context, uri)
    Bron(
        heeftGeluid = lezer.extractMetadata(MediaMetadataRetriever.METADATA_KEY_HAS_AUDIO) != null,
        bitrate = lezer.extractMetadata(MediaMetadataRetriever.METADATA_KEY_BITRATE)?.toFloatOrNull(),
        kanTelefoonMaken = kanTelefoonMaken(context, uri),
    )
}

/** Of er een encoder is voor het formaat en de grootte van deze video. */
private fun kanTelefoonMaken(context: Context, uri: Uri): Boolean {
    val uitpakker = MediaExtractor()
    return try {
        uitpakker.setDataSource(context, uri, null)
        val beeld = (0 until uitpakker.trackCount).map { uitpakker.getTrackFormat(it) }
            .firstOrNull { it.getString(MediaFormat.KEY_MIME)?.startsWith("video/") == true } ?: return true
        val mime = beeld.getString(MediaFormat.KEY_MIME)
        val breedte = beeld.getInteger(MediaFormat.KEY_WIDTH)
        val hoogte = beeld.getInteger(MediaFormat.KEY_HEIGHT)
        MediaCodecList(MediaCodecList.REGULAR_CODECS).codecInfos.any { codec ->
            codec.isEncoder && codec.supportedTypes.any { it.equals(mime, ignoreCase = true) } &&
                codec.getCapabilitiesForType(mime).videoCapabilities?.isSizeSupported(breedte, hoogte) == true
        }
    } catch (_: Exception) {
        true
    } finally {
        uitpakker.release()
    }
}

/** Zelfde kwaliteit als het origineel, naar verhouding van wat er na bijsnijden overblijft. */
private fun Bron.bitrateVoor(bewerking: Bewerking): Int? {
    val u = bewerking.uitsnede
    return bitrate?.let { (it * (u.rechts - u.links) * (u.onder - u.boven)).coerceAtLeast(LAAGSTE_BITRATE).roundToInt() }
}
