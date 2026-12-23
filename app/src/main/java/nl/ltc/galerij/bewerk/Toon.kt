package nl.ltc.galerij.bewerk

import android.graphics.Bitmap
import android.graphics.BlendMode
import android.graphics.Canvas
import android.graphics.Paint
import java.nio.ByteBuffer
import kotlin.math.min

/** zo veel rijen tegelijk: een grote foto hoeft dan niet nog een keer in het geheugen */
private const val STROOK = 256

val Bewerking.heeftToon: Boolean get() = schaduw != 0f || hooglicht != 0f

/** Hoe hard de kromme trekt; de zwakke kant voorkomt dat licht en donker omdraaien. */
internal fun schaduwKracht(schaduw: Float): Float = schaduw * if (schaduw > 0f) 1.6f else 0.9f
internal fun hooglichtKracht(hooglicht: Float): Float = hooglicht * if (hooglicht < 0f) 1.6f else 0.9f

/** Nieuwe helderheid bij helderheid [y] (0..1). Zwart blijft zwart en wit blijft wit. */
fun Bewerking.toon(y: Float): Float {
    val donker = 1f - y
    return y + schaduwKracht(schaduw) * y * donker * donker * donker + hooglichtKracht(hooglicht) * donker * y * y * y
}

/**
 * Dezelfde kromme als [toon], maar dan voor het voorbeeld op het scherm.
 * Aanpassen? Dan ook [toon] aanpassen, anders ziet de bewaarde kopie er anders uit.
 */
const val TOON_SHADER = """
uniform shader beeld;
uniform float schaduw;
uniform float hooglicht;
half4 main(float2 plek) {
    half4 k = beeld.eval(plek);
    float y = dot(float3(k.rgb), float3(0.213, 0.715, 0.072));
    if (y <= 0.0) return k;
    float d = 1.0 - y;
    float nieuw = y + schaduw * y * d * d * d + hooglicht * d * y * y * y;
    return half4(half3(clamp(float3(k.rgb) * (nieuw / y), 0.0, 1.0)), k.a);
}
"""

/** Past schaduw en hooglicht toe op [bitmap] zelf, in de eigen kleurruimte van de foto. */
internal fun pasToonToe(bitmap: Bitmap, bewerking: Bewerking) {
    // factor per helderheid, in 1/1024
    val factor = IntArray(256) { i ->
        val y = i / 255f
        if (i == 0) 1024 else (bewerking.toon(y) / y * 1024f).toInt()
    }
    val hoogte = min(STROOK, bitmap.height)
    val kleurRuimte = bitmap.colorSpace
    val strook = if (kleurRuimte != null) {
        Bitmap.createBitmap(bitmap.width, hoogte, Bitmap.Config.ARGB_8888, true, kleurRuimte)
    } else {
        Bitmap.createBitmap(bitmap.width, hoogte, Bitmap.Config.ARGB_8888)
    }
    val bytes = ByteArray(strook.rowBytes * hoogte)
    val vervang = Paint().apply { blendMode = BlendMode.SRC }
    val naarStrook = Canvas(strook)
    val naarFoto = Canvas(bitmap)
    var top = 0
    while (top < bitmap.height) {
        naarStrook.drawBitmap(bitmap, 0f, -top.toFloat(), vervang)
        strook.copyPixelsToBuffer(ByteBuffer.wrap(bytes))
        for (i in 0 until bytes.size - 3 step 4) {
            val r = bytes[i].toInt() and 0xFF
            val g = bytes[i + 1].toInt() and 0xFF
            val b = bytes[i + 2].toInt() and 0xFF
            val f = factor[(r * 218 + g * 732 + b * 74) shr 10]
            bytes[i] = min(255, (r * f + 512) shr 10).toByte()
            bytes[i + 1] = min(255, (g * f + 512) shr 10).toByte()
            bytes[i + 2] = min(255, (b * f + 512) shr 10).toByte()
        }
        strook.copyPixelsFromBuffer(ByteBuffer.wrap(bytes))
        naarFoto.save()
        naarFoto.clipRect(0, top, bitmap.width, min(bitmap.height, top + hoogte))
        naarFoto.drawBitmap(strook, 0f, top.toFloat(), vervang)
        naarFoto.restore()
        top += hoogte
    }
    strook.recycle()
}
