package nl.ltc.galerij.zoek

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Upsert
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/** Wat er van een foto bekend is om op te zoeken. */
@Entity(tableName = "zoek")
class ZoekRij(
    /** MediaStore `_ID`, gelijk aan de index */
    @PrimaryKey val id: Long,
    /** naam en grootte: is dit nog dezelfde foto? */
    val kenmerk: String,
    /** zie [pakIn]; leeg als de foto niet te lezen was, null als hij nog moet */
    val vector: ByteArray?,
    /** tekst die op de foto staat, genormaliseerd; null als er nog niet gelezen is */
    val tekst: String?,
)

class ZoekStand(val id: Long, val kenmerk: String, val heeftVector: Boolean, val heeftTekst: Boolean)
class VectorRij(val id: Long, val vector: ByteArray)
class TekstRij(val id: Long, val tekst: String)

@Dao
interface ZoekDao {
    @Query("SELECT id, kenmerk, vector IS NOT NULL AS heeftVector, tekst IS NOT NULL AS heeftTekst FROM zoek")
    suspend fun standen(): List<ZoekStand>

    @Query("SELECT id, vector FROM zoek WHERE id > :na AND length(vector) > 0 ORDER BY id LIMIT :aantal")
    suspend fun vectoren(na: Long, aantal: Int): List<VectorRij>

    /** [woord] zonder % en _ */
    @Query("SELECT id, tekst FROM zoek WHERE tekst LIKE '%' || :woord || '%'")
    suspend fun metTekst(woord: String): List<TekstRij>

    @Query("SELECT id, tekst FROM zoek WHERE length(tekst) > 0")
    suspend fun alleTeksten(): List<TekstRij>

    @Upsert suspend fun zet(rijen: List<ZoekRij>)

    @Query("UPDATE zoek SET tekst = :tekst WHERE id = :id")
    suspend fun zetTekst(id: Long, tekst: String)

    @Query("DELETE FROM zoek WHERE id IN (:ids)")
    suspend fun verwijder(ids: List<Long>)
}

/** Los van de index: die mag bij een nieuwe versie leeg, maar alle foto's opnieuw bekijken duurt lang. */
@Database(entities = [ZoekRij::class], version = 2, exportSchema = false)
abstract class ZoekDatabase : RoomDatabase() {
    abstract fun dao(): ZoekDao

    companion object {
        @Volatile private var instantie: ZoekDatabase? = null

        /** Het lezen is beter geworden: tekst opnieuw, de beeldvectoren blijven. */
        private val BETER_LEZEN = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) = db.execSQL("UPDATE zoek SET tekst = NULL")
        }

        fun van(context: Context): ZoekDatabase = instantie ?: synchronized(this) {
            instantie ?: Room.databaseBuilder(context.applicationContext, ZoekDatabase::class.java, "zoek.db")
                .addMigrations(BETER_LEZEN)
                .fallbackToDestructiveMigration(dropAllTables = true)
                .build()
                .also { instantie = it }
        }
    }
}
