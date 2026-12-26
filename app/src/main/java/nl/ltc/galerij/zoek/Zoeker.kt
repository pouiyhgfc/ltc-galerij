package nl.ltc.galerij.zoek

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.util.LruCache
import android.util.Size
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import nl.ltc.galerij.bewerk.laadFoto
import nl.ltc.galerij.index.IndexDatabase
import nl.ltc.galerij.index.MediaItem
import nl.ltc.galerij.index.effectiefMomentUtc
import nl.ltc.galerij.index.opnameZone
import nl.ltc.galerij.index.uri
import nl.ltc.galerij.ui.kaart.LandZoeker
import nl.ltc.galerij.ui.kaart.landNaam
import java.time.Instant

private const val MEESTE_OP_FOTO = 300
private const val MEESTE_VERGELIJKBAAR = 90
private const val VERGELIJKBAAR = 0.75f
private const val SCHERMAFBEELDING_MAP = "screenshot"

/** Een foto om vergelijkbare foto's bij te zoeken. */
sealed interface Voorbeeld {
    data class Eigen(val id: Long) : Voorbeeld
    data class Gekozen(val uri: Uri) : Voorbeeld
}

data class ZoekResultaat(
    /** alleen filters, of het woord staat in de naam, de map of als tekst op de foto; nieuwste eerst */
    val gevonden: List<MediaItem> = emptyList(),
    /** wat er op de foto te zien is, beste eerst */
    val opFoto: List<MediaItem> = emptyList(),
    /** bij een los jaartal: foto's waar dat getal op staat */
    val jaarOpFoto: List<MediaItem> = emptyList(),
) {
    val isLeeg: Boolean get() = gevonden.isEmpty() && opFoto.isEmpty() && jaarOpFoto.isEmpty()

    /** op de volgorde van het scherm */
    val ids: List<Long> get() = (jaarOpFoto + gevonden + opFoto).map { it.id }
}

class Zoeker private constructor(context: Context) {
    private val app = context.applicationContext
    private val index = IndexDatabase.van(app).dao()
    private val dao = ZoekDatabase.van(app).dao()
    private val indexeerder = ZoekIndexeerder.van(app)
    private val slot = Mutex()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    private var tekstModel: TekstModel? = null

    /** eerder gezochte woorden: het uitrekenen is het traagste stuk */
    private val tekstVectoren = LruCache<String, FloatArray>(60)
    private val landNamen = HashMap<String, String>()
    private val mapGenoemd = HashMap<Pair<String, String>, Boolean>()
    private var vectoren: Vectoren? = null
    private var vectorenVersie = -1

    /** ids van het laatste resultaat, voor bladeren in de viewer */
    @Volatile var laatsteIds: List<Long> = emptyList()
        private set

    suspend fun zoek(vraag: ZoekVraag, voorbeeld: Voorbeeld?): ZoekResultaat = withContext(Dispatchers.Default) {
        slot.withLock {
            val kandidaten = index.alleItems().filter { past(it, vraag) }
            val resultaat = when {
                voorbeeld != null -> ZoekResultaat(opFoto = vergelijkbaar(voorbeeld, kandidaten))
                vraag.isLeeg -> ZoekResultaat()
                vraag.tekst.isBlank() -> {
                    val opFoto = vraag.jaarOpFoto?.let { opTekst(it, index.alleItems(), alleenOpFoto = true) }.orEmpty()
                    val al = opFoto.mapTo(HashSet()) { it.id }
                    ZoekResultaat(gevonden = kandidaten.filter { it.id !in al }, jaarOpFoto = opFoto)
                }
                else -> {
                    val gevonden = opTekst(vraag.tekst, kandidaten)
                    val al = gevonden.mapTo(HashSet()) { it.id }
                    val teZien = if (vraag.alleenCijfers) emptyList() else opFoto(vraag, kandidaten.filter { it.id !in al })
                    ZoekResultaat(gevonden, teZien)
                }
            }
            laatsteIds = resultaat.ids
            resultaat
        }
    }

    private fun past(item: MediaItem, vraag: ZoekVraag): Boolean {
        if (vraag.map != null && item.map != vraag.map) return false
        if (vraag.soort != null) {
            val scherm = !item.isVideo &&
                (item.map.contains(SCHERMAFBEELDING_MAP, ignoreCase = true) || item.naam.startsWith(SCHERMAFBEELDING_MAP, ignoreCase = true))
            val goed = when (vraag.soort) {
                Soort.FOTO -> !item.isVideo && !scherm
                Soort.VIDEO -> item.isVideo
                Soort.SCHERMAFBEELDING -> scherm
            }
            if (!goed) return false
        }
        if (vraag.periode != null || vraag.maand != null) {
            val dag = Instant.ofEpochMilli(item.effectiefMomentUtc).atZone(item.opnameZone()).toLocalDate()
            if (vraag.maand != null && dag.monthValue != vraag.maand) return false
            if (vraag.periode != null && (dag < vraag.periode.van || dag > vraag.periode.tot)) return false
        }
        if (vraag.plaats != null) {
            val goed = opPlek(item, vraag.plaats.naam) { lat, lon -> vraag.plaats.dichtbij(lat, lon) }
            if (!goed) return false
        }
        if (vraag.land != null) {
            val naam = landNamen.getOrPut(vraag.land) { landNaam(vraag.land) }
            val goed = opPlek(item, naam) { lat, lon -> LandZoeker.van(app).zoek(lat, lon) == vraag.land }
            if (!goed) return false
        }
        return true
    }

    /** Op de locatie van de foto; heeft hij die niet, dan telt een map die naar [plek] heet. */
    private fun opPlek(item: MediaItem, plek: String, klopt: (Double, Double) -> Boolean): Boolean {
        val lat = item.lat
        val lon = item.lon
        if (lat != null && lon != null) return klopt(lat, lon)
        return mapGenoemd.getOrPut(plek to item.map) { mapNoemt(item.map, plek) }
    }

    /** In de naam, de mapnaam of als tekst op de foto. */
    private suspend fun opTekst(tekst: String, kandidaten: List<MediaItem>, alleenOpFoto: Boolean = false): List<MediaItem> {
        val woorden = normaliseer(tekst).split(' ').filter { it.isNotEmpty() }
        val langste = woorden.maxByOrNull { it.length }?.replace("%", "")?.replace("_", "").orEmpty()
        val opFoto = if (langste.isEmpty()) emptyMap() else dao.metTekst(langste).associate { it.id to it.tekst }
        if (alleenOpFoto) return kandidaten.filter { bevatAlles(opFoto[it.id].orEmpty(), woorden) }
        val mapNamen = HashMap<String, String>()
        fun naamEnMap(item: MediaItem) = normaliseer(item.naam) + " " +
            mapNamen.getOrPut(item.map) { normaliseer(item.map.removePrefix("/storage/emulated/0/").replace('/', ' ')) }
        val precies = kandidaten.filter { bevatAlles("${naamEnMap(it)} ${opFoto[it.id].orEmpty()}", woorden) }

        // namen worden niet altijd foutloos gelezen; bij gewone woorden zou dit te veel onzin geven
        val namen = woorden.filterTo(HashSet()) { w -> w.length >= KORTSTE_MET_FOUT && w.all { it.isLetter() } && !model().kent(w) }
        if (namen.isEmpty()) return precies
        val al = precies.mapTo(HashSet()) { it.id }
        val teksten = dao.alleTeksten().associate { it.id to it.tekst }
        return precies + kandidaten.filter { item ->
            val gelezen = teksten[item.id]
            gelezen != null && item.id !in al && woorden.all { w ->
                (w in namen && lijktErop(gelezen, w)) || bevatAlles("${naamEnMap(item)} $gelezen", listOf(w))
            }
        }
    }

    private fun model(): TekstModel = tekstModel ?: TekstModel(app).also { tekstModel = it }

    private suspend fun opFoto(vraag: ZoekVraag, kandidaten: List<MediaItem>): List<MediaItem> {
        val alle = leesVectoren()
        if (alle.ids.isEmpty()) return emptyList()
        val scores = alle.scores(tekstVector(vraag.tekst))
        val weg = if (vraag.zonder.isEmpty()) null else teVermijden(alle.scores(tekstVector(vraag.zonder)))
        val opId = kandidaten.associateBy { it.id }
        return kiesBeste(scores) { alle.ids[it] in opId && weg?.get(it) != true }.take(MEESTE_OP_FOTO).mapNotNull { opId[alle.ids[it]] }
    }

    private fun tekstVector(tekst: String): FloatArray = tekstVectoren[tekst] ?: run {
        model().vector(tekst).also { tekstVectoren.put(tekst, it) }
    }

    private suspend fun vergelijkbaar(voorbeeld: Voorbeeld, kandidaten: List<MediaItem>): List<MediaItem> {
        val alle = leesVectoren()
        val vector = when (voorbeeld) {
            is Voorbeeld.Eigen -> alle.uitgepakt(voorbeeld.id) ?: index.item(voorbeeld.id)?.let { item ->
                bekijkNu { app.contentResolver.loadThumbnail(item.uri, Size(512, 512), null).leesbaar() }
            }
            is Voorbeeld.Gekozen -> bekijkNu { laadFoto(app.contentResolver, voorbeeld.uri, 512) }
        } ?: return emptyList()
        val scores = alle.scores(vector)
        val opId = kandidaten.associateBy { it.id }
        val zelf = (voorbeeld as? Voorbeeld.Eigen)?.id
        return scores.indices
            .filter { scores[it] > VERGELIJKBAAR && alle.ids[it] != zelf && alle.ids[it] in opId }
            .sortedByDescending { scores[it] }
            .take(MEESTE_VERGELIJKBAAR)
            .mapNotNull { opId[alle.ids[it]] }
    }

    private suspend fun bekijkNu(foto: suspend () -> Bitmap): FloatArray {
        val bitmap = foto()
        return BeeldModel(app).use { it.vector(bitmap) }
    }

    private suspend fun leesVectoren(): Vectoren {
        val versie = indexeerder.versie.get()
        vectoren?.let { if (vectorenVersie == versie) return it }
        val rijen = ArrayList<VectorRij>()
        while (true) {
            val blok = dao.vectoren(rijen.lastOrNull()?.id ?: Long.MIN_VALUE, 2000)
            rijen += blok
            if (blok.size < 2000) break
        }
        return Vectoren(LongArray(rijen.size) { rijen[it].id }, rijen.map { losseBeelden(it.vector) }).also {
            vectoren = it
            vectorenVersie = versie
        }
    }

    /** Alvast laden als het zoekscherm opengaat, dan komt het eerste resultaat sneller. */
    fun warmOp() {
        scope.launch {
            slot.withLock {
                model()
                leesVectoren()
            }
        }
    }

    /** Het tekstmodel kost geheugen; weg ermee als het zoekscherm dichtgaat. */
    fun sluit() {
        scope.launch {
            slot.withLock {
                tekstModel?.close()
                tekstModel = null
                vectoren = null
            }
        }
    }

    companion object {
        @Volatile private var instantie: Zoeker? = null

        fun van(context: Context): Zoeker = instantie ?: synchronized(this) {
            instantie ?: Zoeker(context).also { instantie = it }
        }
    }
}
