package nl.ltc.galerij.verplaats

import android.content.ContentResolver
import android.content.ContentValues
import android.content.Context
import android.os.Bundle
import android.provider.MediaStore
import android.provider.MediaStore.Files.FileColumns
import android.util.Log
import androidx.activity.result.IntentSenderRequest
import java.io.File
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import nl.ltc.galerij.index.IndexDao
import nl.ltc.galerij.index.MediaItem
import nl.ltc.galerij.index.uri

/**
 * Enige plek in de app die bestaande foto's en video's verplaatst (akkoord Idries, 1-1-2027).
 * Verplaatst alleen via `RELATIVE_PATH` na `MediaStore.createWriteRequest`.
 * Overschrijft, hernoemt of wist nooit bestanden.
 */
object Verplaatser {
    private const val TAG = "LtcVerplaats"

    /** Zoveel bestanden tegelijk vragen kan Android aan; de rest volgt erna. */
    const val MEESTE_TEGELIJK = 500

    data class Uitkomst(val gelukt: List<VerplaatstItem>, val mislukt: Int)

    /** Vraagt Android schrijfrecht voor [items]. Met 'Media beheren' aan geeft Android meteen akkoord. */
    fun schrijfVraag(context: Context, items: List<MediaItem>): IntentSenderRequest =
        IntentSenderRequest.Builder(
            MediaStore.createWriteRequest(context.contentResolver, items.map { it.uri }).intentSender,
        ).build()

    /** Verzamelt alle bekende bestandsnamen in [doelMap] uit de index, MediaStore en het bestandssysteem. */
    suspend fun bestaandeNamen(context: Context, dao: IndexDao, doelMap: String): Set<String> =
        withContext(Dispatchers.IO) {
            val namen = HashSet<String>()
            val schoon = doelMap.trimEnd('/')
            dao.itemsInMap(schoon).forEach { namen += it.naam }

            val relMet = relatiefPad(schoon)
            if (relMet != null) {
                val relZonder = relMet.trimEnd('/')
                val bron = MediaStore.Files.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
                val argumenten = Bundle().apply {
                    putString(ContentResolver.QUERY_ARG_SQL_SELECTION, "${FileColumns.RELATIVE_PATH} IN (?, ?)")
                    putStringArray(ContentResolver.QUERY_ARG_SQL_SELECTION_ARGS, arrayOf(relZonder, relMet))
                    putInt(MediaStore.QUERY_ARG_MATCH_TRASHED, MediaStore.MATCH_EXCLUDE)
                    putInt(MediaStore.QUERY_ARG_MATCH_PENDING, MediaStore.MATCH_EXCLUDE)
                }
                try {
                    context.contentResolver.query(bron, arrayOf(FileColumns.DISPLAY_NAME), argumenten, null)?.use { c ->
                        while (c.moveToNext()) {
                            c.getString(0)?.takeIf { it.isNotEmpty() }?.let { namen += it }
                        }
                    }
                } catch (fout: Exception) {
                    Log.w(TAG, "bestaande namen uit MediaStore lezen mislukt voor $schoon", fout)
                }
            }

            try {
                File(schoon).list()?.forEach { namen += it }
            } catch (fout: Exception) {
                Log.w(TAG, "mapinhoud lezen mislukt voor $schoon", fout)
            }
            namen
        }

    /**
     * Voert [stappen] één voor één uit. Mislukt er een, dan gaan de andere door.
     * Bij [alleenBibliotheek] worden doelen buiten de Fotobibliotheek altijd geweigerd.
     */
    suspend fun voerUit(
        context: Context,
        stappen: List<VerplaatsStap>,
        alleenBibliotheek: Boolean = true,
    ): Uitkomst = withContext(Dispatchers.IO) {
        val resolver = context.contentResolver
        val gelukt = ArrayList<VerplaatstItem>(stappen.size)
        var mislukt = 0
        val bezetPerMap = HashMap<String, MutableSet<String>>()

        for (stap in stappen) {
            val doel = stap.doelMap.trimEnd('/')
            if (alleenBibliotheek && !isInBibliotheek(doel)) {
                mislukt++
                continue
            }
            val rel = relatiefPad(doel)
            if (rel == null) {
                mislukt++
                continue
            }
            val mapSleutel = doel.lowercase(Locale.ROOT)
            val bezet = bezetPerMap.getOrPut(mapSleutel) {
                try {
                    File(doel).list()?.mapTo(HashSet()) { it.lowercase(Locale.ROOT) } ?: HashSet()
                } catch (_: Exception) {
                    HashSet()
                }
            }
            val naamKlein = stap.item.naam.lowercase(Locale.ROOT)
            if (naamKlein in bezet || File(doel, stap.item.naam).exists()) {
                mislukt++
                continue
            }
            try {
                val waarden = ContentValues().apply {
                    put(MediaStore.MediaColumns.RELATIVE_PATH, rel)
                }
                val rijen = resolver.update(stap.item.uri, waarden, null, null)
                if (rijen > 0) {
                    bezet += naamKlein
                    gelukt += VerplaatstItem(stap.item, doel)
                } else {
                    mislukt++
                }
            } catch (fout: Exception) {
                Log.w(TAG, "verplaatsen mislukt: ${stap.item.naam}", fout)
                mislukt++
            }
        }
        Uitkomst(gelukt, mislukt)
    }
}
