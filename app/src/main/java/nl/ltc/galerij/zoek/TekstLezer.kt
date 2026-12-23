package nl.ltc.galerij.zoek

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import kotlin.math.max
import kotlin.math.roundToInt

/** Zo groot moet een foto zijn om kleine letters te kunnen lezen; bij een document kijken we scherper. */
const val TEKST_PX = 1600
const val DOCUMENT_PX = 2400

private const val ZOEK_PX = 1280
private const val ZOEK_DOCUMENT_PX = 1600
private const val REGEL_PX = 48
private const val LANGSTE_REGEL = 1600
private const val GENOEG_ZEKERHEID = 0.6f

/** onder deze zekerheid kijken we of de regel op zijn kop staat */
private const val ZEKER_RECHTOP = 0.9f
private const val DUIDELIJK_BETER = 0.05f

/** hoger dan dit keer de breedte: verticale tekst */
private const val VERTICAAL = 1.5f

private val GEMIDDELD = floatArrayOf(0.485f, 0.456f, 0.406f)
private val SPREIDING = floatArrayOf(0.229f, 0.224f, 0.225f)

/**
 * Leest tekst op foto's met PP-OCRv5 (PaddleOCR, Apache-2.0): eerst zoeken waar tekst staat, dan elke regel lezen.
 * De gewone lezer kent Chinees, Japans en Latijnse letters; is hij onzeker, dan probeert de Arabische het ook.
 */
class TekstLezer(private val context: Context) : AutoCloseable {
    private val zoeker = opent(context, "zoek/det.onnx")
    private val gewoon = Lezer("lees")
    private val arabischDeel = lazy { Lezer("lees-ar") }
    private val verf = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)

    fun lees(foto: Bitmap, isDocument: Boolean = false): String {
        val vakken = zoekVakken(foto, if (isDocument) ZOEK_DOCUMENT_PX else ZOEK_PX)
        return vakken.mapNotNull { vak ->
            val regel = knipUit(foto, vak)
            val eerst = leesBeideKanten(regel)
            val verhouding = regel.width / regel.height.toFloat()
            val beste = if (isTwijfel(eerst, verhouding)) kiesLezing(eerst, arabischDeel.value.lees(regel)) else eerst
            regel.recycle()
            beste.tekst.takeIf { beste.zeker >= GENOEG_ZEKERHEID && it.isNotBlank() }
        }.joinToString(" ")
    }

    /** Een liggende of omgekeerde foto geeft regels op hun kop. */
    private fun leesBeideKanten(regel: Bitmap): Gelezen {
        val zo = gewoon.lees(regel)
        if (zo.zeker >= ZEKER_RECHTOP) return zo
        val gekeerd = Bitmap.createBitmap(regel, 0, 0, regel.width, regel.height, Matrix().apply { setRotate(180f) }, true)
        val andersom = gewoon.lees(gekeerd)
        gekeerd.recycle()
        return if (andersom.zeker > zo.zeker + DUIDELIJK_BETER) andersom else zo
    }

    private fun zoekVakken(foto: Bitmap, zoekPx: Int): List<TekstVak> {
        val schaal = minOf(1f, zoekPx / max(foto.width, foto.height).toFloat())
        // het model werkt met veelvouden van 32
        val breedte = max(32, (foto.width * schaal / 32).roundToInt() * 32)
        val hoogte = max(32, (foto.height * schaal / 32).roundToInt() * 32)
        val klein = Bitmap.createScaledBitmap(foto, breedte, hoogte, true)
        val invoer = naarGetallen(klein, breedte) { waarde, kanaal -> (waarde / 255f - GEMIDDELD[kanaal]) / SPREIDING[kanaal] }
        if (klein !== foto) klein.recycle()
        val kans = OnnxTensor.createTensor(OrtEnvironment.getEnvironment(), invoer, longArrayOf(1, 3, hoogte.toLong(), breedte.toLong())).use { beeld ->
            zoeker.run(mapOf(zoeker.inputNames.first() to beeld)).use { uit ->
                (uit.get(0) as OnnxTensor).floatBuffer.let { b -> FloatArray(b.remaining()).also(b::get) }
            }
        }
        val fx = foto.width / breedte.toFloat()
        val fy = foto.height / hoogte.toFloat()
        return vindTekstVakken(kans, breedte, hoogte).map { vak -> TekstVak(vak.hoeken.map { Punt(it.x * fx, it.y * fy) }) }
    }

    /** Eén regel tekst, rechtgezet en 48 pixels hoog. */
    private fun knipUit(foto: Bitmap, vak: TekstVak): Bitmap {
        // verticale tekst een kwartslag linksom, zo is het model getraind
        val hoeken = if (vak.hoogte > vak.breedte * VERTICAAL) vak.hoeken.drop(1) + vak.hoeken.first() else vak.hoeken
        val gedraaid = TekstVak(hoeken)
        val breedte = (REGEL_PX * gedraaid.breedte / max(1f, gedraaid.hoogte)).roundToInt().coerceIn(16, LANGSTE_REGEL)
        val van = FloatArray(8) { i -> hoeken[i / 2].let { if (i % 2 == 0) it.x else it.y } }
        // grote letters in stappen verkleinen, anders vallen er lijntjes weg
        var keer = 1
        while (keer < 8 && gedraaid.hoogte > REGEL_PX * keer * 1.6f) keer *= 2
        val b = (breedte * keer).toFloat()
        val h = (REGEL_PX * keer).toFloat()
        val matrix = Matrix().apply { setPolyToPoly(van, 0, floatArrayOf(0f, 0f, b, 0f, b, h, 0f, h), 0, 4) }
        var regel = Bitmap.createBitmap(breedte * keer, REGEL_PX * keer, Bitmap.Config.ARGB_8888)
        regel.eraseColor(Color.WHITE)
        Canvas(regel).drawBitmap(foto, matrix, verf)
        while (keer > 1) {
            keer /= 2
            val groot = regel
            regel = Bitmap.createScaledBitmap(groot, breedte * keer, REGEL_PX * keer, true)
            groot.recycle()
        }
        return regel
    }

    private inner class Lezer(naam: String) : AutoCloseable {
        private val sessie = opent(context, "zoek/$naam.onnx")
        private val tekens = context.assets.open("zoek/$naam.txt").bufferedReader().useLines { it.toList() }

        fun lees(regel: Bitmap): Gelezen {
            // smalle regels aanvullen: het model is op minstens 320 breed getraind
            val breedte = max(320, regel.width)
            val invoer = naarGetallen(regel, breedte) { waarde, _ -> waarde / 127.5f - 1f }
            return OnnxTensor.createTensor(
                OrtEnvironment.getEnvironment(), invoer, longArrayOf(1, 3, REGEL_PX.toLong(), breedte.toLong()),
            ).use { beeld ->
                sessie.run(mapOf(sessie.inputNames.first() to beeld)).use { uit ->
                    @Suppress("UNCHECKED_CAST")
                    ontcijfer((uit.get(0).value as Array<Array<FloatArray>>)[0], tekens)
                }
            }
        }

        override fun close() = sessie.close()
    }

    /** Beeld als getallen, kanaal voor kanaal in de volgorde blauw, groen, rood. Rechts aangevuld tot [breedte]. */
    private inline fun naarGetallen(beeld: Bitmap, breedte: Int, reken: (Int, Int) -> Float): FloatBuffer {
        val pixels = IntArray(beeld.width * beeld.height)
        beeld.getPixels(pixels, 0, beeld.width, 0, 0, beeld.width, beeld.height)
        val uit = ByteBuffer.allocateDirect(3 * breedte * beeld.height * 4).order(ByteOrder.nativeOrder()).asFloatBuffer()
        for (kanaal in 0..2) {
            val schuif = kanaal * 8
            for (y in 0 until beeld.height) for (x in 0 until beeld.width) {
                uit.put((kanaal * beeld.height + y) * breedte + x, reken(pixels[y * beeld.width + x] shr schuif and 0xFF, kanaal))
            }
        }
        return uit
    }

    override fun close() {
        zoeker.close()
        gewoon.close()
        if (arabischDeel.isInitialized()) arabischDeel.value.close()
    }
}
