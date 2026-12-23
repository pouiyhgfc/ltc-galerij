package nl.ltc.galerij.index

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import nl.ltc.galerij.tijd.parseZoneId
import java.time.ZoneId

/** Eén foto of video uit MediaStore, zoals de app hem toont. De app wijzigt nooit bestaande bestanden. */
@Entity(
    tableName = "media",
    indices = [
        Index("map"),
        Index("momentUtc"),
        Index("metadataGelezen"),
        Index("lat"),
        Index("verborgen", "momentUtc"),
    ],
)
data class MediaItem(
    /** MediaStore `_ID` */
    @PrimaryKey val id: Long,
    /** absoluut mappad zonder slash aan het eind, bv. /storage/emulated/0/DCIM/Camera */
    val map: String,
    val naam: String,
    val mime: String,
    val isVideo: Boolean,
    /** opnamemoment in ms sinds 1970 (UTC) */
    val momentUtc: Long,
    val grootte: Long,
    val breedte: Int,
    val hoogte: Int,
    val duurMs: Long?,
    val generatie: Long,
    /** uitgelezen opnamemoment dat pas bij start / vernieuwen naar [momentUtc] schuift */
    val opnameMomentUtc: Long? = null,
    val tijdzoneId: String? = null,
    val lat: Double? = null,
    val lon: Double? = null,
    val metadataGelezen: Boolean = false,
    /** map van WhatsApp, Telegram of LINE: niet op de Kaart, en in Alles alleen als dat aanstaat */
    val verborgen: Boolean = false,
)

val MediaItem.effectiefMomentUtc: Long get() = opnameMomentUtc ?: momentUtc

fun MediaItem.opnameZone(terugval: ZoneId = ZoneId.systemDefault()): ZoneId =
    parseZoneId(tijdzoneId) ?: terugval
