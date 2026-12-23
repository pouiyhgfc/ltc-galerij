package nl.ltc.galerij.zoek

import java.nio.ByteBuffer
import kotlin.math.abs
import kotlin.math.sqrt

/** Een beeldvector als één byte per getal plus een schaal: 516 bytes per foto in plaats van 2 kB. */
fun pakIn(vector: FloatArray): ByteArray {
    val hoogste = vector.maxOf { abs(it) }.coerceAtLeast(1e-6f)
    val schaal = hoogste / 127f
    val uit = ByteBuffer.allocate(vector.size + 4)
    vector.forEach { uit.put(Math.round(it / schaal).toByte()) }
    uit.putFloat(schaal)
    return uit.array()
}

/** Alle beeldvectoren in het geheugen. */
class Vectoren(val ids: LongArray, private val bytes: Array<ByteArray>) {
    private val schalen = FloatArray(bytes.size) { ByteBuffer.wrap(bytes[it]).getFloat(bytes[it].size - 4) }

    /** Hoe goed elke foto bij [vector] past; ongeveer -1 tot 1. */
    fun scores(vector: FloatArray): FloatArray = FloatArray(ids.size) { rij ->
        val b = bytes[rij]
        var som = 0f
        for (i in vector.indices) som += vector[i] * b[i]
        som * schalen[rij]
    }

    fun uitgepakt(id: Long): FloatArray? {
        val rij = ids.indexOf(id)
        if (rij < 0) return null
        return FloatArray(bytes[rij].size - 4) { bytes[rij][it] * schalen[rij] }
    }
}

// Grenzen gemeten met 1500 COCO-foto's en 60 Nederlandse zoekwoorden: ongeveer 3 van de 4 getoonde foto's zijn raak.
private const val BOVEN_GEMIDDELD = 2.5f
private const val ONDER_BESTE = 0.07f
private const val MINSTENS = 0.2f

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
        if (scores.size >= GENOEG_FOTOS) minOf(gemiddeld + BOVEN_GEMIDDELD * spreiding, beste - ONDER_BESTE / 2) else 0f,
    )
    return kandidaten.filter { scores[it] >= grens }.sortedByDescending { scores[it] }
}
