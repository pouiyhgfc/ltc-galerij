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
import nl.ltc.galerij.laptop.Laptop
import nl.ltc.galerij.laptop.vulAan
import nl.ltc.galerij.tijd.LuiTimeshapeZoeker
import nl.ltc.galerij.tijd.MetadataLezer
import nl.ltc.galerij.tijd.RuweMetadata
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
    private val laptop = Laptop.van(app)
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

    /** Er is een nieuwe lijst van de laptop: een ronde die al liep kent die nog niet. */
    suspend fun metNieuweLijst() {
        metadataJob?.cancelAndJoin()
        bijwerken()
    }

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
                val lijst = laptop.lijst()
                fun uitkomst(taak: MetadataTaak, ruw: RuweMetadata): MetadataBijwerking {
                    val resultaat = bepaalTijd(
                        isVideo = taak.isVideo,
                        huidigeMomentUtc = taak.momentUtc,
                        meta = ruw,
                        zoekTijdzone = zoeker::zoek,
                    )
                    return MetadataBijwerking(
                        id = taak.id,
                        generatie = taak.generatie,
                        opnameMomentUtc = resultaat.momentUtc.takeIf { it != taak.momentUtc },
                        tijdzoneId = resultaat.tijdzoneId,
                        lat = resultaat.lat,
                        lon = resultaat.lon,
                        // zonder tijdzones is de tijd van een foto met een plek nog niet zeker
                        klaar = !(zoeker.teZwaar && resultaat.lat != null && resultaat.tijdzoneId == null),
                    )
                }
                fun vanLaptop(taak: MetadataTaak) = lijst?.zoek(taak.map, taak.naam, taak.grootte)?.alsMetadata(taak.isVideo)

                // wat al gelezen is en geen plek had, maar volgens de laptop wel: dat hoeft niet opnieuw uit het bestand
                if (lijst != null) {
                    dao.gelezenZonderPlek(lijst.map, "${lijst.map}/")
                        .mapNotNull { taak -> vanLaptop(taak)?.takeIf { it.lat != null }?.let { uitkomst(taak, it) } }
                        .chunked(METADATA_BLOK).forEach { dao.zetMetadataBlok(it) }
                }
                // niet te openen: deze ronde overslaan, de volgende keer opnieuw
                val mislukt = HashSet<Long>()
                while (true) {
                    val taken = dao.nogTeLezen(METADATA_BLOK + mislukt.size).filter { it.id !in mislukt }
                    if (taken.isEmpty()) break
                    val bijwerkingen = coroutineScope {
                        taken.map { taak ->
                            async<Pair<Long, MetadataBijwerking?>>(metadataDispatcher) {
                                try {
                                    val zelf = metadataLezer.lees(taak.id, taak.isVideo, taak.mime)
                                    taak.id to vulAan(zelf, vanLaptop(taak))?.let { uitkomst(taak, it) }
                                } catch (fout: OutOfMemoryError) {
                                    // de tijdzones nemen veruit het meeste in; zonder gaat het lezen gewoon door
                                    Log.w(TAG, "geheugen vol, verder zonder tijdzones", fout)
                                    zoeker.laatLos()
                                    taak.id to null
                                }
                            }
                        }.awaitAll()
                    }
                    bijwerkingen.filter { it.second?.klaar != true }.mapTo(mislukt) { it.first }
                    dao.zetMetadataBlok(bijwerkingen.mapNotNull { it.second })
                }
                laptop.controleer(dao)
            } catch (fout: SecurityException) {
                Log.w(TAG, "geen toegang tijdens metadata-ronde", fout)
            } finally {
                _metadataBezig.value = false
            }
        }
    }

    private suspend fun stapsgewijs(laatste: Long) {
        var nieuw = lezer.lees(sinds = laatste).map { it.naarItem() }
        val inIndex = dao.alleIds().toHashSet()
        val opTelefoon = lezer.alleIds()
        // weg: verdwenen of in de prullenbak
        val weg = inIndex.filterTo(HashSet()) { it !in opTelefoon }
        // vangnet: iets wat Android wel heeft en de index niet, en dat niet als nieuw gemeld werd
        val gemist = opTelefoon - inIndex - nieuw.mapTo(HashSet()) { it.id }
        if (gemist.isNotEmpty()) {
            Log.w(TAG, "${gemist.size} gemist, alles opnieuw vergelijken")
            nieuw = nieuw + lezer.lees().map { it.naarItem() }.filter { it.id in gemist }
        }
        if (nieuw.isEmpty() && weg.isEmpty()) return

        val bestaand = HashMap<Long, MediaItem>()
        nieuw.map { it.id }.filter { it in inIndex }.chunked(500).forEach { blok ->
            dao.bestaandeOpIds(blok).forEach { bestaand[it.id] = it }
        }
        val bijgewerkt = nieuw.map { behoudGegevens(it, bestaand[it.id]) }

        // ook de oude map van verplaatste of verwijderde items opnieuw tellen
        val geraakt = bijgewerkt.mapTo(HashSet()) { it.map }
        bestaand.values.forEach { geraakt += it.map }
        weg.chunked(500).forEach { geraakt += dao.mappenVan(it) }
        dao.werkBij(bijgewerkt, weg.toList(), geraakt)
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
        /** 2: ook de plek in video's van Snapchat en van de laptop. 3: ook in foto's met een foutje in de EXIF */
        private const val LEESVERSIE = 3
        // elk blok ververst de open schermen, dus liever weinig grote blokken
        private const val METADATA_BLOK = 500

        @Volatile private var instantie: Indexeerder? = null

        fun van(context: Context): Indexeerder = instantie ?: synchronized(this) {
            instantie ?: Indexeerder(context).also { instantie = it }
        }
    }
}

/** Behoudt datum, tijdzone en plek wanneer een bestaand bestand alleen naar een andere map is verplaatst. */
internal fun behoudGegevens(nieuw: MediaItem, oud: MediaItem?): MediaItem {
    if (oud == null || oud.map == nieuw.map) return nieuw
    if (oud.naam != nieuw.naam || oud.grootte != nieuw.grootte || oud.isVideo != nieuw.isVideo) return nieuw
    return nieuw.copy(
        momentUtc = oud.momentUtc,
        opnameMomentUtc = oud.opnameMomentUtc,
        tijdzoneId = oud.tijdzoneId,
        lat = oud.lat,
        lon = oud.lon,
        metadataGelezen = oud.metadataGelezen,
    )
}
