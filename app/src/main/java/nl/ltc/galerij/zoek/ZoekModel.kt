package nl.ltc.galerij.zoek

import ai.onnxruntime.OnnxJavaType
import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.LongBuffer
import java.nio.channels.FileChannel
import kotlin.math.sqrt

private const val ZIJDE = 224

/**
 * SigLIP 2 B/16 (Google, Apache-2.0): zet een foto of een zin om in 768 getallen. Horen ze bij elkaar,
 * dan lijken die op elkaar. Draait helemaal op de telefoon.
 */
class BeeldModel(context: Context) : AutoCloseable {
    private val sessie = opent(context, "zoek/beeld.onnx")
    private val invoer = ByteBuffer.allocateDirect(ZIJDE * ZIJDE * 3).order(ByteOrder.nativeOrder())
    private val pixels = IntArray(ZIJDE * ZIJDE)
    private val vierkant = Bitmap.createBitmap(ZIJDE, ZIJDE, Bitmap.Config.ARGB_8888)
    private val verf = Paint(Paint.FILTER_BITMAP_FLAG)

    /** Niet vanaf twee threads tegelijk. */
    fun vector(foto: Bitmap): FloatArray {
        // het model is getraind op platgedrukte foto's, dus niet bijsnijden
        val pas = Matrix().apply { setScale(ZIJDE / foto.width.toFloat(), ZIJDE / foto.height.toFloat()) }
        vierkant.eraseColor(android.graphics.Color.WHITE)
        Canvas(vierkant).drawBitmap(foto, pas, verf)
        vierkant.getPixels(pixels, 0, ZIJDE, 0, 0, ZIJDE, ZIJDE)
        invoer.clear()
        for (p in pixels) {
            invoer.put((p shr 16).toByte())
            invoer.put((p shr 8).toByte())
            invoer.put(p.toByte())
        }
        invoer.flip()
        val vorm = longArrayOf(1, ZIJDE.toLong(), ZIJDE.toLong(), 3)
        return OnnxTensor.createTensor(OrtEnvironment.getEnvironment(), invoer, vorm, OnnxJavaType.UINT8).use { beeld ->
            sessie.run(mapOf("beeld" to beeld)).use { it.eersteRij() }
        }
    }

    override fun close() {
        sessie.close()
        vierkant.recycle()
    }
}

class TekstModel(context: Context) : AutoCloseable {
    private val sessie = opent(context, "zoek/tekst.onnx")
    private val stukjes = context.assets.open("zoek/stukjes.txt").bufferedReader().useLines { regels ->
        Woordstukjes(regels, context.assets.open("zoek/samen.bin").use { it.readBytes() })
    }
    private val vertaler = context.assets.open("zoek/woorden.tsv").bufferedReader().useLines { Vertaler.lees(it) }

    /** Nederlands en Engels samen: dat zoekt gemeten beter dan een van de twee. */
    fun vector(vraag: String): FloatArray {
        val zelf = reken(vraag)
        val engels = reken("a photo of " + vertaler.naarEngels(vraag))
        val som = FloatArray(zelf.size) { zelf[it] + engels[it] }
        val lengte = sqrt(som.sumOf { (it * it).toDouble() }).toFloat()
        return FloatArray(som.size) { som[it] / lengte }
    }

    /** Een gewoon woord, dus waarschijnlijk geen naam. */
    fun kent(woord: String): Boolean = vertaler.kent(woord)

    private fun reken(tekst: String): FloatArray {
        val omgeving = OrtEnvironment.getEnvironment()
        val vorm = longArrayOf(1, TEKST_LENGTE.toLong())
        return OnnxTensor.createTensor(omgeving, LongBuffer.wrap(stukjes.codeer(tekst)), vorm).use { ids ->
            sessie.run(mapOf("ids" to ids)).use { it.eersteRij() }
        }
    }

    override fun close() = sessie.close()
}

@Suppress("UNCHECKED_CAST")
private fun OrtSession.Result.eersteRij(): FloatArray = (get(0).value as Array<FloatArray>)[0]

/** Leest het model rechtstreeks uit de app (daarom staat onnx op noCompress), zonder kopie in het Java-geheugen. */
internal fun opent(context: Context, pad: String): OrtSession {
    val model = context.assets.openFd(pad).use { bestand ->
        bestand.createInputStream().channel.use { it.map(FileChannel.MapMode.READ_ONLY, bestand.startOffset, bestand.length) }
    }
    val opties = OrtSession.SessionOptions().apply {
        setIntraOpNumThreads(2)
        // anders blijven de threads tussen twee foto's door draaien en dat kost accu
        addConfigEntry("session.intra_op.allow_spinning", "0")
    }
    return opties.use { OrtEnvironment.getEnvironment().createSession(model, it) }
}
