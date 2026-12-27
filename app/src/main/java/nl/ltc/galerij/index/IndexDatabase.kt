package nl.ltc.galerij.index

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(entities = [MediaItem::class, MapInfo::class, Wacht::class], version = 5, exportSchema = false)
abstract class IndexDatabase : RoomDatabase() {
    abstract fun dao(): IndexDao

    companion object {
        @Volatile private var instantie: IndexDatabase? = null

        /** Alleen de wachtrij erbij: daarvoor hoeft niet alles opnieuw ingelezen. */
        private val MET_WACHTRIJ = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE TABLE IF NOT EXISTS `wacht` (`id` INTEGER NOT NULL, `gedaan` INTEGER NOT NULL, PRIMARY KEY(`id`))")
            }
        }

        fun van(context: Context): IndexDatabase = instantie ?: synchronized(this) {
            instantie ?: Room.databaseBuilder(context.applicationContext, IndexDatabase::class.java, "index.db")
                .addMigrations(MET_WACHTRIJ)
                // de index is altijd opnieuw op te bouwen uit MediaStore: bij een nieuwe versie gewoon weggooien
                .fallbackToDestructiveMigration(dropAllTables = true)
                .build()
                .also { instantie = it }
        }
    }
}
