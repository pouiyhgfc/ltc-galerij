package nl.ltc.galerij.prullenbak

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.MediaStore
import android.provider.Settings
import androidx.activity.result.IntentSenderRequest
import nl.ltc.galerij.index.MediaItem
import nl.ltc.galerij.index.uri

/**
 * Zet [items] in de prullenbak ([erin]) of er weer uit. Staat 'Media beheren' uit ([magDirect]), dan vraagt Android eerst
 * om bevestiging. Dit is de enige plek die bestaande bestanden raakt; echt wissen doet de app nooit, dat doet Android na
 * 30 dagen.
 */
fun prullenbakVraag(context: Context, items: List<MediaItem>, erin: Boolean): IntentSenderRequest =
    IntentSenderRequest.Builder(
        MediaStore.createTrashRequest(context.contentResolver, items.map { it.uri }, erin).intentSender,
    ).build()

/** Heeft de gebruiker 'Media beheren' aangezet? Dan komt er geen venster van Android tussen. */
fun magDirect(context: Context): Boolean = MediaStore.canManageMedia(context)

/** Het scherm van Android waar 'Media beheren' aan en uit gaat. */
fun mediaBeherenScherm(context: Context): Intent =
    Intent(Settings.ACTION_REQUEST_MANAGE_MEDIA, Uri.fromParts("package", context.packageName, null))
