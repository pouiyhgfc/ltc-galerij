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

private const val ZIJDE = 224

/**
 * TinyCLIP (Microsoft, MIT): zet een foto of een Engelse zin om in 512 getallen. Horen ze bij elkaar,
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
        val schaal = maxOf(ZIJDE / foto.width.toFloat(), ZIJDE / foto.height.toFloat())
        val midden = Matrix().apply {
            setScale(schaal, schaal)
            postTranslate((ZIJDE - foto.width * schaal) / 2, (ZIJDE - foto.height * schaal) / 2)
        }
        vierkant.eraseColor(android.graphics.Color.WHITE)
        Canvas(vierkant).drawBitmap(foto, midden, verf)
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
    private val woorden = context.assets.open("zoek/merges.txt").bufferedReader().useLines { ClipWoorden(it) }
    private val vertaler = context.assets.open("zoek/woorden.tsv").bufferedReader().useLines { Vertaler.lees(it) }

    fun vector(vraag: String): FloatArray {
        val nummers = woorden.codeer("a photo of " + vertaler.naarEngels(vraag))
        val rij = LongArray(TEKST_LENGTE) { nummers.getOrElse(it) { 0 }.toLong() }
        val omgeving = OrtEnvironment.getEnvironment()
        return OnnxTensor.createTensor(omgeving, LongBuffer.wrap(rij), longArrayOf(1, TEKST_LENGTE.toLong())).use { ids ->
            OnnxTensor.createTensor(omgeving, longArrayOf(nummers.size - 1L)).use { eind ->
                sessie.run(mapOf("ids" to ids, "eind" to eind)).use { it.eersteRij() }
            }
        }
    }

    override fun close() = sessie.close()
}

@Suppress("UNCHECKED_CAST")
private fun OrtSession.Result.eersteRij(): FloatArray = (get(0).value as Array<FloatArray>)[0]

/** Leest het model rechtstreeks uit de app (daarom staat onnx op noCompress), zonder kopie in het Java-geheugen. */
private fun opent(context: Context, pad: String): OrtSession {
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
