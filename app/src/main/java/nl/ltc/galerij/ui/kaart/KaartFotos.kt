package nl.ltc.galerij.ui.kaart

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Shader
import android.util.Log
import android.util.Size
import androidx.compose.ui.graphics.toArgb
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import nl.ltc.galerij.index.IndexDatabase
import nl.ltc.galerij.index.uri
import nl.ltc.galerij.ui.theme.LtcKleuren
import org.maplibre.android.maps.Style

const val FOTO_ICOON = "foto-"

/** De kaart geeft het nummer als kommagetal of met een exponent terug. */
fun idUitIcoonNaam(naam: String): Long? =
    if (naam.startsWith(FOTO_ICOON)) naam.removePrefix(FOTO_ICOON).toDoubleOrNull()?.toLong() else null

/**
 * Maakt de foto's op de kaart. De kaart vraagt om een plaatje zodra het in beeld komt: eerst een leeg vakje,
 * en de miniatuur zodra die gelezen is.
 */
class KaartFotos(private val context: Context, private val scope: CoroutineScope) {
    private val dichtheid = context.resources.displayMetrics
    private val dao = IndexDatabase.van(context).dao()
    private val lezen = Dispatchers.IO.limitedParallelism(4)
    private val maat = (52 * dichtheid.density).toInt()
    private val leeg by lazy { teken(null) }

    fun gevraagd(naam: String, stijl: Style) {
        val id = idUitIcoonNaam(naam) ?: return
        stijl.addImage(naam, leeg)
        scope.launch {
            val beeld = withContext(lezen) { lees(id) } ?: return@launch
            // de stijl kan intussen vervangen zijn
            if (stijl.isFullyLoaded) stijl.addImage(naam, beeld)
        }
    }

    private suspend fun lees(id: Long): Bitmap? = try {
        dao.item(id)?.let { item ->
            teken(context.contentResolver.loadThumbnail(item.uri, Size(maat * 2, maat * 2), null))
        }
    } catch (fout: CancellationException) {
        throw fout
    } catch (fout: Exception) {
        Log.w("LtcKaart", "miniatuur voor de kaart mislukt", fout)
        null
    }

    /** Vierkantje met ronde hoeken en een lichte rand. */
    private fun teken(foto: Bitmap?): Bitmap {
        val uit = Bitmap.createBitmap(dichtheid, maat, maat, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(uit)
        val rand = 2f * dichtheid.density
        val rond = 13f * dichtheid.density
        val zijde = maat.toFloat()
        val verf = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        verf.color = LtcKleuren.tekst.toArgb()
        canvas.drawRoundRect(0f, 0f, zijde, zijde, rond, rond, verf)
        verf.color = LtcKleuren.vlak3.toArgb()
        if (foto != null) {
            val binnen = zijde - 2 * rand
            val schaal = maxOf(binnen / foto.width, binnen / foto.height)
            verf.shader = BitmapShader(foto, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP).apply {
                setLocalMatrix(
                    Matrix().apply {
                        setScale(schaal, schaal)
                        postTranslate((zijde - foto.width * schaal) / 2, (zijde - foto.height * schaal) / 2)
                    },
                )
            }
        }
        canvas.drawRoundRect(rand, rand, zijde - rand, zijde - rand, rond - rand, rond - rand, verf)
        return uit
    }
}
