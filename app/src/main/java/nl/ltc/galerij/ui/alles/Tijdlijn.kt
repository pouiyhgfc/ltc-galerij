package nl.ltc.galerij.ui.alles

import androidx.paging.PagingData
import androidx.paging.insertSeparators
import androidx.paging.map
import nl.ltc.galerij.index.MediaItem
import nl.ltc.galerij.index.opnameZone
import java.time.Instant
import java.time.ZoneId

sealed interface TijdlijnRij {
    data class Kop(val jaar: Int, val maand: Int, val eersteFotoId: Long = 0L) : TijdlijnRij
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

private val MAANDNAMEN_KORT = listOf(
    "jan",
    "feb",
    "mrt",
    "apr",
    "mei",
    "jun",
    "jul",
    "aug",
    "sep",
    "okt",
    "nov",
    "dec",
)

fun maandSleutel(momentUtc: Long, zone: ZoneId): Pair<Int, Int> {
    val datum = Instant.ofEpochMilli(momentUtc).atZone(zone)
    return datum.year to datum.monthValue
}

fun maandKopTekst(jaar: Int, maand: Int): String {
    val naam = MAANDNAMEN.getOrNull(maand - 1) ?: maand.toString()
    return "$naam $jaar"
}

private val DAGNAMEN = listOf("maandag", "dinsdag", "woensdag", "donderdag", "vrijdag", "zaterdag", "zondag")

/** "zondag 20 december"; het jaar staat erbij als het niet [ditJaar] is. */
fun dagTekst(momentUtc: Long, zone: ZoneId, ditJaar: Int): String {
    val datum = Instant.ofEpochMilli(momentUtc).atZone(zone)
    val dag = "${DAGNAMEN[datum.dayOfWeek.value - 1]} ${datum.dayOfMonth} ${MAANDNAMEN[datum.monthValue - 1]}"
    return if (datum.year == ditJaar) dag else "$dag ${datum.year}"
}

fun klokTekst(momentUtc: Long, zone: ZoneId): String {
    val datum = Instant.ofEpochMilli(momentUtc).atZone(zone)
    return "${datum.hour.toString().padStart(2, '0')}:${datum.minute.toString().padStart(2, '0')}"
}

fun korteDatumTijd(momentUtc: Long, zone: ZoneId): String {
    val datum = Instant.ofEpochMilli(momentUtc).atZone(zone)
    val maand = MAANDNAMEN_KORT.getOrNull(datum.monthValue - 1) ?: datum.monthValue.toString()
    val uur = datum.hour.toString().padStart(2, '0')
    val minuut = datum.minute.toString().padStart(2, '0')
    return "${datum.dayOfMonth} $maand ${datum.year} · $uur:$minuut"
}

fun PagingData<MediaItem>.metMaandKoppen(
    standaardZone: ZoneId = ZoneId.systemDefault(),
): PagingData<TijdlijnRij> =
    map { TijdlijnRij.Foto(it) }
        .insertSeparators<TijdlijnRij.Foto, TijdlijnRij> { voor, na ->
            if (na == null) return@insertSeparators null
            val sleutelNa = maandSleutel(na.item.momentUtc, na.item.opnameZone(standaardZone))
            if (voor == null || maandSleutel(voor.item.momentUtc, voor.item.opnameZone(standaardZone)) != sleutelNa) {
                TijdlijnRij.Kop(sleutelNa.first, sleutelNa.second, na.item.id)
            } else {
                null
            }
        }
