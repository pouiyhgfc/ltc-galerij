package nl.ltc.galerij.laptop

import android.content.Context
import android.media.MediaScannerConnection
import android.util.Log
import androidx.core.content.edit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import nl.ltc.galerij.index.IndexDao
import java.io.File

private const val TAG = "LtcLaptop"

/** De lijst van de laptop bewaren en ermee controleren. Eén gedeelde instantie: [van]. */
class Laptop private constructor(context: Context) {
    private val app = context.applicationContext
    private val bestand = File(app.filesDir, "laptop-lijst.txt")
    private val opslag = app.getSharedPreferences("laptop", Context.MODE_PRIVATE)

    /** hier komt een nieuwe lijst binnen; telt pas mee na [neemOver] */
    val binnenkomst = File(app.filesDir, "laptop-lijst.nieuw")

    @Volatile private var geladen: LaptopLijst? = null
    @Volatile private var gelezen = false

    private val _stand = MutableStateFlow<LaptopStand?>(null)
    val stand: StateFlow<LaptopStand?> = _stand

    @Synchronized
    fun lijst(): LaptopLijst? {
        if (!gelezen) {
            geladen = lees(bestand)
            gelezen = true
        }
        return geladen
    }

    /** De net ontvangen lijst controleren en in gebruik nemen. */
    @Synchronized
    fun neemOver(): Boolean {
        val nieuw = lees(binnenkomst) ?: return false
        if (!binnenkomst.renameTo(bestand)) return false
        geladen = nieuw
        gelezen = true
        return true
    }

    private fun lees(bron: File): LaptopLijst? = try {
        if (bron.exists()) bron.bufferedReader().use(LaptopLijst::lees) else null
    } catch (fout: Exception) {
        Log.w(TAG, "lijst niet te lezen", fout)
        null
    }

    /** Vergelijkt de lijst met de index. Wat ontbreekt laat hij Android één keer per lijst opzoeken. */
    suspend fun controleer(dao: IndexDao) {
        val lijst = lijst() ?: return
        val nu = vergelijk(lijst, dao.inBibliotheek(lijst.map, "${lijst.map}/").associate { "${it.map}/${it.naam}" to (it.grootte to it.plek) })
        _stand.value = nu
        if (nu.ontbreekt.isNotEmpty() && opslag.getString(GEZOCHT, null) != lijst.gemaakt) {
            opslag.edit { putString(GEZOCHT, lijst.gemaakt) }
            Log.i(TAG, "${nu.ontbreekt.size} ontbreken, Android laten zoeken")
            // wat Android vindt komt vanzelf binnen via de volger van de Indexeerder
            nu.ontbreekt.chunked(500).forEach { MediaScannerConnection.scanFile(app, it.toTypedArray(), null, null) }
        }
    }

    companion object {
        private const val GEZOCHT = "gezocht_voor"

        @Volatile private var instantie: Laptop? = null

        fun van(context: Context): Laptop = instantie ?: synchronized(this) {
            instantie ?: Laptop(context).also { instantie = it }
        }
    }
}
