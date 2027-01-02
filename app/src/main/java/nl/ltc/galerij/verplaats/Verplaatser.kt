package nl.ltc.galerij.verplaats

import android.content.ContentResolver
import android.content.ContentValues
import android.content.Context
import android.os.Bundle
import android.provider.MediaStore
import android.provider.MediaStore.Files.FileColumns
import android.util.Log
import androidx.activity.result.IntentSenderRequest
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import nl.ltc.galerij.index.Indexeerder
import nl.ltc.galerij.index.MediaItem
import nl.ltc.galerij.index.uri
import java.io.IOException

data class VerplaatstItem(
    val item: MediaItem,
    val vanMap: String,
    val naarMap: String,
)

data class VerplaatsResultaat(
    val verplaatst: List<VerplaatstItem>,
    val mislukt: Int,
)

/**
 * De enige plek die bestaande foto's en video's verplaatst.
 * Wijzigt uitsluitend RELATIVE_PATH; nooit de inhoud, nooit wissen.
 */
class Verplaatser(private val context: Context) {
    private val resolver: ContentResolver get() = context.contentResolver
    private val bron = MediaStore.Files.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)

    /** Met 'Media beheren' komt er geen venster van Android; zonder vraagt Android om toestemming. */
    fun schrijfVraag(items: List<MediaItem>): IntentSenderRequest =
        IntentSenderRequest.Builder(
            MediaStore.createWriteRequest(resolver, items.map { it.uri }).intentSender,
        ).build()

    /** Alle bestandsnamen die volgens MediaStore nu in [doelRelatief] staan (zonder prullenbak). */
    suspend fun bestaandeNamenInMap(doelRelatief: String): Set<String> = withContext(Dispatchers.IO) {
        val schoon = doelRelatief.trim('/')
        val args = arrayOf(schoon, "$schoon/")
        val namen = HashSet<String>()

        fun vraag(selectie: String): Boolean {
            val bundel = Bundle().apply {
                putString(ContentResolver.QUERY_ARG_SQL_SELECTION, selectie)
                putStringArray(ContentResolver.QUERY_ARG_SQL_SELECTION_ARGS, args)
                putInt(MediaStore.QUERY_ARG_MATCH_TRASHED, MediaStore.MATCH_EXCLUDE)
                putInt(MediaStore.QUERY_ARG_MATCH_PENDING, MediaStore.MATCH_INCLUDE)
            }
            return try {
                resolver.query(bron, arrayOf(FileColumns.DISPLAY_NAME), bundel, null)?.use { c ->
                    while (c.moveToNext()) {
                        val naam = c.getString(0)
                        if (!naam.isNullOrEmpty()) namen += naam
                    }
                }
                true
            } catch (fout: IllegalArgumentException) {
                Log.w(TAG, "selectie op map mislukt: $selectie", fout)
                false
            }
        }

        if (!vraag("${FileColumns.RELATIVE_PATH} COLLATE NOCASE IN (?, ?)")) {
            vraag("${FileColumns.RELATIVE_PATH} IN (?, ?)")
        }
        namen
    }

    /** Verplaatst elk item door alleen RELATIVE_PATH bij te werken, leest terug ter controle en werkt de index bij. */
    suspend fun voerUit(
        opdrachten: List<Pair<MediaItem, String>>,
        indexeerder: Indexeerder = Indexeerder.van(context),
    ): VerplaatsResultaat = withContext(Dispatchers.IO) {
        val gelukt = ArrayList<VerplaatstItem>(opdrachten.size)
        var mislukt = 0

        for ((item, doelMap) in opdrachten) {
            val doelRelatief = naarRelatiefPad(doelMap)
            if (doelRelatief == null) {
                mislukt++
                continue
            }
            val waarden = ContentValues().apply {
                put(MediaStore.MediaColumns.RELATIVE_PATH, "$doelRelatief/")
            }
            val bijgewerkt = try {
                resolver.update(item.uri, waarden, null, null)
            } catch (fout: CancellationException) {
                throw fout
            } catch (fout: Exception) {
                Log.w(TAG, "verplaatsen mislukt voor ${item.id}", fout)
                0
            }
            if (bijgewerkt != 1) {
                mislukt++
                continue
            }

            if (staatInMap(item, doelMap)) {
                gelukt += VerplaatstItem(item = item, vanMap = item.map, naarMap = doelMap)
            } else {
                mislukt++
            }
        }

        if (opdrachten.isNotEmpty()) {
            indexeerder.bijwerken()
        }
        VerplaatsResultaat(verplaatst = gelukt, mislukt = mislukt)
    }

    /** Controleert bij MediaStore of [item] nu met dezelfde naam, niet in de prullenbak, in [doelMap] staat. */
    suspend fun staatInMap(item: MediaItem, doelMap: String): Boolean = withContext(Dispatchers.IO) {
        val doelRelatief = naarRelatiefPad(doelMap) ?: return@withContext false
        try {
            resolver.query(
                item.uri,
                arrayOf(
                    MediaStore.MediaColumns.DISPLAY_NAME,
                    MediaStore.MediaColumns.RELATIVE_PATH,
                    MediaStore.MediaColumns.IS_TRASHED,
                ),
                null,
                null,
            )?.use { c ->
                if (!c.moveToFirst()) return@use false
                val gelezenNaam = c.getString(0)
                val gelezenPad = c.getString(1) ?: ""
                val inPrullenbak = c.getInt(2) != 0
                gelezenNaam == item.naam &&
                    gelezenPad.trim('/').equals(doelRelatief.trim('/'), ignoreCase = true) &&
                    !inPrullenbak
            } == true
        } catch (fout: CancellationException) {
            throw fout
        } catch (fout: Exception) {
            Log.w(TAG, "teruglezen mislukt voor ${item.id}", fout)
            false
        }
    }

    /**
     * Zoekt voor elk gekozen item buiten Fotobibliotheek (en buiten Android/media) of er precies één
     * exemplaar met hetzelfde beeld in [bibliotheekItems] staat. Alleen lezen.
     */
    suspend fun vindVervangingen(
        items: List<MediaItem>,
        bibliotheekItems: List<MediaItem>,
    ): Map<Long, MediaItem> = withContext(Dispatchers.IO) {
        val hashes = HashMap<Long, String?>()
        val resultaat = HashMap<Long, MediaItem>()

        fun leesHash(item: MediaItem): String? = hashes.getOrPut(item.id) {
            coroutineContext.ensureActive()
            try {
                val uri = MediaStore.setRequireOriginal(item.uri)
                resolver.openInputStream(uri)?.use { stream ->
                    if (isJpeg(item)) jpegBeeldHash(stream) else bestandHash(stream)
                }
            } catch (fout: CancellationException) {
                throw fout
            } catch (fout: IOException) {
                Log.w(TAG, "bestand ${item.id} niet te lezen voor vergelijking", fout)
                null
            } catch (fout: SecurityException) {
                Log.w(TAG, "bestand ${item.id} niet te lezen voor vergelijking", fout)
                null
            } catch (fout: UnsupportedOperationException) {
                Log.w(TAG, "bestand ${item.id} niet in zijn geheel te lezen", fout)
                null
            }
        }

        for (item in items) {
            if (isInBibliotheek(item.map) || isInAndroidMedia(item.map)) continue
            val kandidaten = zeefKandidaten(item, bibliotheekItems)
            val treffer = kiesExemplaar(item, kandidaten, ::leesHash)
            // heeft alleen het origineel een plek, dan mag het niet naar de prullenbak
            if (treffer != null && (item.lat == null || treffer.lat != null)) {
                resultaat[item.id] = treffer
            }
        }
        resultaat
    }

    private companion object {
        private const val TAG = "LtcVerplaats"
    }
}
