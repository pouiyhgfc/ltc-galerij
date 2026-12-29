package nl.ltc.galerij.dubbel

import nl.ltc.galerij.bewerk.KOPIE_MAP
import nl.ltc.galerij.index.MediaItem
import nl.ltc.galerij.index.effectiefMomentUtc
import nl.ltc.galerij.regels.Verbergregel
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/** Hoe een foto eruitziet, in het klein. */
class Vinger(
    /** dHash van 8 x 8, zoals in de LTC-app op de laptop */
    val hash: Long,
    /** [RASTER] x [RASTER] grijswaarden */
    val raster: ByteArray,
    /** breedte gedeeld door hoogte */
    val verhouding: Float,
)

/** Dezelfde foto, meerdere keren. De beste staat vooraan. */
data class DubbelGroep(
    val items: List<MediaItem>,
    /** alle bestanden zijn van begin tot eind gelijk */
    val precies: Boolean,
    /** wat ook als exact dezelfde inhoud in deze groep blijft staan, dus zonder nadenken weg kan */
    val kopieen: Set<Long>,
)

const val RASTER = 32

/** zoals op de laptop: echte paren 0-3 */
private const val HASH_AFSTAND = 3

/** gemeten: verkleind en door WhatsApp geperst hooguit 1,2; andere tekst op dezelfde foto 2,9 */
private const val GRIJS_VERSCHIL = 1.5f

/** mist, een muur of een zwarte foto: daar is te weinig op te zien om zeker te zijn */
private const val KLEINSTE_CONTRAST = 10f
private const val UUR_MS = 3_600_000L
private val WHATSAPP = Regex("-WA\\d+")

/** [grijs]: de foto als [breedte] x [hoogte] grijswaarden van 0 tot 255. */
fun maakVinger(grijs: FloatArray, breedte: Int, hoogte: Int): Vinger {
    val klein = verklein(grijs, breedte, hoogte, 9, 8)
    var hash = 0L
    for (y in 0 until 8) for (x in 0 until 8) {
        hash = (hash shl 1) or (if (klein[y * 9 + x] > klein[y * 9 + x + 1]) 1L else 0L)
    }
    val raster = verklein(grijs, breedte, hoogte, RASTER, RASTER)
    return Vinger(hash, ByteArray(raster.size) { (raster[it] + 0.5f).toInt().coerceIn(0, 255).toByte() }, breedte / hoogte.toFloat())
}

/** Gemiddelde per vak, waarbij een punt op de rand naar verhouding meetelt. */
private fun verklein(bron: FloatArray, breedte: Int, hoogte: Int, naarB: Int, naarH: Int): FloatArray {
    val rijen = FloatArray(naarB * hoogte)
    for (y in 0 until hoogte) for (x in 0 until naarB) {
        rijen[y * naarB + x] = gemiddelde(x, breedte, naarB) { bron[y * breedte + it] }
    }
    return FloatArray(naarB * naarH) { i -> gemiddelde(i / naarB, hoogte, naarH) { rijen[it * naarB + i % naarB] } }
}

private inline fun gemiddelde(vak: Int, lengte: Int, vakken: Int, waarde: (Int) -> Float): Float {
    val van = vak * lengte / vakken.toFloat()
    val tot = (vak + 1) * lengte / vakken.toFloat()
    var som = 0f
    var gewicht = 0f
    for (i in van.toInt()..min(lengte - 1, tot.toInt())) {
        val deel = min(tot, i + 1f) - max(van, i.toFloat())
        if (deel > 0f) {
            som += waarde(i) * deel
            gewicht += deel
        }
    }
    return if (gewicht > 0f) som / gewicht else 0f
}

fun zelfdeBeeld(a: Vinger, b: Vinger): Boolean {
    if (java.lang.Long.bitCount(a.hash xor b.hash) > HASH_AFSTAND) return false
    if (abs(a.verhouding - b.verhouding) > 0.015f * a.verhouding) return false
    var verschil = 0
    var som = 0L
    var kwadraat = 0L
    for (i in a.raster.indices) {
        val punt = a.raster[i].toInt() and 0xFF
        verschil += abs(punt - (b.raster[i].toInt() and 0xFF))
        som += punt
        kwadraat += punt * punt
    }
    val aantal = a.raster.size.toFloat()
    val gemiddeld = som / aantal
    val contrast = sqrt(max(0f, kwadraat / aantal - gemiddeld * gemiddeld))
    return verschil / aantal <= GRIJS_VERSCHIL && contrast >= KLEINSTE_CONTRAST
}

private val MediaItem.vanApp: Boolean get() = verborgen || WHATSAPP.containsMatchIn(naam)
private val MediaItem.inBibliotheek: Boolean
    get() = map == Verbergregel.BIBLIOTHEEK || map.startsWith("${Verbergregel.BIBLIOTHEEK}/")

/** Schermafbeeldingen lijken bijna allemaal op elkaar, en een bewerkte kopie is met opzet gemaakt. */
fun MediaItem.opBeeldVergelijken(): Boolean =
    !isVideo && !naam.startsWith("Screenshot", ignoreCase = true) && !map.contains("screenshot", ignoreCase = true) &&
        !map.endsWith(KOPIE_MAP)

/** Kort na elkaar gemaakt is een andere foto, hoe gelijk hij ook is. Bij WhatsApp zegt de tijd niets. */
internal fun tijdPast(a: MediaItem, b: MediaItem): Boolean {
    if (a.vanApp || b.vanApp) return true
    val verschil = abs(a.effectiefMomentUtc - b.effectiefMomentUtc)
    return when {
        verschil == 0L -> true
        // de ene kopie weet de milliseconden nog, de andere niet
        verschil < 1_000L -> a.effectiefMomentUtc % 1_000L == 0L || b.effectiefMomentUtc % 1_000L == 0L
        else -> verschil >= UUR_MS
    }
}

/** De plek in de Fotobibliotheek blijft, want die houdt de laptop bij. Daarna de oudste. */
private val BESTE_KOPIE = compareByDescending<MediaItem> { it.inBibliotheek }.thenBy { it.vanApp }.thenBy { it.id }

/** De scherpste blijft; is dat gelijk, dan die met een plek erin, en daarna die in de Fotobibliotheek. */
private val BESTE_FOTO = compareByDescending<MediaItem> { it.breedte.toLong() * it.hoogte }
    .thenByDescending { it.lat != null }
    .thenByDescending { it.inBibliotheek }
    .thenBy { it.vanApp }
    .thenByDescending { it.grootte }
    .thenBy { it.id }

/**
 * [inhoud]: controlegetal van het hele bestand, alleen nodig bij gelijke grootte. De grootste winst komt vooraan.
 */
fun zoekGroepen(items: List<MediaItem>, inhoud: Map<Long, String>, vingers: Map<Long, Vinger>): List<DubbelGroep> {
    // eerst wat precies gelijk is, daarna telt daarvan alleen de beste nog mee
    val kopieen = items.groupBy { inhoud[it.id] ?: "los ${it.id}" }.values.map { it.sortedWith(BESTE_KOPIE) }
    val rest = kopieen.sortedWith(compareBy(BESTE_FOTO) { it.first() }).toMutableList()
    val opBeeld = rest.map { groep -> groep.first().takeIf { it.opBeeldVergelijken() }?.let { vingers[it.id] } }
    val gehad = BooleanArray(rest.size)
    val uit = ArrayList<DubbelGroep>()
    for (i in rest.indices) {
        if (gehad[i]) continue
        val samen = arrayListOf(rest[i])
        val vinger = opBeeld[i]
        if (vinger != null) {
            // steeds met de beste vergelijken, anders rijgt een reeks zich langzaam aaneen
            for (j in i + 1 until rest.size) {
                val ander = opBeeld[j]
                if (gehad[j] || ander == null) continue
                if (zelfdeBeeld(vinger, ander) && tijdPast(rest[i].first(), rest[j].first())) {
                    gehad[j] = true
                    samen += rest[j]
                }
            }
        }
        val alles = samen.flatten()
        if (alles.size > 1) {
            uit += DubbelGroep(alles, samen.size == 1, samen.flatMap { it.drop(1) }.mapTo(HashSet()) { it.id })
        }
    }
    return uit.sortedByDescending { groep -> groep.items.drop(1).sumOf { it.grootte } }
}

/** Wat er aangevinkt staat om weg te gooien. [keuze] is wat de gebruiker zelf heeft aangetikt; er blijft er altijd één over. */
fun aangevinkt(groepen: List<DubbelGroep>, keuze: Map<Long, Boolean>): Set<Long> {
    val uit = HashSet<Long>()
    for (groep in groepen) {
        val weg = groep.items.filter { keuze[it.id] ?: (it.id in groep.kopieen) }
        val blijft = if (weg.size == groep.items.size) groep.items.first().id else null
        weg.mapNotNullTo(uit) { item -> item.id.takeIf { it != blijft } }
    }
    return uit
}

/**
 * Wat 'Alles aan' aanvinkt: alles behalve de beste. Heeft die geen plek, dan blijft een versie die er wel een heeft ook
 * staan, anders raakt de plek ongemerkt kwijt.
 */
fun mindere(groep: DubbelGroep): Set<Long> {
    val beste = groep.items.first()
    return groep.items.drop(1)
        .filter { it.id in groep.kopieen || it.lat == null || beste.lat != null }
        .mapTo(HashSet()) { it.id }
}

/** Een tik op [id]. Is hij de laatste die overbleef, dan blijft de beste van de andere. Geeft de nieuwe keuze voor de groep. */
fun wissel(groep: DubbelGroep, weg: Set<Long>, id: Long): Map<Long, Boolean> {
    val nu = groep.items.associate { it.id to (it.id in weg) }.toMutableMap()
    val wordtWeg = nu[id] != true
    nu[id] = wordtWeg
    if (wordtWeg && nu.values.all { it }) groep.items.firstOrNull { it.id != id }?.let { nu[it.id] = false }
    return nu
}
