package nl.ltc.bestanden.kern

import java.io.File

/** Een plek met bestanden: het geheugen van de telefoon of een USB-stick. */
data class Opslag(
    val id: String,
    val naam: String,
    val wortel: File,
    /** Namen die eindigen op een punt of spatie mogen hier niet. */
    val isFat: Boolean = false,
    /** Grootste bestand dat past, als dat bekend is. */
    val maxBestand: Long = Long.MAX_VALUE,
    val verwijderbaar: Boolean = false,
)

interface Opslagen {
    fun alle(): List<Opslag>

    /** De opslag waar dit bestand op staat: de langste wortel die past. */
    fun van(bestand: File): Opslag? {
        val pad = bestand.absolutePath
        return alle().filter { pad.ligtIn(it.wortel.absolutePath) }.maxByOrNull { it.wortel.absolutePath.length }
    }
}

/** Eigen mappen en bestanden van de app, nooit zichtbaar in een lijst. */
const val PRULLENBAK_MAP = ".LTC-Prullenbak"
const val TIJDELIJK_BEGIN = ".ltc-tmp-"

fun isEigenBestand(naam: String) = naam == PRULLENBAK_MAP || naam.startsWith(TIJDELIJK_BEGIN)

/** Waar als dit pad gelijk is aan [map] of eronder ligt. */
fun String.ligtIn(map: String) = this == map || startsWith(map.trimEnd('/') + "/")
