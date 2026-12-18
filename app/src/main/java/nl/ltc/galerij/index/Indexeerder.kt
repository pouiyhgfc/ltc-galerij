package nl.ltc.galerij.index

import android.content.Context
import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.util.Log
import androidx.core.content.edit
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import nl.ltc.galerij.regels.Verbergregel

/**
 * Houdt de index gelijk aan MediaStore. Leest alleen; verborgen mappen ([Verbergregel]) komen er niet in.
 * Eén gedeelde instantie per app: [van].
 */
class Indexeerder private constructor(context: Context) {
    private val app = context.applicationContext
    private val dao = IndexDatabase.van(app).dao()
    private val lezer = MediaStoreLezer(app)
    private val stand = app.getSharedPreferences("index", Context.MODE_PRIVATE)
    private val slot = Mutex()
    private val scope = CoroutineScope(
        SupervisorJob() + Dispatchers.IO + CoroutineExceptionHandler { _, fout -> Log.w(TAG, "bijwerken mislukt", fout) },
    )

    private val _bezig = MutableStateFlow(false)
    val bezig: StateFlow<Boolean> = _bezig

    /** Volledig inlezen als de index leeg of verouderd is; anders alleen wat sinds de vorige keer veranderde. */
    suspend fun bijwerken(volledig: Boolean = false) = withContext(Dispatchers.IO) {
        slot.withLock {
            _bezig.value = true
            try {
                // eerst de stand vastleggen: wat tijdens het lezen verandert, komt de volgende keer mee
                val versie = lezer.versie()
                val generatie = lezer.generatie()
                val laatste = stand.getLong(SLEUTEL_GENERATIE, -1)
                val opnieuw = volledig || laatste < 0 || dao.telItems() == 0 || stand.getString(SLEUTEL_VERSIE, null) != versie

                if (opnieuw) {
                    dao.vervangAlles(lezer.lees().map { it.naarItem() }.filterNot { Verbergregel.isVerborgen(it.map) })
                } else {
                    stapsgewijs(laatste)
                }
                stand.edit {
                    putString(SLEUTEL_VERSIE, versie)
                    putLong(SLEUTEL_GENERATIE, generatie)
                }
            } catch (fout: SecurityException) {
                // toegang ingetrokken terwijl de app open stond: index laten zoals hij is
                Log.w(TAG, "geen toegang tot MediaStore", fout)
            } finally {
                _bezig.value = false
            }
        }
    }

    /** Index leegmaken en alles opnieuw inlezen (knop in Instellingen). */
    suspend fun opnieuwInlezen() = bijwerken(volledig = true)

    private suspend fun stapsgewijs(laatste: Long) {
        val (verborgen, nieuw) = lezer.lees(sinds = laatste).map { it.naarItem() }
            .partition { Verbergregel.isVerborgen(it.map) }
        val inIndex = dao.alleIds().toHashSet()
        val opTelefoon = lezer.alleIds()
        // weg: verdwenen of in de prullenbak, of verplaatst naar een verborgen map
        val weg = inIndex.filterTo(HashSet()) { it !in opTelefoon }
        verborgen.mapNotNullTo(weg) { it.id.takeIf { id -> id in inIndex } }
        if (nieuw.isEmpty() && weg.isEmpty()) return

        // ook de oude map van verplaatste of verwijderde items opnieuw tellen
        val geraakt = nieuw.mapTo(HashSet()) { it.map }
        (weg + nieuw.map { it.id }.filter { it in inIndex }).chunked(500).forEach { geraakt += dao.mappenVan(it) }
        dao.werkBij(nieuw, weg.toList(), geraakt)
    }

    private var volger: ContentObserver? = null
    private var wachtend: Job? = null

    /** Bij elke wijziging in MediaStore na 1 s rust bijwerken. */
    fun startVolgen() {
        if (volger != null) return
        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) {
                wachtend?.cancel()
                wachtend = scope.launch {
                    delay(1_000)
                    bijwerken()
                }
            }
        }
        app.contentResolver.registerContentObserver(lezer.bron, true, observer)
        volger = observer
    }

    fun stopVolgen() {
        volger?.let { app.contentResolver.unregisterContentObserver(it) }
        volger = null
        wachtend?.cancel()
    }

    companion object {
        private const val TAG = "LtcIndex"
        private const val SLEUTEL_VERSIE = "mediastore_versie"
        private const val SLEUTEL_GENERATIE = "mediastore_generatie"

        @Volatile private var instantie: Indexeerder? = null

        fun van(context: Context): Indexeerder = instantie ?: synchronized(this) {
            instantie ?: Indexeerder(context).also { instantie = it }
        }
    }
}
