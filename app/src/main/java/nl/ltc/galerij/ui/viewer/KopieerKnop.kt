package nl.ltc.galerij.ui.viewer

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.util.Log
import android.widget.Toast
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import kotlinx.coroutines.delay
import nl.ltc.galerij.R
import nl.ltc.galerij.index.MediaItem
import nl.ltc.galerij.index.uri
import nl.ltc.galerij.ui.theme.LtcKleuren

private const val VINKJE_MS = 1_800L

/** Zet de foto op het klembord, om in een andere app te plakken. Even een vinkje laat zien dat het gelukt is. */
@Composable
internal fun KopieerKnop(item: MediaItem) {
    val context = LocalContext.current
    // telt elke keer door, zodat nog eens tikken het vinkje opnieuw laat beginnen
    var gekopieerd by remember(item.id) { mutableIntStateOf(0) }
    LaunchedEffect(item.id, gekopieerd) {
        if (gekopieerd > 0) {
            delay(VINKJE_MS)
            gekopieerd = 0
        }
    }
    IconButton(
        onClick = {
            if (kopieer(context, item)) {
                gekopieerd++
            } else {
                Toast.makeText(context, "Kopiëren lukte niet", Toast.LENGTH_LONG).show()
            }
        },
    ) {
        Icon(
            painter = painterResource(if (gekopieerd > 0) R.drawable.ic_vinkje else R.drawable.ic_kopieren),
            contentDescription = if (gekopieerd > 0) "Gekopieerd" else "Kopiëren",
            tint = if (gekopieerd > 0) LtcKleuren.accent else LtcKleuren.tekst,
        )
    }
}

/** Alleen een verwijzing: Android geeft de app waarin je plakt leesrecht op deze ene foto. */
private fun kopieer(context: Context, item: MediaItem): Boolean = try {
    val klembord = context.getSystemService(ClipboardManager::class.java)
    klembord.setPrimaryClip(ClipData.newUri(context.contentResolver, item.naam, item.uri))
    true
} catch (fout: SecurityException) {
    // de toegang tot deze foto is intussen ingetrokken
    Log.w("LtcKlembord", "foto ${item.id} niet te kopiëren", fout)
    false
}
