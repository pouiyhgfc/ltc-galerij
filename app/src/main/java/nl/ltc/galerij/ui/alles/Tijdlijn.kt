package nl.ltc.galerij.ui.alles

import nl.ltc.galerij.index.MediaItem
import java.time.Instant
import java.time.ZoneId

sealed interface TijdlijnRij {
    data class Kop(val jaar: Int, val maand: Int) : TijdlijnRij
    data class Foto(val item: MediaItem) : TijdlijnRij
}

private val MAANDNAMEN = listOf(
    "januari",
    "februari",
    "maart",
    "april",
    "mei",
    "juni",
    "juli",
    "augustus",
    "september",
    "oktober",
    "november",
    "december",
)

fun maandSleutel(momentUtc: Long, zone: ZoneId): Pair<Int, Int> {
    val datum = Instant.ofEpochMilli(momentUtc).atZone(zone)
    return datum.year to datum.monthValue
}

fun maandKopTekst(jaar: Int, maand: Int): String {
    val naam = MAANDNAMEN.getOrNull(maand - 1) ?: maand.toString()
    return "$naam $jaar"
}
