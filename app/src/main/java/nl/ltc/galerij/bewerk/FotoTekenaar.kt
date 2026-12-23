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
    copy(licht = 0f, contrast = 0f, kleur = 0f, warmte = 0f, schaduw = 0f, hooglicht = 0f, auto = 0f)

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
 * Tekent [bron] volgens [bewerking] in de volgorde:
 * kwartslagen → spiegelen → rechtzetten (met zoomVoorHoek) → uitsnede → kleur → schaduw en hooglicht.
 * Wijzigt [bron] niet en schrijft geen bestanden.
 */
fun teken(bron: Bitmap, bewerking: Bewerking): Bitmap {
    val kw = ((bewerking.kwartslagen % 4) + 4) % 4
    val gedraaidB = if (kw % 2 == 1) bron.height else bron.width
    val gedraaidH = if (kw % 2 == 1) bron.width else bron.height
    val zoom = zoomVoorHoek(gedraaidB, gedraaidH, bewerking.hoek)

    val links = bewerking.uitsnede.links.coerceIn(0f, 1f)
    val boven = bewerking.uitsnede.boven.coerceIn(0f, 1f)
    val rechts = bewerking.uitsnede.rechts.coerceIn(links, 1f)
    val onder = bewerking.uitsnede.onder.coerceIn(boven, 1f)

    val uitX = links * gedraaidB
    val uitY = boven * gedraaidH
    val uitB = max(1, ((rechts - links) * gedraaidB).roundToInt())
    val uitH = max(1, ((onder - boven) * gedraaidH).roundToInt())

    val matrix = Matrix().apply {
        postTranslate(-bron.width / 2f, -bron.height / 2f)
        if (kw != 0) postRotate(kw * 90f)
        if (bewerking.gespiegeld) postScale(-1f, 1f)
        if (bewerking.hoek != 0f) {
            postRotate(bewerking.hoek)
            postScale(zoom, zoom)
        }
        postTranslate(gedraaidB / 2f - uitX, gedraaidH / 2f - uitY)
    }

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

    val heeftKleur = bewerking.licht != 0f ||
        bewerking.contrast != 0f ||
        bewerking.kleur != 0f ||
        bewerking.warmte != 0f

    val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    if (heeftKleur) {
        paint.colorFilter = ColorMatrixColorFilter(bewerking.kleurMatrix())
    }

    Canvas(doel).drawBitmap(bron, matrix, paint)
    if (bewerking.heeftToon) pasToonToe(doel, bewerking)
    return doel
}
