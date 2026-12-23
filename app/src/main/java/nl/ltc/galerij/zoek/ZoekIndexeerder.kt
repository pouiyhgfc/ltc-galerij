package nl.ltc.galerij.zoek

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.os.Process
import android.util.Log
import android.util.Size
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import nl.ltc.galerij.bewerk.laadFoto
import nl.ltc.galerij.index.IndexDatabase
import nl.ltc.galerij.index.ZoekTaakItem
import nl.ltc.galerij.index.mediaUri
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicInteger

/** zelfde maat als in de rasters: die miniaturen heeft Android vaak al klaarliggen */
private const val FOTO_PX = 512
private const val LANGSTE_TEKST = 4000
private const val BLOK = 20
private const val TAG = "LtcZoek"

/** [bekeken] en [gelezen] van [totaal]: eerst wat erop staat, daarna de tekst. */
data class ZoekVoortgang(val totaal: Int = 0, val bekeken: Int = 0, val gelezen: Int = 0) {
    val klaar: Boolean get() = bekeken >= totaal && gelezen >= totaal
}

/**
 * Bekijkt op de achtergrond alle foto's om er later op te kunnen zoeken. Alles blijft op de telefoon.
 * Nieuwste eerst, en rustig aan: één foto tegelijk op een thread met lage voorrang.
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
        ronde?.cancel()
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
        _voortgang.value = ZoekVoortgang(items.size, items.size - teBekijken.size, items.size - teLezen.size)
        if (teBekijken.isNotEmpty()) bekijk(teBekijken)
        if (teLezen.isNotEmpty()) leesTeksten(teLezen)
    }

    private suspend fun bekijk(items: List<ZoekTaakItem>) {
        BeeldModel(app).use { model ->
            for (blok in items.chunked(BLOK)) {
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
                    // tekst in een video zoeken we niet
                    ZoekRij(item.id, item.kenmerk, vector, if (item.isVideo) "" else null)
                }
                dao.zet(rijen)
                versie.incrementAndGet()
                _voortgang.value = _voortgang.value.let { it.copy(bekeken = it.bekeken + blok.size) }
            }
        }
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
                video.getScaledFrameAtTime(duur * 1000 * k / aantal, MediaMetadataRetriever.OPTION_CLOSEST_SYNC, FOTO_PX, FOTO_PX)?.leesbaar()
            }
        }
        fun kleur(b: Bitmap) = Integer.toHexString(Bitmap.createScaledBitmap(b, 1, 1, true).getPixel(0, 0))
        Log.w(TAG, "FILM ${item.naam} aantal=$aantal rest=${rest.size} ${eerste.width}x${eerste.height} ${rest.map { "${it.width}x${it.height} ${kleur(it)}" }} eerste=${kleur(eerste)}")
        return listOf(eerste) + rest
    }

    private suspend fun leesTeksten(items: List<ZoekTaakItem>) {
        TekstLezer(app).use { lezer ->
            for (item in items) {
                currentCoroutineContext().ensureActive()
                if (!item.isVideo) {
                    val tekst = try {
                        lezer.lees(laadFoto(app.contentResolver, mediaUri(item.id, false), TEKST_PX))
                    } catch (fout: CancellationException) {
                        throw fout
                    } catch (fout: Exception) {
                        Log.w(TAG, "tekst op ${item.id} niet te lezen", fout)
                        ""
                    }
                    if (tekst.isNotBlank()) Log.w(TAG, "GELEZEN ${item.naam}: $tekst")
                    dao.zetTekst(item.id, normaliseer(tekst).take(LANGSTE_TEKST))
                }
                _voortgang.value = _voortgang.value.let { it.copy(gelezen = it.gelezen + 1) }
            }
        }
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
