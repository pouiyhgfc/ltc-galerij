package nl.ltc.galerij.tijd

import androidx.exifinterface.media.ExifInterface
import java.time.LocalDateTime
import java.time.ZoneOffset
import kotlin.math.roundToInt

/** Wat er in het bestand zelf staat, voor Info. Leeg betekent: zit er niet in. */
data class Bestandsgegevens(
    /** opnametijd zoals de camera hem opschreef (foto) */
    val genomen: LocalDateTime? = null,
    val offset: ZoneOffset? = null,
    /** opnamemoment van een video */
    val videoMomentUtc: Long? = null,
    val camera: String? = null,
    val lens: String? = null,
    /** "ƒ1,8 · 1/120 s · ISO 100 · 24 mm" */
    val instellingen: String? = null,
    val plek: Pair<Double, Double>? = null,
    /** er is een vak voor de plek, maar het is leeggemaakt */
    val plekLeeggemaakt: Boolean = false,
) {
    val heeftDatum: Boolean get() = genomen != null || videoMomentUtc != null
    val leeg: Boolean get() = !heeftDatum && camera == null && instellingen == null && plek == null
}

/** [tag] geeft de waarde van een EXIF-veld, zoals ExifInterface.getAttribute. */
fun fotogegevens(tag: (String) -> String?, plek: Pair<Double, Double>?): Bestandsgegevens {
    fun tekst(naam: String) = tag(naam)?.replace("\u0000", "")?.trim()?.takeIf { it.isNotEmpty() }
    fun getal(naam: String) = tekst(naam)?.substringBefore(',')?.let(::parseRationalOfDouble)?.takeIf { it > 0 }

    val merk = tekst(ExifInterface.TAG_MAKE)
    val model = tekst(ExifInterface.TAG_MODEL)
    val instellingen = listOfNotNull(
        getal(ExifInterface.TAG_F_NUMBER)?.let { "ƒ${kort(it)}" },
        getal(ExifInterface.TAG_EXPOSURE_TIME)?.let { if (it < 0.3) "1/${(1 / it).roundToInt()} s" else "${kort(it)} s" },
        getal(ExifInterface.TAG_PHOTOGRAPHIC_SENSITIVITY)?.let { "ISO ${it.roundToInt()}" },
        // liever de brandpuntsafstand die je van camera's kent dan die van het kleine lensje zelf
        (getal(ExifInterface.TAG_FOCAL_LENGTH_IN_35MM_FILM) ?: getal(ExifInterface.TAG_FOCAL_LENGTH))?.let { "${kort(it)} mm" },
    )
    return Bestandsgegevens(
        genomen = parseExifDatumTijd(tag(ExifInterface.TAG_DATETIME_ORIGINAL)),
        offset = parseOffset(tag(ExifInterface.TAG_OFFSET_TIME_ORIGINAL)),
        camera = when {
            model == null -> merk
            merk == null || model.startsWith(merk, ignoreCase = true) -> model
            else -> "$merk $model"
        },
        lens = tekst(ExifInterface.TAG_LENS_MODEL),
        instellingen = instellingen.joinToString(" · ").ifEmpty { null },
        plek = plek,
        plekLeeggemaakt = plek == null && tag(ExifInterface.TAG_GPS_LATITUDE) != null,
    )
}

/** 1.8 wordt "1,8" en 24.0 wordt "24" */
private fun kort(getal: Double): String {
    val tienden = (getal * 10).roundToInt()
    return if (tienden % 10 == 0) "${tienden / 10}" else "${tienden / 10},${tienden % 10}"
}
