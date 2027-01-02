package nl.ltc.galerij.prullenbak

import android.app.Activity
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.withResumed
import kotlinx.coroutines.delay

private const val TERUGZETTEN_MS = 8_000L

/** Meer in één keer weigert Android; de rest volgt meteen erna. */
private const val MEESTE_TEGELIJK = 500

/**
 * Laat de balk na 8 s rust verdwijnen en geeft dan alles samen aan Android. Ook wat bij het sluiten van de app bleef
 * liggen, gaat bij de volgende start alsnog weg. Geeft de actie van de knop Terugzetten.
 */
@Composable
fun rememberWachtrijLoper(wachtrij: Wachtrij): () -> Unit {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val balk by wachtrij.balk.collectAsState()

    val gaatErin by wachtrij.gaatErin.collectAsState()
    val vastgehouden by wachtrij.vastgehouden.collectAsState()
    val erin = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { antwoord ->
        val gelukt = antwoord.resultCode == Activity.RESULT_OK
        wachtrij.erinKlaar(gelukt)
        if (!gelukt) Toast.makeText(context, "Verwijderen lukte niet", Toast.LENGTH_LONG).show()
    }
    val eruit = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { antwoord ->
        if (antwoord.resultCode == Activity.RESULT_OK) wachtrij.haalTerug(wachtrij.gaatEruit)
    }

    LaunchedEffect(balk) {
        if (balk.items.isNotEmpty()) {
            delay(TERUGZETTEN_MS)
            wachtrij.sluitBalk()
        }
    }
    LaunchedEffect(balk.items.isEmpty(), vastgehouden, gaatErin.isEmpty()) {
        if (balk.items.isNotEmpty() || gaatErin.isNotEmpty()) return@LaunchedEffect
        val items = wachtrij.aanDeBeurt()
        if (items.isEmpty()) return@LaunchedEffect
        lifecycle.withResumed {
            if (magDirect(context)) {
                val deel = items.take(MEESTE_TEGELIJK)
                wachtrij.gaatErin.value = deel
                erin.launch(prullenbakVraag(context, deel, erin = true))
            } else {
                // 'Media beheren' is intussen uitgezet: dan niet ineens een vraag, maar gewoon laten staan
                wachtrij.haalTerug(items)
            }
        }
    }

    return {
        val nu = wachtrij.balk.value
        wachtrij.sluitBalk()
        if (nu.items.isEmpty()) {
            // net te laat: de balk verdween tijdens het tikken
        } else if (nu.gedaan) {
            wachtrij.gaatEruit = nu.items
            eruit.launch(prullenbakVraag(context, nu.items, erin = false))
        } else {
            wachtrij.haalTerug(nu.items)
        }
    }
}
