package nl.ltc.galerij.index

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Een foto die in de app verwijderd is. Hij is meteen uit beeld, maar gaat pas naar de prullenbak als de balk met
 * Terugzetten weg is. [gedaan]: Android heeft hem al in de prullenbak gezet, de index loopt nog even achter.
 */
@Entity(tableName = "wacht")
data class Wacht(
    @PrimaryKey val id: Long,
    val gedaan: Boolean,
)
