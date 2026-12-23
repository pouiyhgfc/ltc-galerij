package nl.ltc.galerij.ui.kaart

import nl.ltc.galerij.index.KaartPunt
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

const val KAART_STIJL_URL = "https://tiles.openfreemap.org/styles/dark"
const val MAX_GROEP_ITEMS = 200
const val VER_INGEZOOMD_NIVEAU = 15.0
const val FOCUS_ZOOM_NIVEAU = 15.0

data class StartCamera(
    val lat: Double,
    val lon: Double,
    val zoom: Double,
)

fun moetGroepOpenen(
    aantalPunten: Int,
    huidigeZoom: Double,
    expansieZoom: Int,
): Boolean =
    aantalPunten <= MAX_GROEP_ITEMS ||
        huidigeZoom >= VER_INGEZOOMD_NIVEAU ||
        expansieZoom.toDouble() <= huidigeZoom + 0.1

fun berekenStartCamera(punten: List<KaartPunt>): StartCamera {
    val nieuwste = punten.firstOrNull { it.lat.isFinite() && it.lon.isFinite() }
        ?: return StartCamera(lat = 52.1, lon = 5.1, zoom = 2.0)
    return StartCamera(lat = nieuwste.lat, lon = nieuwste.lon, zoom = 5.0)
}

/** Bouwt een GeoJSON FeatureCollection met coördinaten in GeoJSON-volgorde `[lon, lat]`. */
fun bouwGeoJson(punten: List<KaartPunt>): String {
    val sb = StringBuilder(punten.size * 96 + 48)
    sb.append("""{"type":"FeatureCollection","features":[""")
    var eerste = true
    for (punt in punten) {
        if (!punt.lat.isFinite() || !punt.lon.isFinite()) continue
        if (!eerste) sb.append(',')
        eerste = false
        sb.append("""{"type":"Feature","geometry":{"type":"Point","coordinates":[""")
        sb.append(punt.lon)
        sb.append(',')
        sb.append(punt.lat)
        sb.append("""]},"properties":{"id":""")
        sb.append(punt.id)
        sb.append("}}")
    }
    sb.append("]}")
    return sb.toString()
}

private val DAG_MAAND = DateTimeFormatter.ofPattern("d MMMM", Locale.forLanguageTag("nl-NL"))
private val DAG_MAAND_JAAR = DateTimeFormatter.ofPattern("d MMMM yyyy", Locale.forLanguageTag("nl-NL"))

/** "3 december 2026", "3 tot 18 december 2026" of "28 december 2025 tot 2 januari 2026". */
fun formatteerPeriode(van: LocalDate, tot: LocalDate): String {
    val eind = DAG_MAAND_JAAR.format(tot)
    return when {
        van == tot -> eind
        van.year != tot.year -> "${DAG_MAAND_JAAR.format(van)} tot $eind"
        van.month != tot.month -> "${DAG_MAAND.format(van)} tot $eind"
        else -> "${van.dayOfMonth} tot $eind"
    }
}

fun formatteerGroepTitel(getoond: Int, totaal: Int): String = when {
    totaal > getoond -> "$getoond van $totaal items"
    getoond == 1 -> "1 item"
    else -> "$getoond items"
}
