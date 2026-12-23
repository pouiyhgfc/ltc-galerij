package nl.ltc.galerij.zoek

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.os.Process
import android.os.SystemClock
import android.util.Log
import android.util.Size
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.cancelChildren
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import nl.ltc.galerij.bewerk.laadFoto
import nl.ltc.galerij.index.IndexDatabase
import nl.ltc.galerij.index.ZoekTaakItem
import nl.ltc.galerij.index.mediaUri
import java.io.DataInputStream
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicInteger

/** zelfde maat als in de rasters: die miniaturen heeft Android vaak al klaarliggen */
private const val FOTO_PX = 512
private const val LANGSTE_TEKST = 4000
private const val BLOK = 20
private const val MEET_STUKS = 40

/** gemeten: pasjes, brieven en bonnen halen 0,12 tot 0,22, gewone foto's blijven onder 0,02 */
private const val DOCUMENT = 0.08f
private const val TAG = "LtcZoek"

/** [bekeken] en [gelezen] van [totaal]: wat erop staat en de tekst. [msPerStuk] hoort bij de stap die nu loopt. */
data class ZoekVoortgang(
    val totaal: Int = 0,
    val bekeken: Int = 0,
    val gelezen: Int = 0,
    val bezig: Boolean = false,
    val msPerStuk: Float? = null,
) {
    val klaar: Boolean get() = totaal > 0 && bekeken >= totaal && gelezen >= totaal
}

/**
 * Bekijkt op de achtergrond alle foto's om er later op te kunnen zoeken. Alles blijft op de telefoon.
 * Nieuwste eerst, en rustig aan: één foto tegelijk op een thread met lage voorrang.
 * Lijkt een foto op een document, dan leest hij de tekst meteen; de tekst op andere foto's komt daarna.
 */
class ZoekIndexeerder private constructor(context: Context) {
    private val app = context.applicationContext
    private val index = IndexDatabase.van(app).dao()
    private val dao = ZoekDatabase.van(app).dao()

    private val rustig = Executors.newSingleThreadExecutor { taak ->
        Thread({
            // net niet "achtergrond", want dan geeft Android bijna geen rekentijd meer
            Process.setThreadPriority(Process.THREAD_PRIORITY_BACKGROUND - 1)
            taak.run()
        }, "zoek")
    }.asCoroutineDispatcher()
    private val scope = CoroutineScope(
        SupervisorJob() + rustig + CoroutineExceptionHandler { _, fout -> Log.w(TAG, "zoekronde mislukt", fout) },
    )

    private val _voortgang = MutableStateFlow(ZoekVoortgang())
    val voortgang: StateFlow<ZoekVoortgang> = _voortgang

    /** loopt op als er iets bij is gekomen, zodat de zoeker weet dat hij opnieuw moet lezen */
    val versie = AtomicInteger()

    private var ronde: Job? = null

    /** richting "foto van een document" min "gewone foto"; gemaakt met het tekstmodel, zie docs/zoeken-onderzoek.md */
    private val tekstachtig by lazy {
        DataInputStream(app.assets.open("tekstachtig.bin").buffered()).use { bron -> FloatArray(VECTOR_LENGTE) { bron.readFloat() } }
    }

    /** Gaat verder waar hij gebleven was. Loopt er al een ronde, dan volgt er daarna nog een. */
    @Synchronized
    fun start(naAfloop: () -> Unit = {}) {
        val vorige = ronde
        ronde = scope.launch {
            vorige?.join()
            werkBij()
        }.also { it.invokeOnCompletion { naAfloop() } }
    }

    @Synchronized
    fun stop() {
        // ook een ronde die nog op een vorige wacht
        scope.coroutineContext.cancelChildren()
        ronde = null
    }

    private suspend fun werkBij() {
        val items = index.zoekTaken()
        val standen = dao.standen().associateBy { it.id }
        val aanwezig = items.mapTo(HashSet(items.size * 2)) { it.id }
        // is de index net leeg (opnieuw inlezen), dan niets weggooien
        if (items.isNotEmpty()) {
            standen.keys.filter { it !in aanwezig }.chunked(500).forEach { dao.verwijder(it) }
        }
        fun stand(item: ZoekTaakItem) = standen[item.id]?.takeIf { it.kenmerk == item.kenmerk }

        val teBekijken = items.filter { stand(it)?.heeftVector != true }
        val teLezen = items.filter { stand(it)?.heeftTekst != true }
        val nogTeDoen = teBekijken.isNotEmpty() || teLezen.isNotEmpty()
        _voortgang.value = ZoekVoortgang(items.size, items.size - teBekijken.size, items.size - teLezen.size, nogTeDoen)
        if (!nogTeDoen) return
        Log.i(TAG, "inlezen begint: ${teBekijken.size} te bekijken, ${teLezen.size} te lezen")
        try {
            val lezer = lazy { TekstLezer(app) }
            try {
                val lijkt = if (teLezen.isEmpty()) HashMap() else tekstachtigheid()
                val alGelezen = HashSet<Long>()
                suspend fun leesDocumenten(uit: List<ZoekTaakItem>) = uit
                    .filter { !it.isVideo && it.id !in alGelezen && (lijkt[it.id] ?: 0f) >= DOCUMENT }
                    .forEach { lees(lezer.value, it, true); alGelezen += it.id }

                // wat nog bekeken moet worden komt zo aan de beurt
                val nieuw = teBekijken.mapTo(HashSet()) { it.id }
                leesDocumenten(teLezen.filter { it.id !in nieuw })
                if (teBekijken.isNotEmpty()) {
                    BeeldModel(app).use { model ->
                        for (blok in teBekijken.chunked(BLOK)) {
                            lijkt += bekijk(model, blok)
                            meet(0) { leesDocumenten(blok) }
                        }
                    }
                }
                wisTempo()
                teLezen.filter { it.id !in alGelezen }.sortedByDescending { lijkt[it.id] ?: 0f }.forEach { item ->
                    meet(1) { lees(lezer.value, item, false) }
                }
            } finally {
                if (lezer.isInitialized()) lezer.value.close()
            }
        } finally {
            Log.i(TAG, "inlezen stopt: ${_voortgang.value.bekeken} bekeken, ${_voortgang.value.gelezen} gelezen")
            _voortgang.value = _voortgang.value.copy(bezig = false, msPerStuk = null)
        }
    }

    /** Hoe sterk een foto op een document of bonnetje lijkt, voor alles wat al bekeken is. */
    private suspend fun tekstachtigheid(): HashMap<Long, Float> {
        val uit = HashMap<Long, Float>()
        var na = Long.MIN_VALUE
        while (true) {
            val blok = dao.vectoren(na, 1000)
            blok.forEach { rij -> uit[rij.id] = past(losseBeelden(rij.vector).first(), tekstachtig) }
            if (blok.size < 1000) return uit
            na = blok.last().id
        }
    }

    /** Geeft per foto hoe sterk hij op een document lijkt. */
    private suspend fun bekijk(model: BeeldModel, blok: List<ZoekTaakItem>): Map<Long, Float> = meet(blok.size) {
        val rijen = blok.map { item ->
            currentCoroutineContext().ensureActive()
            val vector = try {
                beeldenVan(item).fold(ByteArray(0)) { al, beeld -> al + pakIn(model.vector(beeld)) }
            } catch (fout: CancellationException) {
                throw fout
            } catch (fout: Exception) {
                // kapot bestand: overslaan en niet blijven proberen
                Log.w(TAG, "foto ${item.id} niet te bekijken", fout)
                ByteArray(0)
            }
            ZoekRij(item.id, item.kenmerk, vector, null)
        }
        dao.zet(rijen)
        versie.incrementAndGet()
        _voortgang.value = _voortgang.value.let { it.copy(bekeken = it.bekeken + blok.size) }
        rijen.filter { it.vector!!.isNotEmpty() }.associate { it.id to past(losseBeelden(it.vector!!).first(), tekstachtig) }
    }

    private suspend fun lees(lezer: TekstLezer, item: ZoekTaakItem, isDocument: Boolean) {
        currentCoroutineContext().ensureActive()
        // tekst in een video zoeken we niet
        val tekst = if (item.isVideo) "" else try {
            val foto = laadFoto(app.contentResolver, mediaUri(item.id, false), if (isDocument) DOCUMENT_PX else TEKST_PX)
            lezer.lees(foto, isDocument).also { foto.recycle() }
        } catch (fout: CancellationException) {
            throw fout
        } catch (fout: Exception) {
            Log.w(TAG, "tekst op ${item.id} niet te lezen", fout)
            ""
        }
        dao.zetTekst(item.id, normaliseer(tekst).take(LANGSTE_TEKST))
        _voortgang.value = _voortgang.value.let { it.copy(gelezen = it.gelezen + 1) }
    }

    private var gemetenMs = 0L
    private var gemetenStuks = 0

    private fun wisTempo() {
        gemetenMs = 0
        gemetenStuks = 0
        _voortgang.value = _voortgang.value.copy(msPerStuk = null)
    }

    /** Houdt het tempo bij, voor "nog ongeveer ... minuten". Oude metingen tellen steeds minder mee. */
    private suspend fun <T> meet(stuks: Int, werk: suspend () -> T): T {
        val begin = SystemClock.elapsedRealtime()
        val uit = werk()
        gemetenMs += SystemClock.elapsedRealtime() - begin
        gemetenStuks += stuks
        if (gemetenStuks >= MEET_STUKS) {
            Log.i(TAG, "tempo: ${gemetenMs / gemetenStuks} ms per stuk, ${_voortgang.value.bekeken} bekeken, ${_voortgang.value.gelezen} gelezen")
            _voortgang.value = _voortgang.value.copy(msPerStuk = gemetenMs / gemetenStuks.toFloat())
            gemetenMs /= 2
            gemetenStuks /= 2
        }
        return uit
    }

    /** De foto zelf, of bij een video om de paar seconden een beeld. */
    private fun beeldenVan(item: ZoekTaakItem): List<Bitmap> {
        val uri = mediaUri(item.id, item.isVideo)
        val eerste = app.contentResolver.loadThumbnail(uri, Size(FOTO_PX, FOTO_PX), null).leesbaar()
        val aantal = aantalBeelden(item.isVideo, item.duurMs)
        if (aantal <= 1) return listOf(eerste)
        val rest = MediaMetadataRetriever().use { video ->
            video.setDataSource(app, uri)
            val duur = item.duurMs ?: 0L
            (1 until aantal).mapNotNull { k ->
                video.getScaledFrameAtTime(duur * 1000 * k / aantal, MediaMetadataRetriever.OPTION_CLOSEST, FOTO_PX, FOTO_PX)?.leesbaar()
            }
        }
        return listOf(eerste) + rest
    }

    companion object {
        @Volatile private var instantie: ZoekIndexeerder? = null

        fun van(context: Context): ZoekIndexeerder = instantie ?: synchronized(this) {
            instantie ?: ZoekIndexeerder(context).also { instantie = it }
        }
    }
}

/** Elke 5 seconden een beeld, hoogstens 5. */
internal fun aantalBeelden(isVideo: Boolean, duurMs: Long?): Int =
    if (!isVideo || duurMs == null) 1 else (duurMs / 5_000).toInt().coerceIn(1, 5)

/** Een foto in het videogeheugen kan niet op een gewoon canvas getekend worden. */
internal fun Bitmap.leesbaar(): Bitmap =
    if (config == Bitmap.Config.HARDWARE) copy(Bitmap.Config.ARGB_8888, false) else this
