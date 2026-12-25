package nl.ltc.galerij.bewerk

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BlendMode
import android.graphics.Canvas
import android.graphics.Color
import android.net.Uri
import android.provider.MediaStore
import androidx.exifinterface.media.ExifInterface
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import nl.ltc.galerij.index.MediaItem
import nl.ltc.galerij.index.effectiefMomentUtc
import nl.ltc.galerij.index.opnameZone
import nl.ltc.galerij.index.uri
import nl.ltc.galerij.tijd.MetadataLezer
import java.io.File
import java.io.IOException
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * De enige plek in de app die schrijft: altijd een nieuw bestand in [KOPIE_MAP].
 * Niet in Pictures/Fotobibliotheek, want daar is de laptop de baas.
 */
const val KOPIE_MAP = "Pictures/LTC Bewerkt"

private const val MAX_ZIJDE = 6000
private const val MAX_ZIJDE_WEINIG_GEHEUGEN = 4000
private const val JPEG_KWALITEIT = 95

private val NAAM_TIJD = DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss", Locale.ROOT)
private val EXIF_DATUM_VORM = Regex("""[12]\d{3}:(0[1-9]|1[0-2]):(0[1-9]|[12]\d|3[01]) \d{2}:\d{2}:\d{2}""")

private val OVERNEMEN = listOf(
    ExifInterface.TAG_DATETIME_ORIGINAL,
    ExifInterface.TAG_OFFSET_TIME_ORIGINAL,
    ExifInterface.TAG_SUBSEC_TIME_ORIGINAL,
    ExifInterface.TAG_DATETIME_DIGITIZED,
    ExifInterface.TAG_OFFSET_TIME_DIGITIZED,
    ExifInterface.TAG_SUBSEC_TIME_DIGITIZED,
    ExifInterface.TAG_MAKE,
    ExifInterface.TAG_MODEL,
    ExifInterface.TAG_GPS_LATITUDE,
    ExifInterface.TAG_GPS_LATITUDE_REF,
    ExifInterface.TAG_GPS_LONGITUDE,
    ExifInterface.TAG_GPS_LONGITUDE_REF,
    ExifInterface.TAG_GPS_ALTITUDE,
    ExifInterface.TAG_GPS_ALTITUDE_REF,
    ExifInterface.TAG_GPS_DATESTAMP,
    ExifInterface.TAG_GPS_TIMESTAMP,
    ExifInterface.TAG_GPS_PROCESSING_METHOD,
    ExifInterface.TAG_GPS_IMG_DIRECTION,
    ExifInterface.TAG_GPS_IMG_DIRECTION_REF,
    ExifInterface.TAG_GPS_SPEED,
    ExifInterface.TAG_GPS_SPEED_REF,
)

fun kopieNaam(naam: String, nu: LocalDateTime, soort: String = "jpg"): String {
    val stam = naam.substringBeforeLast('.').ifBlank { "foto" }
    return "${stam}_bewerkt_${NAAM_TIJD.format(nu)}.$soort"
}

class TeWeinigRuimte : IOException("Te weinig ruimte op de telefoon")

fun isGeldigeExifDatum(datum: String?): Boolean = datum != null && EXIF_DATUM_VORM.matches(datum.trim())

/** Bewaart [bewerking] van [item] als nieuwe JPEG. Het origineel wordt alleen gelezen. */
suspend fun bewaarKopie(context: Context, item: MediaItem, bewerking: Bewerking): Uri =
    withContext(Dispatchers.IO) {
        val tijdelijk = File.createTempFile("bewerkt_", ".jpg", context.cacheDir)
        try {
            try {
                maakJpeg(laadFoto(context.contentResolver, item.uri, MAX_ZIJDE), bewerking, tijdelijk)
            } catch (_: OutOfMemoryError) {
                maakJpeg(laadFoto(context.contentResolver, item.uri, MAX_ZIJDE_WEINIG_GEHEUGEN), bewerking, tijdelijk)
            }
            schrijfExif(MetadataLezer(context).leesFotoExif(item.id), item, tijdelijk)
            zetInGalerij(context, tijdelijk, kopieNaam(item.naam, LocalDateTime.now()))
        } finally {
            tijdelijk.delete()
        }
    }

/** Bewaart het beeld op [ms] van een video als foto, met de tijd van dat moment. */
suspend fun bewaarBeeldKopie(context: Context, item: MediaItem, bewerking: Bewerking, ms: Long): Uri =
    withContext(Dispatchers.IO) {
        val tijdelijk = File.createTempFile("bewerkt_", ".jpg", context.cacheDir)
        try {
            maakJpeg(videoBeeld(context, item.uri, ms, null), bewerking, tijdelijk)
            schrijfExif(null, item.copy(opnameMomentUtc = item.effectiefMomentUtc + ms), tijdelijk)
            zetInGalerij(context, tijdelijk, kopieNaam(item.naam, LocalDateTime.now()))
        } finally {
            tijdelijk.delete()
        }
    }

/** Bewaart [bewerking] van een video als nieuwe MP4. Het origineel wordt alleen gelezen. */
suspend fun bewaarVideoKopie(context: Context, item: MediaItem, bewerking: Bewerking, voortgang: (Int) -> Unit): Uri =
    withContext(Dispatchers.IO) {
        // resten van een keer dat de app tijdens het bewaren gestopt is
        context.cacheDir.listFiles { bestand -> bestand.name.startsWith("bewerkt_") }?.forEach { it.delete() }
        val duur = item.duurMs ?: 0L
        val deel = if (duur > 0) (bewerking.knip.eind(duur) - bewerking.knip.beginMs).toDouble() / duur else 1.0
        // het bestand staat even dubbel: eerst in de cache, dan in de galerij
        if (context.cacheDir.usableSpace < item.grootte * deel * 2.2) throw TeWeinigRuimte()
        val tijdelijk = File.createTempFile("bewerkt_", ".mp4", context.cacheDir)
        try {
            maakVideo(context, item, bewerking, tijdelijk, voortgang)
            zetInGalerij(context, tijdelijk, kopieNaam(item.naam, LocalDateTime.now(), "mp4"), isVideo = true)
        } finally {
            tijdelijk.delete()
        }
    }

/** Ruimt [bron] zelf op. */
private fun maakJpeg(bron: Bitmap, bewerking: Bewerking, doel: File) {
    val resultaat = try {
        teken(bron, bewerking)
    } finally {
        bron.recycle()
    }
    try {
        // JPEG kent geen doorzichtigheid: leg wit achter het beeld
        Canvas(resultaat).drawColor(Color.WHITE, BlendMode.DST_OVER)
        val gelukt = doel.outputStream().use { resultaat.compress(Bitmap.CompressFormat.JPEG, JPEG_KWALITEIT, it) }
        if (!gelukt) throw IOException("JPEG maken mislukt")
    } finally {
        resultaat.recycle()
    }
}

private fun schrijfExif(origineel: ExifInterface?, item: MediaItem, doel: File) {
    val exif = ExifInterface(doel)
    if (origineel != null) {
        OVERNEMEN.forEach { tag -> origineel.getAttribute(tag)?.let { exif.setAttribute(tag, it) } }
    }
    if (!isGeldigeExifDatum(origineel?.getAttribute(ExifInterface.TAG_DATETIME_ORIGINAL))) {
        // Screenshots en WhatsApp: gebruik de tijd die de app al toont, anders staat de kopie bij vandaag
        val tijd = exifTijd(item.effectiefMomentUtc, item.opnameZone())
        exif.setAttribute(ExifInterface.TAG_DATETIME_ORIGINAL, tijd.datum)
        exif.setAttribute(ExifInterface.TAG_OFFSET_TIME_ORIGINAL, tijd.offset)
        exif.setAttribute(ExifInterface.TAG_SUBSEC_TIME_ORIGINAL, tijd.subSec)
    }
    val lat = item.lat
    val lon = item.lon
    if (exif.latLong == null && lat != null && lon != null) exif.setLatLong(lat, lon)
    exif.setAttribute(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL.toString())
    exif.saveAttributes()
}

private fun zetInGalerij(context: Context, bestand: File, naam: String, isVideo: Boolean = false): Uri {
    val resolver = context.contentResolver
    val waarden = ContentValues().apply {
        put(MediaStore.MediaColumns.DISPLAY_NAME, naam)
        put(MediaStore.MediaColumns.MIME_TYPE, if (isVideo) "video/mp4" else "image/jpeg")
        put(MediaStore.MediaColumns.RELATIVE_PATH, KOPIE_MAP)
        put(MediaStore.MediaColumns.IS_PENDING, 1)
    }
    val verzameling = if (isVideo) {
        MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
    } else {
        MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
    }
    val nieuw = resolver.insert(verzameling, waarden) ?: throw IOException("Nieuw bestand maken mislukt")
    var klaar = false
    try {
        val uit = resolver.openOutputStream(nieuw, "w") ?: throw IOException("Nieuw bestand openen mislukt")
        uit.use { bestand.inputStream().use { bron -> bron.copyTo(it) } }
        val zichtbaar = ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }
        if (resolver.update(nieuw, zichtbaar, null, null) != 1) throw IOException("Kopie afronden mislukt")
        klaar = true
        return nieuw
    } finally {
        // Alleen het zojuist zelf gemaakte bestand, zodat er geen halve kopie achterblijft
        if (!klaar) runCatching { resolver.delete(nieuw, null, null) }
    }
}
