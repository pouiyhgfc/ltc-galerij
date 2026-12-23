package nl.ltc.galerij.ui.mappen

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import coil3.compose.AsyncImage
import nl.ltc.galerij.index.HOOFDVOLUME
import nl.ltc.galerij.index.MapInfo
import nl.ltc.galerij.miniatuur.omslag
import nl.ltc.galerij.ui.theme.LtcKleuren

/** Alle mappen onder elkaar, de map met de nieuwste foto bovenaan. Ook die van WhatsApp en andere apps. */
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

    LazyColumn(
        contentPadding = PaddingValues(bottom = 16.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        items(
            items = lijst,
            key = { it.pad },
            contentType = { "map" },
        ) { mapInfo ->
            val onClick = remember(mapInfo.pad, onMap) { { onMap(mapInfo.pad) } }
            MapRij(mapInfo = mapInfo, onClick = onClick)
        }
    }
}

@Composable
private fun MapRij(mapInfo: MapInfo, onClick: () -> Unit) {
    val omslag = remember(mapInfo.omslagId, mapInfo.omslagIsVideo, mapInfo.omslagGeneratie) { mapInfo.omslag }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 8.dp),
    ) {
        AsyncImage(
            model = omslag,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(64.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(LtcKleuren.vlak2),
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = mapInfo.naam,
                style = MaterialTheme.typography.titleMedium,
                color = LtcKleuren.tekst,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = mapInfo.pad.removePrefix("$HOOFDVOLUME/"),
                style = MaterialTheme.typography.bodySmall,
                color = LtcKleuren.neutraal,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Text(
            text = formatteerAantal(mapInfo.aantal),
            style = MaterialTheme.typography.bodyMedium,
            color = LtcKleuren.neutraal,
        )
    }
}
