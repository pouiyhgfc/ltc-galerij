package nl.ltc.galerij.tijd

import java.time.DateTimeException
import java.time.Duration
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset
import kotlin.math.abs
import kotlin.math.roundToInt

fun interface TijdzoneZoeker {
    fun zoek(lat: Double, lon: Double): String?
}

data class RuweMetadata(
    val exifDatumOrigineel: String? = null,
    val exifSubSecOrigineel: String? = null,
    /** Uitsluitend OffsetTimeOriginal (niet OffsetTime). */
    val exifOffsetOrigineel: String? = null,
    val gpsDatumUtc: String? = null,
    val gpsTijdUtc: String? = null,
    val videoDatum: String? = null,
    val lat: Double? = null,
    val lon: Double? = null,
)

data class TijdResultaat(
    val momentUtc: Long,
    val tijdzoneId: String?,
    val lat: Double?,
    val lon: Double?,
)

sealed interface VideoDatum {
    data class MetOffset(val instantMs: Long, val offset: ZoneOffset) : VideoDatum
    data class Utc(val instantMs: Long) : VideoDatum
}

private val REGEX_EXIF_DATUM_TIJD = Regex("""^(\d{4})[:-](\d{2})[:-](\d{2})[ T](\d{2}):(\d{2}):(\d{2})$""")
private val REGEX_OFFSET = Regex("""^([+-])(\d{2}):?(\d{2})$""")
private val REGEX_GPS_DATUM = Regex("""^(\d{4})[:-](\d{2})[:-](\d{2})$""")
private val REGEX_GPS_TIJD_TEKST = Regex("""^(\d{1,2}):(\d{2}):(\d{2})(?:\.(\d+))?$""")
private val REGEX_GPS_RATIONAL = Regex("""^(-?\d+)/(\d+)$""")
private val REGEX_VIDEO_MET_OFFSET = Regex(
    """^(\d{4})-(\d{2})-(\d{2})[T ](\d{2}):(\d{2}):(\d{2})(?:\.(\d+))?([+-]\d{2}:?\d{2})$""",
)
private val REGEX_VIDEO_COMPACT = Regex(
    """^(\d{4})(\d{2})(\d{2})T(\d{2})(\d{2})(\d{2})(?:\.(\d+))?Z?$""",
)
private val REGEX_VIDEO_ISO_UTC = Regex(
    """^(\d{4})-(\d{2})-(\d{2})[T ](\d{2}):(\d{2}):(\d{2})(?:\.(\d+))?Z$""",
)
private val REGEX_ISO_6709 = Regex(
    """^([+-]\d+(?:\.\d+)?)([+-]\d+(?:\.\d+)?)(?:[+-]\d+(?:\.\d+)?)?/?$""",
)

private val GELDIGE_JAREN = 1980..2100

fun geldigeCoordinaten(lat: Double?, lon: Double?): Pair<Double, Double>? {
    if (lat == null || lon == null) return null
    if (!lat.isFinite() || !lon.isFinite()) return null
    if (lat !in -90.0..90.0 || lon !in -180.0..180.0) return null
    if (abs(lat) < 1e-6 && abs(lon) < 1e-6) return null
    return lat to lon
}

fun parseZoneId(id: String?): ZoneId? {
    val schoon = id?.trim()?.takeIf { it.isNotEmpty() } ?: return null
    return try {
        ZoneId.of(schoon)
    } catch (_: DateTimeException) {
        null
    }
}

fun parseOffset(waarde: String?): ZoneOffset? {
    val schoon = waarde?.trim()?.takeIf { it.isNotEmpty() } ?: return null
    if (schoon.equals("Z", ignoreCase = true)) return ZoneOffset.UTC
    val match = REGEX_OFFSET.matchEntire(schoon) ?: return null
    val teken = if (match.groupValues[1] == "-") -1 else 1
    val uren = match.groupValues[2].toIntOrNull() ?: return null
    val minuten = match.groupValues[3].toIntOrNull() ?: return null
    if (uren > 18 || minuten > 59) return null
    val totaalSeconden = (uren * 3600 + minuten * 60) * teken
    if (totaalSeconden !in -64800..64800) return null
    return ZoneOffset.ofTotalSeconds(totaalSeconden)
}

fun parseExifDatumTijd(datum: String?, subSec: String? = null): LocalDateTime? {
    val schoon = datum?.trim()?.takeIf { it.isNotEmpty() } ?: return null
    val match = REGEX_EXIF_DATUM_TIJD.matchEntire(schoon) ?: return null
    val jaar = match.groupValues[1].toIntOrNull() ?: return null
    if (jaar !in GELDIGE_JAREN) return null
    val maand = match.groupValues[2].toIntOrNull() ?: return null
    val dag = match.groupValues[3].toIntOrNull() ?: return null
    val uur = match.groupValues[4].toIntOrNull() ?: return null
    val minuut = match.groupValues[5].toIntOrNull() ?: return null
    val seconde = match.groupValues[6].toIntOrNull() ?: return null
    val nano = parseSubSecNaarNanos(subSec)
    return try {
        LocalDateTime.of(jaar, maand, dag, uur, minuut, seconde, nano)
    } catch (_: DateTimeException) {
        null
    }
}

private fun parseSubSecNaarNanos(subSec: String?): Int {
    val cijfers = subSec?.trim()?.takeWhile { it.isDigit() }?.take(3) ?: return 0
    if (cijfers.isEmpty()) return 0
    val millis = cijfers.padEnd(3, '0').toIntOrNull() ?: return 0
    return millis * 1_000_000
}

fun parseGpsUtcDatumTijd(gpsDatum: String?, gpsTijd: String?): LocalDateTime? {
    val datumSchoon = gpsDatum?.trim()?.takeIf { it.isNotEmpty() } ?: return null
    val tijdSchoon = gpsTijd?.trim()?.takeIf { it.isNotEmpty() } ?: return null
    val datumMatch = REGEX_GPS_DATUM.matchEntire(datumSchoon) ?: return null
    val jaar = datumMatch.groupValues[1].toIntOrNull() ?: return null
    if (jaar !in GELDIGE_JAREN) return null
    val maand = datumMatch.groupValues[2].toIntOrNull() ?: return null
    val dag = datumMatch.groupValues[3].toIntOrNull() ?: return null

    val (uur, minuut, seconde, nano) = parseGpsTijdComponenten(tijdSchoon) ?: return null
    return try {
        LocalDateTime.of(jaar, maand, dag, uur, minuut, seconde, nano)
    } catch (_: DateTimeException) {
        null
    }
}

private data class TijdComponenten(val uur: Int, val minuut: Int, val seconde: Int, val nano: Int)

private fun parseGpsTijdComponenten(tijd: String): TijdComponenten? {
    REGEX_GPS_TIJD_TEKST.matchEntire(tijd)?.let { match ->
        val uur = match.groupValues[1].toIntOrNull() ?: return null
        val minuut = match.groupValues[2].toIntOrNull() ?: return null
        val seconde = match.groupValues[3].toIntOrNull() ?: return null
        val nano = parseSubSecNaarNanos(match.groupValues[4])
        if (uur !in 0..23 || minuut !in 0..59 || seconde !in 0..59) return null
        return TijdComponenten(uur, minuut, seconde, nano)
    }

    val delen = tijd.split(',', ' ').map { it.trim() }.filter { it.isNotEmpty() }
    if (delen.size != 3) return null
    val waarden = delen.map { deel -> parseRationalOfDouble(deel) ?: return null }
    val uur = waarden[0].toInt()
    val minuut = waarden[1].toInt()
    val secTotaal = waarden[2]
    val seconde = secTotaal.toInt().coerceIn(0, 59)
    val nano = ((secTotaal - seconde) * 1_000_000_000.0).roundToInt().coerceIn(0, 999_999_999)
    if (uur !in 0..23 || minuut !in 0..59 || secTotaal < 0.0 || secTotaal >= 60.0) return null
    return TijdComponenten(uur, minuut, seconde, nano)
}

internal fun parseRationalOfDouble(tekst: String): Double? {
    REGEX_GPS_RATIONAL.matchEntire(tekst)?.let { match ->
        val teller = match.groupValues[1].toDoubleOrNull() ?: return null
        val noemer = match.groupValues[2].toDoubleOrNull() ?: return null
        if (noemer == 0.0) return null
        return teller / noemer
    }
    return tekst.toDoubleOrNull()?.takeIf { it.isFinite() }
}

fun leidOffsetAfUitGpsTijd(lokaal: LocalDateTime, gpsUtc: LocalDateTime): ZoneOffset? {
    val verschilSec = Duration.between(gpsUtc, lokaal).seconds
    if (verschilSec !in -43800L..51000L) return null
    val afgerondSec = (verschilSec / 900.0).roundToInt() * 900
    if (afgerondSec !in -43200..50400) return null
    return ZoneOffset.ofTotalSeconds(afgerondSec)
}

fun parseVideoDatum(waarde: String?): VideoDatum? {
    val schoon = waarde?.trim()?.takeIf { it.isNotEmpty() } ?: return null

    REGEX_VIDEO_MET_OFFSET.matchEntire(schoon)?.let { match ->
        val ldt = bouwLocalDateTime(
            match.groupValues[1],
            match.groupValues[2],
            match.groupValues[3],
            match.groupValues[4],
            match.groupValues[5],
            match.groupValues[6],
            match.groupValues[7],
        ) ?: return null
        val offset = parseOffset(match.groupValues[8]) ?: return null
        return VideoDatum.MetOffset(ldt.toInstant(offset).toEpochMilli(), offset)
    }

    REGEX_VIDEO_COMPACT.matchEntire(schoon)?.let { match ->
        val ldt = bouwLocalDateTime(
            match.groupValues[1],
            match.groupValues[2],
            match.groupValues[3],
            match.groupValues[4],
            match.groupValues[5],
            match.groupValues[6],
            match.groupValues[7],
        ) ?: return null
        return VideoDatum.Utc(ldt.toInstant(ZoneOffset.UTC).toEpochMilli())
    }

    REGEX_VIDEO_ISO_UTC.matchEntire(schoon)?.let { match ->
        val ldt = bouwLocalDateTime(
            match.groupValues[1],
            match.groupValues[2],
            match.groupValues[3],
            match.groupValues[4],
            match.groupValues[5],
            match.groupValues[6],
            match.groupValues[7],
        ) ?: return null
        return VideoDatum.Utc(ldt.toInstant(ZoneOffset.UTC).toEpochMilli())
    }

    return null
}

private fun bouwLocalDateTime(
    jaarStr: String,
    maandStr: String,
    dagStr: String,
    uurStr: String,
    minuutStr: String,
    secondeStr: String,
    fractieStr: String,
): LocalDateTime? {
    val jaar = jaarStr.toIntOrNull() ?: return null
    if (jaar !in GELDIGE_JAREN) return null
    val maand = maandStr.toIntOrNull() ?: return null
    val dag = dagStr.toIntOrNull() ?: return null
    val uur = uurStr.toIntOrNull() ?: return null
    val minuut = minuutStr.toIntOrNull() ?: return null
    val seconde = secondeStr.toIntOrNull() ?: return null
    val nano = parseSubSecNaarNanos(fractieStr)
    return try {
        LocalDateTime.of(jaar, maand, dag, uur, minuut, seconde, nano)
    } catch (_: DateTimeException) {
        null
    }
}

fun parseIso6709(locatie: String?): Pair<Double, Double>? {
    val schoon = locatie?.trim()?.takeIf { it.isNotEmpty() } ?: return null
    val match = REGEX_ISO_6709.matchEntire(schoon) ?: return null
    val lat = match.groupValues[1].toDoubleOrNull()
    val lon = match.groupValues[2].toDoubleOrNull()
    return geldigeCoordinaten(lat, lon)
}

fun bepaalTijd(
    isVideo: Boolean,
    huidigeMomentUtc: Long,
    meta: RuweMetadata,
    zoekTijdzone: (Double, Double) -> String?,
    telefoonZone: ZoneId = ZoneId.systemDefault(),
): TijdResultaat {
    val coord = geldigeCoordinaten(meta.lat, meta.lon)

    if (isVideo) {
        val videoTijd = parseVideoDatum(meta.videoDatum)
        if (videoTijd is VideoDatum.MetOffset) {
            return TijdResultaat(
                momentUtc = videoTijd.instantMs,
                tijdzoneId = videoTijd.offset.id,
                lat = coord?.first,
                lon = coord?.second,
            )
        }
        val utcMs = (videoTijd as? VideoDatum.Utc)?.instantMs ?: huidigeMomentUtc
        if (coord != null) {
            val zone = parseZoneId(zoekTijdzone(coord.first, coord.second))
            return TijdResultaat(
                momentUtc = utcMs,
                tijdzoneId = zone?.id,
                lat = coord.first,
                lon = coord.second,
            )
        }
        return TijdResultaat(momentUtc = utcMs, tijdzoneId = null, lat = null, lon = null)
    }

    val lokaal = parseExifDatumTijd(meta.exifDatumOrigineel, meta.exifSubSecOrigineel)
    if (lokaal != null) {
        val offset = parseOffset(meta.exifOffsetOrigineel)
        if (offset != null) {
            return TijdResultaat(
                momentUtc = lokaal.toInstant(offset).toEpochMilli(),
                tijdzoneId = offset.id,
                lat = coord?.first,
                lon = coord?.second,
            )
        }
        if (coord != null) {
            val zone = parseZoneId(zoekTijdzone(coord.first, coord.second))
            if (zone != null) {
                return TijdResultaat(
                    momentUtc = lokaal.atZone(zone).toInstant().toEpochMilli(),
                    tijdzoneId = zone.id,
                    lat = coord.first,
                    lon = coord.second,
                )
            }
        }
        val gpsUtc = parseGpsUtcDatumTijd(meta.gpsDatumUtc, meta.gpsTijdUtc)
        val gpsOffset = gpsUtc?.let { leidOffsetAfUitGpsTijd(lokaal, it) }
        if (gpsOffset != null) {
            return TijdResultaat(
                momentUtc = lokaal.toInstant(gpsOffset).toEpochMilli(),
                tijdzoneId = gpsOffset.id,
                lat = coord?.first,
                lon = coord?.second,
            )
        }
    } else if (coord != null) {
        val zone = parseZoneId(zoekTijdzone(coord.first, coord.second))
        return TijdResultaat(
            momentUtc = huidigeMomentUtc,
            tijdzoneId = zone?.id,
            lat = coord.first,
            lon = coord.second,
        )
    }

    val terugvalMoment = lokaal?.atZone(telefoonZone)?.toInstant()?.toEpochMilli() ?: huidigeMomentUtc
    return TijdResultaat(
        momentUtc = terugvalMoment,
        tijdzoneId = null,
        lat = coord?.first,
        lon = coord?.second,
    )
}
