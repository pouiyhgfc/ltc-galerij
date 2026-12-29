package nl.ltc.galerij.dubbel

import android.content.Context
import android.net.Uri
import android.provider.MediaStore
import android.util.Log
import android.util.Size
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import nl.ltc.galerij.index.IndexDatabase
import nl.ltc.galerij.index.MediaItem
import nl.ltc.galerij.index.uri
import nl.ltc.galerij.miniatuur.MINIATUUR_PX
import nl.ltc.galerij.zoek.leesbaar
import java.io.IOException
import java.security.MessageDigest

private const val TAG = "LtcDubbel"

/** Meer tegelijk maakt de telefoon warm zonder dat het sneller gaat. */
private const val TEGELIJK = 4
private const val BLOK = 48

class DubbelVoortgang(val controleert: Boolean, val gedaan: Int, val totaal: Int)

/** Zoekt foto's en video's die er vaker op staan. Leest alleen; wat al uitgerekend is, blijft bewaard. */
class DubbelZoeker(context: Context) {
    private val app = context.applicationContext
    private val index = IndexDatabase.van(app).dao()
    private val dao = DubbelDatabase.van(app).dao()
    private val werkers = Dispatchers.IO.limitedParallelism(TEGELIJK)

    suspend fun zoek(meld: (DubbelVoortgang) -> Unit): List<DubbelGroep> = withContext(Dispatchers.Default) {
        val items = index.alleItems()
        val vingers = leesVingers(items, meld)
        val inhoud = leesInhoud(items, meld)
        zoekGroepen(items, inhoud, vingers)
    }

    private suspend fun leesVingers(items: List<MediaItem>, meld: (DubbelVoortgang) -> Unit): Map<Long, Vinger> {
        val teDoen = items.filter { it.opBeeldVergelijken() }
        val opId = teDoen.associateBy { it.id }
        val uit = HashMap<Long, Vinger>(teDoen.size * 2)
        val al = HashSet<Long>()
        val oud = ArrayList<Long>()
        var na = Long.MIN_VALUE
        while (true) {
            val rijen = dao.vingers(na, 1000)
            for (rij in rijen) {
                if (opId[rij.id]?.kenmerk != rij.kenmerk) {
                    oud += rij.id
                    continue
                }
                al += rij.id
                if (rij.raster.isNotEmpty()) uit[rij.id] = Vinger(rij.hash, rij.raster, rij.verhouding)
            }
            if (rijen.size < 1000) break
            na = rijen.last().id
        }
        oud.chunked(500).forEach { dao.wisVingers(it) }

        var gedaan = al.size
        for (blok in teDoen.filter { it.id !in al }.chunked(BLOK)) {
            meld(DubbelVoortgang(false, gedaan, teDoen.size))
            val rijen = tegelijk(blok) { item ->
                val vinger = kijk(item)
                if (vinger == null) VingerRij(item.id, item.kenmerk, 0L, ByteArray(0), 0f)
                else VingerRij(item.id, item.kenmerk, vinger.hash, vinger.raster, vinger.verhouding)
            }
            dao.zetVingers(rijen)
            rijen.filter { it.raster.isNotEmpty() }.forEach { uit[it.id] = Vinger(it.hash, it.raster, it.verhouding) }
            gedaan += blok.size
        }
        return uit
    }

    /** Alleen bestanden met precies dezelfde grootte kunnen gelijk zijn, dus de rest hoeft niet gelezen. */
    private suspend fun leesInhoud(items: List<MediaItem>, meld: (DubbelVoortgang) -> Unit): Map<Long, String> {
        val teDoen = items.filter { it.grootte > 0 }.groupBy { it.grootte }.values.filter { it.size > 1 }.flatten()
        val opId = teDoen.associateBy { it.id }
        val (goed, oud) = dao.inhoud().partition { opId[it.id]?.kenmerk == it.kenmerk }
        oud.map { it.id }.chunked(500).forEach { dao.wisInhoud(it) }
        val uit = goed.associateTo(HashMap()) { it.id to it.sha }
        var gedaan = uit.size
        for (blok in teDoen.filter { it.id !in uit }.chunked(TEGELIJK * 2)) {
            meld(DubbelVoortgang(true, gedaan, teDoen.size))
            val rijen = tegelijk(blok) { item -> lees(item)?.let { InhoudRij(item.id, item.kenmerk, it) } }.filterNotNull()
            dao.zetInhoud(rijen)
            rijen.forEach { uit[it.id] = it.sha }
            gedaan += blok.size
        }
        return uit
    }

    private suspend fun <T> tegelijk(blok: List<MediaItem>, werk: suspend (MediaItem) -> T): List<T> =
        coroutineScope { blok.map { async(werkers) { werk(it) } }.awaitAll() }

    private suspend fun kijk(item: MediaItem): Vinger? = try {
        currentCoroutineContext().ensureActive()
        val beeld = app.contentResolver.loadThumbnail(item.uri, Size(MINIATUUR_PX, MINIATUUR_PX), null).leesbaar()
        val punten = IntArray(beeld.width * beeld.height)
        beeld.getPixels(punten, 0, beeld.width, 0, 0, beeld.width, beeld.height)
        val grijs = FloatArray(punten.size) { i ->
            val p = punten[i]
            0.299f * (p shr 16 and 0xFF) + 0.587f * (p shr 8 and 0xFF) + 0.114f * (p and 0xFF)
        }
        maakVinger(grijs, beeld.width, beeld.height).also { beeld.recycle() }
    } catch (fout: IOException) {
        Log.w(TAG, "foto ${item.id} niet te bekijken", fout)
        null
    } catch (fout: CancellationException) {
        throw fout
    } catch (fout: RuntimeException) {
        Log.w(TAG, "foto ${item.id} niet te bekijken", fout)
        null
    }

    /** Het hele bestand, met de plek erin: laat Android die weg, dan lijken twee verschillende bestanden gelijk. */
    private suspend fun lees(item: MediaItem): String? = try {
        val som = MessageDigest.getInstance("SHA-256")
        val stuk = ByteArray(1 shl 18)
        app.contentResolver.openInputStream(origineel(item.uri))?.use { bron ->
            while (true) {
                currentCoroutineContext().ensureActive()
                val aantal = bron.read(stuk)
                if (aantal < 0) break
                som.update(stuk, 0, aantal)
            }
            som.digest().joinToString("") { "%02x".format(it) }
        }
    } catch (fout: IOException) {
        Log.w(TAG, "bestand ${item.id} niet te lezen", fout)
        null
    } catch (fout: SecurityException) {
        Log.w(TAG, "bestand ${item.id} niet te lezen", fout)
        null
    } catch (fout: UnsupportedOperationException) {
        Log.w(TAG, "bestand ${item.id} niet in zijn geheel te lezen", fout)
        null
    }

    private fun origineel(uri: Uri): Uri = MediaStore.setRequireOriginal(uri)

    private val MediaItem.kenmerk: String get() = "$grootte|$generatie"
}
