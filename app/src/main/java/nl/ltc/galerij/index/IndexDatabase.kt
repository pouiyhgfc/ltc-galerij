package nl.ltc.galerij.index

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(entities = [MediaItem::class, MapInfo::class], version = 4, exportSchema = false)
abstract class IndexDatabase : RoomDatabase() {
    abstract fun dao(): IndexDao

    companion object {
        @Volatile private var instantie: IndexDatabase? = null

        fun van(context: Context): IndexDatabase = instantie ?: synchronized(this) {
            instantie ?: Room.databaseBuilder(context.applicationContext, IndexDatabase::class.java, "index.db")
                // de index is altijd opnieuw op te bouwen uit MediaStore: bij een nieuwe versie gewoon weggooien
                .fallbackToDestructiveMigration(dropAllTables = true)
                .build()
                .also { instantie = it }
        }
    }
}
