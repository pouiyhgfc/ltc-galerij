package nl.ltc.galerij.prullenbak

import android.content.Context
import android.provider.MediaStore
import androidx.activity.result.IntentSenderRequest
import nl.ltc.galerij.index.MediaItem
import nl.ltc.galerij.index.uri

/**
 * Laat Android vragen of [items] naar de prullenbak mogen ([erin]) of er weer uit. Er verandert pas iets als je daar
 * ja zegt. Dit is de enige plek die bestaande bestanden raakt; echt wissen doet de app nooit, dat doet Android na 30 dagen.
 */
fun prullenbakVraag(context: Context, items: List<MediaItem>, erin: Boolean): IntentSenderRequest =
    IntentSenderRequest.Builder(
        MediaStore.createTrashRequest(context.contentResolver, items.map { it.uri }, erin).intentSender,
    ).build()
