package nl.ltc.galerij.ui.mappen

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import nl.ltc.galerij.index.MapInfo
import nl.ltc.galerij.miniatuur.omslag
import nl.ltc.galerij.regels.Verbergregel
import nl.ltc.galerij.ui.theme.LtcKleuren

/** Eigen mappen twee naast elkaar, mappen van andere apps drie naast elkaar. */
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
    val dubbel = remember(lijst) { dubbeleNamen(lijst) }

    LazyVerticalGrid(
        columns = GridCells.Fixed(6),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 16.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        items(
            items = eigen,
            key = { it.pad },
            contentType = { "map" },
            span = { GridItemSpan(3) },
        ) { mapInfo -> Tegel(mapInfo, dubbel, klein = false, onMap) }

        if (vanApps.isNotEmpty()) {
            item(
                key = "kop-van-apps",
                contentType = "kop",
                span = { GridItemSpan(maxLineSpan) },
            ) {
                Column(modifier = Modifier.padding(top = 14.dp)) {
                    Text(
                        text = "Van andere apps",
                        style = MaterialTheme.typography.titleLarge,
                        color = LtcKleuren.tekst,
                    )
                    Text(
                        text = "Staan niet in Alles en Kaart",
                        style = MaterialTheme.typography.bodyMedium,
                        color = LtcKleuren.neutraal,
                    )
                }
            }
            items(
                items = vanApps,
                key = { it.pad },
                contentType = { "app-map" },
                span = { GridItemSpan(2) },
            ) { mapInfo -> Tegel(mapInfo, dubbel, klein = true, onMap) }
        }
    }
}

@Composable
private fun Tegel(
    mapInfo: MapInfo,
    dubbel: Set<String>,
    klein: Boolean,
    onMap: (String) -> Unit,
) {
    val omslag = remember(mapInfo.omslagId, mapInfo.omslagIsVideo, mapInfo.omslagGeneratie) { mapInfo.omslag }
    val onClick = remember(mapInfo.pad, onMap) { { onMap(mapInfo.pad) } }
    MapTegel(
        omslag = omslag,
        naam = mapInfo.naam,
        onderregel = mapOnderregel(mapInfo, dubbel),
        onClick = onClick,
        klein = klein,
    )
}
