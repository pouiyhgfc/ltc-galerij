package nl.ltc.galerij.bewerk

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.IOException

/** Bij korte video's geeft het dichtstbijzijnde sleutelbeeld steeds hetzelfde plaatje. */
private const val KORTE_VIDEO_MS = 30_000L

/** Het beeld op [ms], rechtop, hooguit [maxZijde] pixels groot; null is de volle grootte. */
suspend fun videoBeeld(context: Context, uri: Uri, ms: Long, maxZijde: Int?): Bitmap = withContext(Dispatchers.IO) {
    MediaMetadataRetriever().use { lezer ->
        lezer.setDataSource(context, uri)
        lezer.beeldOp(ms, maxZijde, MediaMetadataRetriever.OPTION_CLOSEST)
            // helemaal aan het eind is er niet altijd nog een beeld
            ?: lezer.beeldOp(ms, maxZijde, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
            ?: throw IOException("Geen beeld op $ms ms")
    }
}

/** Geeft [aantal] kleine beelden, gelijk verdeeld over de video, één voor één. */
suspend fun filmStrook(context: Context, uri: Uri, duurMs: Long, aantal: Int, maxZijde: Int, klaar: (Int, Bitmap) -> Unit) =
    withContext(Dispatchers.IO) {
        MediaMetadataRetriever().use { lezer ->
            lezer.setDataSource(context, uri)
            val keuze = if (duurMs < KORTE_VIDEO_MS) {
                MediaMetadataRetriever.OPTION_CLOSEST
            } else {
                MediaMetadataRetriever.OPTION_CLOSEST_SYNC
            }
            for (i in 0 until aantal) {
                currentCoroutineContext().ensureActive()
                lezer.beeldOp(duurMs * (2 * i + 1) / (2 * aantal), maxZijde, keuze)?.let { klaar(i, it) }
            }
        }
    }

private fun MediaMetadataRetriever.beeldOp(ms: Long, maxZijde: Int?, keuze: Int): Bitmap? {
    val breedte = extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 0
    val hoogte = extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 0
    // een vierkant, want bij een staande video zijn breedte en hoogte hier nog omgedraaid
    return if (maxZijde == null || maxOf(breedte, hoogte) <= maxZijde) {
        getFrameAtTime(ms * 1000, keuze)
    } else {
        getScaledFrameAtTime(ms * 1000, keuze, maxZijde, maxZijde)
    }
}
