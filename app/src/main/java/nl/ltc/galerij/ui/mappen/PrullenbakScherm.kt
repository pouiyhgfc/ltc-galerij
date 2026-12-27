package nl.ltc.galerij.ui.mappen

import android.app.Activity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import nl.ltc.galerij.index.MediaItem
import nl.ltc.galerij.index.MediaStoreLezer
import nl.ltc.galerij.index.naarItem
import nl.ltc.galerij.prullenbak.Wachtrij
import nl.ltc.galerij.prullenbak.prullenbakVraag
import nl.ltc.galerij.ui.alles.FOTO_KOLOMMEN
import nl.ltc.galerij.ui.alles.FOTO_RUIMTE
import nl.ltc.galerij.ui.alles.MiniatuurCel
import nl.ltc.galerij.ui.theme.LtcKleuren

/** Wat je de laatste 30 dagen verwijderd hebt. Tikken kiest, de knop onderin zet het terug op zijn oude plek. */
@Composable
fun PrullenbakScherm() {
    val context = LocalContext.current
    var items by remember { mutableStateOf<List<MediaItem>?>(null) }
    var gekozen by remember { mutableStateOf(emptySet<Long>()) }
    var ronde by remember { mutableIntStateOf(0) }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { ronde++ }
    LaunchedEffect(ronde) {
        val nieuw = withContext(Dispatchers.IO) { MediaStoreLezer(context).prullenbak().map { it.naarItem() } }
        items = nieuw
        gekozen = gekozen intersect nieuw.mapTo(HashSet()) { it.id }
    }
    val terug = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { antwoord ->
        if (antwoord.resultCode == Activity.RESULT_OK) {
            Wachtrij.van(context).haalTerug(items.orEmpty().filter { it.id in gekozen })
            ronde++
        }
    }

    val lijst = items ?: return
    if (lijst.isEmpty()) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(text = "De prullenbak is leeg", color = LtcKleuren.neutraal)
        }
        return
    }
    Column(modifier = Modifier.fillMaxSize()) {
        Text(
            text = "Tik aan wat je terug wilt. Android wist alles hier 30 dagen na het verwijderen.",
            style = MaterialTheme.typography.bodyMedium,
            color = LtcKleuren.neutraal,
            modifier = Modifier.padding(start = 18.dp, end = 18.dp, bottom = 14.dp),
        )
        LazyVerticalGrid(
            columns = GridCells.Fixed(FOTO_KOLOMMEN),
            horizontalArrangement = Arrangement.spacedBy(FOTO_RUIMTE),
            verticalArrangement = Arrangement.spacedBy(FOTO_RUIMTE),
            modifier = Modifier.weight(1f),
        ) {
            items(items = lijst, key = { it.id }) { item ->
                val aan = item.id in gekozen
                Box(modifier = Modifier.semantics(mergeDescendants = true) { selected = aan }) {
                    MiniatuurCel(item = item, onClick = { gekozen = if (aan) gekozen - item.id else gekozen + item.id })
                    if (aan) {
                        Box(
                            modifier = Modifier
                                .matchParentSize()
                                .background(LtcKleuren.vlak0.copy(alpha = 0.4f))
                                .border(3.dp, LtcKleuren.accent),
                        )
                    }
                }
            }
        }
        if (gekozen.isNotEmpty()) {
            Button(
                onClick = { terug.launch(prullenbakVraag(context, lijst.filter { it.id in gekozen }, erin = false)) },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 12.dp),
            ) {
                Text("${gekozen.size} terugzetten")
            }
        }
    }
}
