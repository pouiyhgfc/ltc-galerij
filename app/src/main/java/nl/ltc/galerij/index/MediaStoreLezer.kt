package nl.ltc.galerij.index

import android.content.ContentResolver
import android.content.Context
import android.net.Uri
import android.os.Bundle
import android.provider.MediaStore
import android.provider.MediaStore.Files.FileColumns

/** Leest foto's en video's uit MediaStore (alleen het hoofdvolume). Nooit schrijven. */
class MediaStoreLezer(private val context: Context) {
    private val resolver: ContentResolver get() = context.contentResolver

    val bron: Uri = MediaStore.Files.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)

    /** Verandert als MediaStore opnieuw is opgebouwd; dan klopt een oude generatie niet meer. */
    fun versie(): String = MediaStore.getVersion(context, MediaStore.VOLUME_EXTERNAL_PRIMARY)

    fun generatie(): Long = MediaStore.getGeneration(context, MediaStore.VOLUME_EXTERNAL_PRIMARY)

    /** Alle rijen, of alleen die met `GENERATION_MODIFIED > sinds`. */
    fun lees(sinds: Long? = null): List<Rij> = lees(argumenten(sinds))

    /** Wat er in de prullenbak van Android zit, het laatst verwijderde eerst. */
    fun prullenbak(): List<Rij> = lees(
        argumenten(null).apply {
            putInt(MediaStore.QUERY_ARG_MATCH_TRASHED, MediaStore.MATCH_ONLY)
            putString(ContentResolver.QUERY_ARG_SQL_SORT_ORDER, "${FileColumns.DATE_EXPIRES} DESC")
        },
    )

    private fun lees(argumenten: Bundle): List<Rij> {
        val kolommen = arrayOf(
            FileColumns._ID, FileColumns.RELATIVE_PATH, FileColumns.DISPLAY_NAME, FileColumns.MIME_TYPE,
            FileColumns.DATE_TAKEN, FileColumns.DATE_MODIFIED, FileColumns.SIZE, FileColumns.WIDTH,
            FileColumns.HEIGHT, FileColumns.DURATION, FileColumns.GENERATION_MODIFIED,
        )
        val rijen = ArrayList<Rij>()
        resolver.query(bron, kolommen, argumenten, null)?.use { c ->
            val id = c.getColumnIndexOrThrow(FileColumns._ID)
            val pad = c.getColumnIndexOrThrow(FileColumns.RELATIVE_PATH)
            val naam = c.getColumnIndexOrThrow(FileColumns.DISPLAY_NAME)
            val mime = c.getColumnIndexOrThrow(FileColumns.MIME_TYPE)
            val genomen = c.getColumnIndexOrThrow(FileColumns.DATE_TAKEN)
            val gewijzigd = c.getColumnIndexOrThrow(FileColumns.DATE_MODIFIED)
            val grootte = c.getColumnIndexOrThrow(FileColumns.SIZE)
            val breedte = c.getColumnIndexOrThrow(FileColumns.WIDTH)
            val hoogte = c.getColumnIndexOrThrow(FileColumns.HEIGHT)
            val duur = c.getColumnIndexOrThrow(FileColumns.DURATION)
            val generatie = c.getColumnIndexOrThrow(FileColumns.GENERATION_MODIFIED)
            while (c.moveToNext()) {
                rijen += Rij(
                    id = c.getLong(id),
                    relativePath = c.getString(pad) ?: "",
                    displayName = c.getString(naam) ?: "",
                    mime = c.getString(mime) ?: "",
                    dateTakenMs = if (c.isNull(genomen)) null else c.getLong(genomen),
                    dateModifiedS = c.getLong(gewijzigd),
                    size = c.getLong(grootte),
                    width = c.getInt(breedte),
                    height = c.getInt(hoogte),
                    durationMs = if (c.isNull(duur)) null else c.getLong(duur),
                    generation = c.getLong(generatie),
                )
            }
        }
        return rijen
    }

    /** Alle id's die nu op de telefoon staan (zelfde filter als [lees]). */
    fun alleIds(): Set<Long> {
        val ids = HashSet<Long>()
        resolver.query(bron, arrayOf(FileColumns._ID), argumenten(null), null)?.use { c ->
            while (c.moveToNext()) ids += c.getLong(0)
        }
        return ids
    }

    private fun argumenten(sinds: Long?): Bundle {
        val selectie = StringBuilder("${FileColumns.MEDIA_TYPE} IN (?, ?)")
        val waarden = mutableListOf(
            FileColumns.MEDIA_TYPE_IMAGE.toString(),
            FileColumns.MEDIA_TYPE_VIDEO.toString(),
        )
        if (sinds != null) {
            selectie.append(" AND ${FileColumns.GENERATION_MODIFIED} > ?")
            waarden += sinds.toString()
        }
        return Bundle().apply {
            putString(ContentResolver.QUERY_ARG_SQL_SELECTION, selectie.toString())
            putStringArray(ContentResolver.QUERY_ARG_SQL_SELECTION_ARGS, waarden.toTypedArray())
            putInt(MediaStore.QUERY_ARG_MATCH_TRASHED, MediaStore.MATCH_EXCLUDE)
            putInt(MediaStore.QUERY_ARG_MATCH_PENDING, MediaStore.MATCH_EXCLUDE)
        }
    }
}
