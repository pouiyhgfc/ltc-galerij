package nl.ltc.galerij.bewerk

import android.content.ContentResolver
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.ColorMatrixColorFilter
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.graphics.Paint
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Locale
import kotlin.math.max
import kotlin.math.roundToInt

private val BEWERKBARE_MIMES = setOf(
    "image/jpeg",
    "image/png",
    "image/webp",
    "image/heic",
    "image/heif",
)

fun isBewerkbaarMime(mime: String): Boolean =
    mime.trim().lowercase(Locale.ROOT) in BEWERKBARE_MIMES

fun Bewerking.zonderKleur(): Bewerking =
    copy(licht = 0f, contrast = 0f, kleur = 0f, warmte = 0f, schaduw = 0f, hooglicht = 0f, auto = 0f, knip = Knip())

suspend fun laadFoto(resolver: ContentResolver, uri: Uri, maxZijde: Int): Bitmap =
    withContext(Dispatchers.IO) {
        val bron = ImageDecoder.createSource(resolver, uri)
        ImageDecoder.decodeBitmap(bron) { decoder, info, _ ->
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            val (doelB, doelH) = doelmaat(info.size.width, info.size.height, maxZijde)
            if (doelB != info.size.width || doelH != info.size.height) {
                decoder.setTargetSize(doelB, doelH)
            }
        }
    }

/**
 * Van de pixels van het origineel naar die van het resultaat: kwartslagen → spiegelen → rechtzetten → uitsnede.
 * Foto's en video's gebruiken allebei deze ene matrix.
 */
internal fun vormMatrix(breedte: Int, hoogte: Int, bewerking: Bewerking): Matrix {
    val kw = ((bewerking.kwartslagen % 4) + 4) % 4
    val gedraaidB = if (kw % 2 == 1) hoogte else breedte
    val gedraaidH = if (kw % 2 == 1) breedte else hoogte
    val zoom = zoomVoorHoek(gedraaidB, gedraaidH, bewerking.hoek)
    return Matrix().apply {
        postTranslate(-breedte / 2f, -hoogte / 2f)
        if (kw != 0) postRotate(kw * 90f)
        if (bewerking.gespiegeld) postScale(-1f, 1f)
        if (bewerking.hoek != 0f) {
            postRotate(bewerking.hoek)
            postScale(zoom, zoom)
        }
        postTranslate(
            gedraaidB / 2f - bewerking.uitsnede.links.coerceIn(0f, 1f) * gedraaidB,
            gedraaidH / 2f - bewerking.uitsnede.boven.coerceIn(0f, 1f) * gedraaidH,
        )
    }
}

/**
 * Tekent [bron] volgens [bewerking] in de volgorde:
 * kwartslagen → spiegelen → rechtzetten (met zoomVoorHoek) → uitsnede → kleur → schaduw en hooglicht.
 * Wijzigt [bron] niet en schrijft geen bestanden.
 */
fun teken(bron: Bitmap, bewerking: Bewerking): Bitmap {
    val kw = ((bewerking.kwartslagen % 4) + 4) % 4
    val gedraaidB = if (kw % 2 == 1) bron.height else bron.width
    val gedraaidH = if (kw % 2 == 1) bron.width else bron.height

    val links = bewerking.uitsnede.links.coerceIn(0f, 1f)
    val boven = bewerking.uitsnede.boven.coerceIn(0f, 1f)
    val rechts = bewerking.uitsnede.rechts.coerceIn(links, 1f)
    val onder = bewerking.uitsnede.onder.coerceIn(boven, 1f)

    val uitB = max(1, ((rechts - links) * gedraaidB).roundToInt())
    val uitH = max(1, ((onder - boven) * gedraaidH).roundToInt())

    val matrix = vormMatrix(bron.width, bron.height, bewerking)

    val kleurRuimte = bron.colorSpace
    val doel = if (kleurRuimte != null) {
        try {
            Bitmap.createBitmap(uitB, uitH, Bitmap.Config.ARGB_8888, true, kleurRuimte)
        } catch (_: IllegalArgumentException) {
            Bitmap.createBitmap(uitB, uitH, Bitmap.Config.ARGB_8888)
        }
    } else {
        Bitmap.createBitmap(uitB, uitH, Bitmap.Config.ARGB_8888)
    }

    val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    if (bewerking.heeftKleur) {
        paint.colorFilter = ColorMatrixColorFilter(bewerking.kleurMatrix())
    }

    Canvas(doel).drawBitmap(bron, matrix, paint)
    if (bewerking.heeftToon) pasToonToe(doel, bewerking)
    return doel
}
