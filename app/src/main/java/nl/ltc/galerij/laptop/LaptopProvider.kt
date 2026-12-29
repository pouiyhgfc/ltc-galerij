package nl.ltc.galerij.laptop

import android.content.ContentProvider
import android.content.ContentValues
import android.database.Cursor
import android.net.Uri
import android.os.Bundle
import android.os.ParcelFileDescriptor
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull
import nl.ltc.galerij.index.IndexDatabase
import nl.ltc.galerij.index.Indexeerder
import nl.ltc.galerij.toegang.huidigeStatus
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileNotFoundException

/**
 * De kabel tussen de LTC-app op de laptop en deze app. Alleen adb mag erbij (DUMP heeft geen gewone app).
 * - schrijven naar /lijst, daarna call "lijst": de lijst van de laptop in gebruik nemen
 * - lezen van /stand: hoe de telefoon ervoor staat, als JSON
 */
class LaptopProvider : ContentProvider() {
    override fun onCreate() = true

    override fun openFile(uri: Uri, mode: String): ParcelFileDescriptor {
        val context = context ?: throw FileNotFoundException()
        return when {
            uri.path == "/lijst" && 'w' in mode -> ParcelFileDescriptor.open(
                Laptop.van(context).binnenkomst,
                ParcelFileDescriptor.MODE_WRITE_ONLY or ParcelFileDescriptor.MODE_CREATE or ParcelFileDescriptor.MODE_TRUNCATE,
            )
            uri.path == "/stand" && mode == "r" -> {
                val uit = File(context.cacheDir, "laptop-stand.json")
                uit.writeText(stand())
                ParcelFileDescriptor.open(uit, ParcelFileDescriptor.MODE_READ_ONLY)
            }
            else -> throw FileNotFoundException(uri.toString())
        }
    }

    override fun call(method: String, arg: String?, extras: Bundle?): Bundle {
        val context = context ?: return Bundle.EMPTY
        // een exported provider controleert call() niet zelf
        context.enforceCallingPermission(android.Manifest.permission.DUMP, null)
        val uit = Bundle()
        if (method == "lijst") {
            val goed = Laptop.van(context).neemOver()
            uit.putString("uitkomst", if (goed) "goed" else "lijst klopt niet")
            if (goed) runBlocking { withTimeoutOrNull(WACHT_MS) { Indexeerder.van(context).metNieuweLijst() } }
        }
        return uit
    }

    private fun stand(): String = runBlocking {
        val context = requireNotNull(context)
        val dao = IndexDatabase.van(context).dao()
        val laptop = Laptop.van(context)
        laptop.controleer(dao)
        val uit = JSONObject()
            .put("toegang", huidigeStatus(context).name)
            .put("items", dao.telItems())
            .put("bezig", Indexeerder.van(context).bezig.value)
        laptop.stand.value?.let { s ->
            uit.put("lijst", s.gemaakt).put("verwacht", s.verwacht).put("ontbreekt", s.ontbreekt.size)
                .put("voorbeelden", JSONArray(s.ontbreekt.take(20)))
                .put("plek_verwacht", s.plekVerwacht).put("plek_gevonden", s.plekGevonden)
        }
        uit.toString()
    }

    override fun query(u: Uri, p: Array<out String>?, s: String?, a: Array<out String>?, o: String?): Cursor? = null
    override fun getType(uri: Uri): String? = null
    override fun insert(uri: Uri, values: ContentValues?): Uri? = null
    override fun delete(uri: Uri, s: String?, a: Array<out String>?) = 0
    override fun update(uri: Uri, v: ContentValues?, s: String?, a: Array<out String>?) = 0

    private companion object {
        const val WACHT_MS = 60_000L
    }
}
