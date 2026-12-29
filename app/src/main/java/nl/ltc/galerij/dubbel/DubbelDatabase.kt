package nl.ltc.galerij.dubbel

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Upsert

/** Wat er van een foto uitgerekend is, zodat de volgende keer zoeken meteen klaar is. */
@Entity(tableName = "vinger")
class VingerRij(
    @PrimaryKey val id: Long,
    /** grootte en generatie: is dit nog hetzelfde bestand? */
    val kenmerk: String,
    val hash: Long,
    /** leeg als de foto niet te bekijken was */
    val raster: ByteArray,
    val verhouding: Float,
)

@Entity(tableName = "inhoud")
class InhoudRij(@PrimaryKey val id: Long, val kenmerk: String, val sha: String)

@Dao
interface DubbelDao {
    @Query("SELECT * FROM vinger WHERE id > :na ORDER BY id LIMIT :aantal")
    suspend fun vingers(na: Long, aantal: Int): List<VingerRij>

    @Query("SELECT * FROM inhoud")
    suspend fun inhoud(): List<InhoudRij>

    @Upsert suspend fun zetVingers(rijen: List<VingerRij>)
    @Upsert suspend fun zetInhoud(rijen: List<InhoudRij>)

    @Query("DELETE FROM vinger WHERE id IN (:ids)")
    suspend fun wisVingers(ids: List<Long>)

    @Query("DELETE FROM inhoud WHERE id IN (:ids)")
    suspend fun wisInhoud(ids: List<Long>)
}

@Database(entities = [VingerRij::class, InhoudRij::class], version = 1, exportSchema = false)
abstract class DubbelDatabase : RoomDatabase() {
    abstract fun dao(): DubbelDao

    companion object {
        @Volatile private var instantie: DubbelDatabase? = null

        fun van(context: Context): DubbelDatabase = instantie ?: synchronized(this) {
            instantie ?: Room.databaseBuilder(context.applicationContext, DubbelDatabase::class.java, "dubbel.db")
                .fallbackToDestructiveMigration(dropAllTables = true)
                .build()
                .also { instantie = it }
        }
    }
}
