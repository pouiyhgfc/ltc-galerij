package nl.ltc.galerij.bewerk

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

data class ExifTijd(val datum: String, val offset: String, val subSec: String)

private val EXIF_DATUM = DateTimeFormatter.ofPattern("yyyy:MM:dd HH:mm:ss", Locale.ROOT)
private val EXIF_OFFSET = DateTimeFormatter.ofPattern("xxx", Locale.ROOT)

fun exifTijd(momentUtc: Long, zone: ZoneId): ExifTijd {
    val zdt = Instant.ofEpochMilli(momentUtc).atZone(zone)
    val millis = (zdt.nano / 1_000_000).toString().padStart(3, '0')
    return ExifTijd(
        datum = EXIF_DATUM.format(zdt),
        offset = EXIF_OFFSET.format(zdt.offset),
        subSec = millis,
    )
}
