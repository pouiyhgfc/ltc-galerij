package nl.ltc.galerij.index

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/** Eén foto of video uit MediaStore, zoals de app hem toont. Alleen lezen: de app wijzigt nooit bestanden. */
@Entity(tableName = "media", indices = [Index("map"), Index("momentUtc")])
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
)
