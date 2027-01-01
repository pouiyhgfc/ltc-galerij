package nl.ltc.galerij

import android.app.Activity
import android.content.ContentValues
import android.os.SystemClock
import android.provider.MediaStore
import android.util.Log
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import nl.ltc.galerij.index.IndexDatabase
import nl.ltc.galerij.index.MediaItem
import nl.ltc.galerij.index.uri

/** Alleen in de testtak: meet wat er bij verplaatsen gebeurt. */
@Composable
fun VerplaatsProef(opdracht: String) {
    val (zoek, naar) = opdracht.split("|")
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var items = emptyList<MediaItem>()
    var begin = 0L
    val vraag = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { a ->
        Log.i("LtcProef", "antwoord ${a.resultCode == Activity.RESULT_OK} na ${SystemClock.elapsedRealtime() - begin} ms")
        scope.launch {
            withContext(Dispatchers.IO) {
                val t = SystemClock.elapsedRealtime()
                for (i in items) {
                    val uit = try {
                        context.contentResolver.update(i.uri, ContentValues().apply { put(MediaStore.MediaColumns.RELATIVE_PATH, naar) }, null, null).toString()
                    } catch (e: Exception) { "$e" }
                    val nu = context.contentResolver.query(i.uri, arrayOf("_data", "_size", "generation_modified", "date_modified", "owner_package_name"), null, null, null)?.use { c -> if (c.moveToFirst()) (0..4).joinToString(" ") { k -> "${c.getString(k)}" } else "WEG" }
                    Log.i("LtcProef", "${i.map}/${i.naam} g${i.generatie} -> $uit: $nu")
                }
                Log.i("LtcProef", "klaar ${items.size} in ${SystemClock.elapsedRealtime() - t} ms")
            }
        }
    }
    LaunchedEffect(opdracht) {
        delay(2500)
        items = IndexDatabase.van(context).dao().alleItems().filter { Regex(zoek).containsMatchIn("${it.map}/${it.naam}") }
        Log.i("LtcProef", "start $opdracht: ${items.size}, mag ${MediaStore.canManageMedia(context)}")
        begin = SystemClock.elapsedRealtime()
        if (items.isNotEmpty()) vraag.launch(IntentSenderRequest.Builder(MediaStore.createWriteRequest(context.contentResolver, items.map { it.uri }).intentSender).build())
    }
}
