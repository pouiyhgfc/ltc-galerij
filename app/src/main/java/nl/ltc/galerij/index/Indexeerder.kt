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
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import nl.ltc.galerij.tijd.LuiTimeshapeZoeker
import nl.ltc.galerij.tijd.MetadataLezer
import nl.ltc.galerij.tijd.bepaalTijd

/**
 * Houdt de index gelijk aan MediaStore. Leest alleen.
 * Eén gedeelde instantie per app: [van].
 */
class Indexeerder private constructor(context: Context) {
    private val app = context.applicationContext
    private val dao = IndexDatabase.van(app).dao()
    private val lezer = MediaStoreLezer(app)
    private val metadataLezer = MetadataLezer(app)
    private val metadataDispatcher = Dispatchers.IO.limitedParallelism(4)
    private val stand = app.getSharedPreferences("index", Context.MODE_PRIVATE)
    private val slot = Mutex()
    private val scope = CoroutineScope(
        SupervisorJob() + Dispatchers.IO + CoroutineExceptionHandler { _, fout -> Log.w(TAG, "bijwerken mislukt", fout) },
    )

    private val _bezig = MutableStateFlow(false)
    val bezig: StateFlow<Boolean> = _bezig

    /** Is de hele telefoon al eens ingelezen? Tot dan betekent een lege index nog niet dat er geen foto's zijn. */
    val ooitIngelezen: Boolean get() = stand.getLong(SLEUTEL_GENERATIE, -1) >= 0

    private val _metadataBezig = MutableStateFlow(false)
    val metadataBezig: StateFlow<Boolean> = _metadataBezig

    private var metadataJob: Job? = null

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
                    metadataJob?.cancelAndJoin()
                    var rijen = lezer.lees()
                    // vlak na het geven van toegang geeft Android soms nog niets terug: dan niet meteen zeggen dat er niets is
                    var poging = 0
                    while (rijen.isEmpty() && poging < LEEG_POGINGEN) {
                        poging++
                        Log.i(TAG, "nog niets gelezen, poging $poging")
                        delay(LEEG_WACHT_MS)
                        rijen = lezer.lees()
                    }
                    dao.vervangAlles(rijen.map { it.naarItem() })
                } else {
                    stapsgewijs(laatste)
                    dao.pasOpnameTijdenToe()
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
        startMetadataRonde()
    }

    /** Past uitgerekende opnametijden toe op de sortering en mappen. */
    suspend fun pasTijdenToe() = withContext(Dispatchers.IO) {
        slot.withLock {
            dao.pasOpnameTijdenToe()
        }
    }

    /** Index leegmaken en alles opnieuw inlezen (knop in Instellingen). */
    suspend fun opnieuwInlezen() = bijwerken(volledig = true)

    /** Leest de tijden en plekken af die nog moeten, ook als de app dicht is (zie ZoekTaak). */
    fun leesVerder(naAfloop: () -> Unit) {
        startMetadataRonde()
        metadataJob?.invokeOnCompletion { naAfloop() } ?: naAfloop()
    }

    @Synchronized
    private fun startMetadataRonde() {
        if (metadataJob?.isActive == true) return
        metadataJob = scope.launch {
            _metadataBezig.value = true
            try {
                if (stand.getInt(SLEUTEL_LEESVERSIE, 1) < LEESVERSIE) {
                    dao.leesZonderPlekOpnieuw()
                    stand.edit { putInt(SLEUTEL_LEESVERSIE, LEESVERSIE) }
                }
                val zoeker = LuiTimeshapeZoeker()
                // niet te openen: deze ronde overslaan, de volgende keer opnieuw
                val mislukt = HashSet<Long>()
                while (true) {
                    val taken = dao.nogTeLezen(METADATA_BLOK + mislukt.size).filter { it.id !in mislukt }
                    if (taken.isEmpty()) break
                    val bijwerkingen = coroutineScope {
                        taken.map { taak ->
                            async<Pair<Long, MetadataBijwerking?>>(metadataDispatcher) {
                                val ruw = metadataLezer.lees(taak.id, taak.isVideo, taak.mime) ?: return@async taak.id to null
                                val resultaat = bepaalTijd(
                                    isVideo = taak.isVideo,
                                    huidigeMomentUtc = taak.momentUtc,
                                    meta = ruw,
                                    zoekTijdzone = zoeker::zoek,
                                )
                                taak.id to MetadataBijwerking(
                                    id = taak.id,
                                    generatie = taak.generatie,
                                    opnameMomentUtc = resultaat.momentUtc.takeIf { it != taak.momentUtc },
                                    tijdzoneId = resultaat.tijdzoneId,
                                    lat = resultaat.lat,
                                    lon = resultaat.lon,
                                )
                            }
                        }.awaitAll()
                    }
                    bijwerkingen.filter { it.second == null }.mapTo(mislukt) { it.first }
                    dao.zetMetadataBlok(bijwerkingen.mapNotNull { it.second })
                }
            } catch (fout: SecurityException) {
                Log.w(TAG, "geen toegang tijdens metadata-ronde", fout)
            } finally {
                _metadataBezig.value = false
            }
        }
    }

    private suspend fun stapsgewijs(laatste: Long) {
        val nieuw = lezer.lees(sinds = laatste).map { it.naarItem() }
        val inIndex = dao.alleIds().toHashSet()
        val opTelefoon = lezer.alleIds()
        // weg: verdwenen of in de prullenbak
        val weg = inIndex.filterTo(HashSet()) { it !in opTelefoon }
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
        private const val LEEG_POGINGEN = 4
        private const val LEEG_WACHT_MS = 1_500L
        private const val SLEUTEL_VERSIE = "mediastore_versie"
        private const val SLEUTEL_GENERATIE = "mediastore_generatie"
        private const val SLEUTEL_LEESVERSIE = "leesversie"
        /** 2: ook de plek in video's van Snapchat en van de laptop */
        private const val LEESVERSIE = 2
        // elk blok ververst de open schermen, dus liever weinig grote blokken
        private const val METADATA_BLOK = 500

        @Volatile private var instantie: Indexeerder? = null

        fun van(context: Context): Indexeerder = instantie ?: synchronized(this) {
            instantie ?: Indexeerder(context).also { instantie = it }
        }
    }
}
