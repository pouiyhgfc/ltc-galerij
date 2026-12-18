package nl.ltc.galerij.index

import androidx.room.Entity
import androidx.room.PrimaryKey

/** Vooraf berekende gegevens per map, zodat Mappen en Structuur direct kunnen tekenen. */
@Entity(tableName = "mappen")
data class MapInfo(
    @PrimaryKey val pad: String,
    val naam: String,
    /** alleen items direct in deze map, zonder submappen */
    val aantal: Int,
    val nieuwsteUtc: Long,
    /** id van het nieuwste item, voor de omslag */
    val omslagId: Long,
    val omslagIsVideo: Boolean,
    val omslagGeneratie: Long,
)
