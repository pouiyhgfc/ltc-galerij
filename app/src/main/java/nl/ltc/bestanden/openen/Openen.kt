package nl.ltc.bestanden.openen

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.webkit.MimeTypeMap
import android.widget.Toast
import androidx.core.content.FileProvider
import java.io.File
import java.util.Locale

enum class BestandSoort { BEELD, FILM, MUZIEK, DOCUMENT, ZIP, APP, OVERIG }

private val DOCUMENTEN = setOf("pdf", "doc", "docx", "xls", "xlsx", "ppt", "pptx", "odt", "ods", "odp", "txt", "md", "csv", "rtf", "epub")
private val BEELDEN = setOf("jpg", "jpeg", "png", "gif", "webp", "heic", "heif", "avif", "bmp", "dng")
private val FILMS = setOf("mp4", "mov", "mkv", "webm", "3gp", "avi", "m4v")
private val MUZIEK = setOf("mp3", "m4a", "flac", "wav", "ogg", "opus", "aac", "amr")

fun extensie(naam: String): String = naam.substringAfterLast('.', "").lowercase(Locale.ROOT)

/** Alleen op de naam, dus zonder het bestand te openen. */
fun soortVan(naam: String): BestandSoort = when (extensie(naam)) {
    in BEELDEN -> BestandSoort.BEELD
    in FILMS -> BestandSoort.FILM
    in MUZIEK -> BestandSoort.MUZIEK
    in DOCUMENTEN -> BestandSoort.DOCUMENT
    "zip" -> BestandSoort.ZIP
    "apk" -> BestandSoort.APP
    else -> BestandSoort.OVERIG
}

private fun mime(naam: String): String = when (val e = extensie(naam)) {
    "apk" -> "application/vnd.android.package-archive"
    "md" -> "text/plain"
    else -> MimeTypeMap.getSingleton().getMimeTypeFromExtension(e) ?: "*/*"
}

private fun Context.adres(pad: String): Uri = FileProvider.getUriForFile(this, "$packageName.bestanden", File(pad))

/** [kies]: altijd vragen met welke app. */
fun Context.openBestand(pad: String, kies: Boolean = false) {
    val vraag = Intent(Intent.ACTION_VIEW)
        .setDataAndType(adres(pad), mime(pad))
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
    try {
        startActivity(if (kies) Intent.createChooser(vraag, null).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) else vraag)
    } catch (_: ActivityNotFoundException) {
        Toast.makeText(this, "Je hebt geen app die dit kan openen", Toast.LENGTH_SHORT).show()
    }
}

fun Context.deelBestanden(paden: List<String>) {
    val adressen = ArrayList(paden.map { adres(it) })
    val soort = paden.map(::mime).distinct().singleOrNull() ?: "*/*"
    val vraag = if (adressen.size == 1) {
        Intent(Intent.ACTION_SEND).putExtra(Intent.EXTRA_STREAM, adressen.single())
    } else {
        Intent(Intent.ACTION_SEND_MULTIPLE).putParcelableArrayListExtra(Intent.EXTRA_STREAM, adressen)
    }
    vraag.setType(soort).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    // zonder dit krijgt de gekozen app geen toegang tot alle bestanden
    vraag.clipData = ClipData.newRawUri(null, adressen.first()).apply { adressen.drop(1).forEach { addItem(ClipData.Item(it)) } }
    startActivity(Intent.createChooser(vraag, null).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
}
