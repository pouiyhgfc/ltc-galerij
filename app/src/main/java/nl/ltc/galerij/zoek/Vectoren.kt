package nl.ltc.galerij.zoek

import java.nio.ByteBuffer
import kotlin.math.abs
import kotlin.math.sqrt

/** zo veel getallen geeft het model per beeld */
const val VECTOR_LENGTE = 768

/** Een beeldvector als één byte per getal plus een schaal: 772 bytes in plaats van 3 kB. */
fun pakIn(vector: FloatArray): ByteArray {
    val hoogste = vector.maxOf { abs(it) }.coerceAtLeast(1e-6f)
    val schaal = hoogste / 127f
    val uit = ByteBuffer.allocate(vector.size + 4)
    vector.forEach { uit.put(Math.round(it / schaal).toByte()) }
    uit.putFloat(schaal)
    return uit.array()
}

/** Knipt een rij uit de database in losse beelden: een foto heeft er één, een video meer. */
fun losseBeelden(rij: ByteArray): List<ByteArray> =
    List(rij.size / (VECTOR_LENGTE + 4)) { rij.copyOfRange(it * (VECTOR_LENGTE + 4), (it + 1) * (VECTOR_LENGTE + 4)) }

/** Hoe goed een ingepakt beeld bij [vector] past. */
fun past(beeld: ByteArray, vector: FloatArray): Float {
    var som = 0f
    for (i in vector.indices) som += vector[i] * beeld[i]
    return som * ByteBuffer.wrap(beeld).getFloat(beeld.size - 4)
}

/** Alle beeldvectoren in het geheugen; [beelden] heeft per id een of meer beelden. */
class Vectoren(val ids: LongArray, private val beelden: List<List<ByteArray>>) {
    private val schalen = beelden.map { rij -> FloatArray(rij.size) { ByteBuffer.wrap(rij[it]).getFloat(rij[it].size - 4) } }

    /** Hoe goed elke foto bij [vector] past; ongeveer -1 tot 1. Bij een video telt het beste beeld. */
    fun scores(vector: FloatArray): FloatArray = FloatArray(ids.size) { rij ->
        var beste = -1f
        beelden[rij].forEachIndexed { k, b ->
            var som = 0f
            for (i in vector.indices) som += vector[i] * b[i]
            beste = maxOf(beste, som * schalen[rij][k])
        }
        beste
    }

    /** Het eerste beeld van [id], om vergelijkbare foto's te zoeken. */
    fun uitgepakt(id: Long): FloatArray? {
        val rij = ids.indexOf(id)
        if (rij < 0) return null
        val b = beelden[rij].firstOrNull() ?: return null
        return FloatArray(b.size - 4) { b[it] * schalen[rij][0] }
    }
}

// Gemeten met 1500 foto's en 58 Nederlandse zoekwoorden: ongeveer 85% van wat getoond wordt is raak, en bij iets
// wat er niet is blijft het leeg. Zie docs/zoeken-onderzoek.md.
private const val BOVEN_GEMIDDELD = 2.5f
private const val ONDER_BESTE = 0.05f
private const val MINSTENS = 0.08f

/** onder dit aantal foto's zegt het gemiddelde te weinig */
private const val GENOEG_FOTOS = 100

/**
 * Plekken van de foto's die goed genoeg bij de zoektekst passen, de beste eerst.
 * Gemiddelde en spreiding komen van alle foto's; [telt] zegt welke door de filters komen.
 */
fun kiesBeste(scores: FloatArray, telt: (Int) -> Boolean): List<Int> {
    val kandidaten = scores.indices.filter(telt)
    if (kandidaten.isEmpty()) return emptyList()
    val gemiddeld = scores.average().toFloat()
    val spreiding = sqrt(scores.sumOf { ((it - gemiddeld) * (it - gemiddeld)).toDouble() } / scores.size).toFloat()
    val beste = kandidaten.maxOf { scores[it] }
    val grens = maxOf(
        MINSTENS,
        beste - ONDER_BESTE,
        if (scores.size >= GENOEG_FOTOS) gemiddeld + BOVEN_GEMIDDELD * spreiding else 0f,
    )
    return kandidaten.filter { scores[it] >= grens }.sortedByDescending { scores[it] }
}

/** Welke foto's juist wél passen bij wat er niet op mag staan ("zonder mensen"); liever iets te veel eruit. */
fun teVermijden(scores: FloatArray): BooleanArray {
    val gemiddeld = scores.average().toFloat()
    val spreiding = sqrt(scores.sumOf { ((it - gemiddeld) * (it - gemiddeld)).toDouble() } / maxOf(1, scores.size)).toFloat()
    return BooleanArray(scores.size) { scores[it] > gemiddeld + VERMIJD * spreiding }
}

private const val VERMIJD = 1f
