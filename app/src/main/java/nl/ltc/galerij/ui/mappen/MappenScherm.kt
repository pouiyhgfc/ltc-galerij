package nl.ltc.galerij.ui.mappen

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import coil3.compose.AsyncImage
import nl.ltc.galerij.index.MapInfo
import nl.ltc.galerij.miniatuur.omslag
import nl.ltc.galerij.regels.Verbergregel
import nl.ltc.galerij.ui.theme.LtcKleuren

@Composable
fun MappenScherm(onMap: (String) -> Unit) {
    val viewModel: MappenViewModel = viewModel()
    val mappen by viewModel.mappen.collectAsState()

    val lijst = mappen ?: return

    if (lijst.isEmpty()) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = "Nog geen mappen gevonden",
                color = LtcKleuren.neutraal,
            )
        }
        return
    }

    val (vanApps, eigen) = remember(lijst) { lijst.partition { Verbergregel.isVerborgen(it.pad) } }

    LazyColumn(modifier = Modifier.fillMaxSize()) {
        items(
            items = eigen,
            key = { it.pad },
            contentType = { "map" },
        ) { mapInfo ->
            val onMapClick = remember(mapInfo.pad, onMap) { { onMap(mapInfo.pad) } }
            MapRij(
                mapInfo = mapInfo,
                onClick = onMapClick,
            )
        }
        if (vanApps.isNotEmpty()) {
            item(key = "kop-van-apps", contentType = "kop") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 12.dp, end = 12.dp, top = 24.dp, bottom = 8.dp),
                ) {
                    Text(
                        text = "Van andere apps",
                        style = MaterialTheme.typography.titleSmall,
                        color = LtcKleuren.accent,
                    )
                    Text(
                        text = "Staan niet in Alles en Kaart",
                        style = MaterialTheme.typography.bodySmall,
                        color = LtcKleuren.neutraal,
                    )
                }
            }
            items(
                items = vanApps,
                key = { it.pad },
                contentType = { "map" },
            ) { mapInfo ->
                val onMapClick = remember(mapInfo.pad, onMap) { { onMap(mapInfo.pad) } }
                MapRij(
                    mapInfo = mapInfo,
                    onClick = onMapClick,
                )
            }
        }
    }
}

@Composable
private fun MapRij(
    mapInfo: MapInfo,
    onClick: () -> Unit,
) {
    val omslag = remember(mapInfo.omslagId, mapInfo.omslagIsVideo, mapInfo.omslagGeneratie) {
        mapInfo.omslag
    }
    val subpad = remember(mapInfo.pad) {
        mapInfo.pad.removePrefix("/storage/emulated/0/")
    }
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .padding(horizontal = 12.dp, vertical = 10.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .background(LtcKleuren.vlak2),
            ) {
                AsyncImage(
                    model = omslag,
                    contentDescription = mapInfo.naam,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = mapInfo.naam,
                        style = MaterialTheme.typography.bodyMedium,
                        color = LtcKleuren.tekst,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (mapInfo.aantal == 1) "1 item" else "${mapInfo.aantal} items",
                        style = MaterialTheme.typography.bodySmall,
                        color = LtcKleuren.neutraal,
                        maxLines = 1,
                    )
                }
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subpad,
                    style = MaterialTheme.typography.bodySmall,
                    color = LtcKleuren.neutraal,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        HorizontalDivider(color = LtcKleuren.lijn)
    }
}
