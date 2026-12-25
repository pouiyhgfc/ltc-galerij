package nl.ltc.galerij.bewerk

import android.content.Context
import android.graphics.Matrix
import android.opengl.GLES20
import androidx.annotation.OptIn
import androidx.media3.common.Effect
import androidx.media3.common.VideoFrameProcessingException
import androidx.media3.common.util.GlProgram
import androidx.media3.common.util.GlUtil
import androidx.media3.common.util.Size
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.BaseGlShaderProgram
import androidx.media3.effect.GlEffect
import androidx.media3.effect.GlShaderProgram
import androidx.media3.effect.MatrixTransformation
import androidx.media3.effect.ScaleAndRotateTransformation

/** Dezelfde bewerking als [teken], maar dan voor elk beeld van een video. */
@OptIn(UnstableApi::class)
internal fun videoEffecten(bewerking: Bewerking): List<Effect> = buildList {
    val alleenGedraaid = !bewerking.gespiegeld && bewerking.hoek == 0f && bewerking.uitsnede == Uitsnede()
    when {
        !alleenGedraaid -> add(VormEffect(bewerking))
        // dit herkent Media3 als draaien zonder opnieuw coderen; tegen de klok in
        bewerking.kwartslagen != 0 -> add(
            ScaleAndRotateTransformation.Builder().setRotationDegrees(360f - 90f * bewerking.kwartslagen).build(),
        )
    }
    if (bewerking.heeftKleur || bewerking.heeftToon) add(KleurEffect(bewerking))
}

@OptIn(UnstableApi::class)
private class VormEffect(private val bewerking: Bewerking) : MatrixTransformation {
    private val matrix = Matrix()

    override fun configure(inputWidth: Int, inputHeight: Int): Size {
        val (breedte, hoogte) = bewerking.vormMaat(inputWidth, inputHeight)
        // OpenGL telt van -1 tot 1 met boven positief, onze matrix telt in pixels met boven nul
        matrix.reset()
        matrix.postTranslate(1f, -1f)
        matrix.postScale(inputWidth / 2f, -inputHeight / 2f)
        matrix.postConcat(vormMatrix(inputWidth, inputHeight, bewerking))
        matrix.postScale(2f / breedte, -2f / hoogte)
        matrix.postTranslate(-1f, 1f)
        return Size(evenMaat(breedte), evenMaat(hoogte))
    }

    override fun getMatrix(presentationTimeUs: Long): Matrix = matrix
}

@OptIn(UnstableApi::class)
private class KleurEffect(private val bewerking: Bewerking) : GlEffect {
    override fun toGlShaderProgram(context: Context, useHdr: Boolean): GlShaderProgram = KleurProgramma(bewerking, useHdr)
}

private const val HOEKPUNTEN = """
attribute vec4 aFramePosition;
varying vec2 plek;
void main() {
    gl_Position = aFramePosition;
    plek = aFramePosition.xy * 0.5 + 0.5;
}
"""

/** Kleurmatrix en daarna de kromme van [toon]; zelfde formules als [kleurMatrix] en [TOON_SHADER]. */
private const val KLEUR = """
precision highp float;
uniform sampler2D beeld;
uniform mat3 matrix;
uniform vec3 plus;
uniform float schaduw;
uniform float hooglicht;
varying vec2 plek;
void main() {
    vec4 bron = texture2D(beeld, plek);
    vec3 k = clamp(matrix * bron.rgb + plus, 0.0, 1.0);
    float y = dot(k, vec3(0.213, 0.715, 0.072));
    if (y > 0.0) {
        float d = 1.0 - y;
        float nieuw = y + schaduw * y * d * d * d + hooglicht * d * y * y * y;
        k = clamp(k * (nieuw / y), 0.0, 1.0);
    }
    gl_FragColor = vec4(k, bron.a);
}
"""

@OptIn(UnstableApi::class)
private class KleurProgramma(bewerking: Bewerking, useHdr: Boolean) : BaseGlShaderProgram(useHdr, 1) {
    private val programma = try {
        GlProgram(HOEKPUNTEN, KLEUR).apply {
            setBufferAttribute("aFramePosition", GlUtil.getNormalizedCoordinateBounds(), GlUtil.HOMOGENEOUS_COORDINATE_VECTOR_SIZE)
            val m = bewerking.kleurMatrix()
            // OpenGL wil kolom voor kolom, Android heeft rij voor rij
            setFloatsUniform("matrix", floatArrayOf(m[0], m[5], m[10], m[1], m[6], m[11], m[2], m[7], m[12]))
            setFloatsUniform("plus", floatArrayOf(m[4] / 255f, m[9] / 255f, m[14] / 255f))
            setFloatUniform("schaduw", schaduwKracht(bewerking.schaduw))
            setFloatUniform("hooglicht", hooglichtKracht(bewerking.hooglicht))
        }
    } catch (fout: GlUtil.GlException) {
        throw VideoFrameProcessingException(fout)
    }

    override fun configure(inputWidth: Int, inputHeight: Int): Size = Size(inputWidth, inputHeight)

    override fun drawFrame(inputTexId: Int, presentationTimeUs: Long) {
        try {
            programma.use()
            programma.setSamplerTexIdUniform("beeld", inputTexId, 0)
            programma.bindAttributesAndUniforms()
            GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)
            GlUtil.checkGlError()
        } catch (fout: GlUtil.GlException) {
            throw VideoFrameProcessingException(fout, presentationTimeUs)
        }
    }

    override fun release() {
        super.release()
        try {
            programma.delete()
        } catch (fout: GlUtil.GlException) {
            throw VideoFrameProcessingException(fout)
        }
    }
}
