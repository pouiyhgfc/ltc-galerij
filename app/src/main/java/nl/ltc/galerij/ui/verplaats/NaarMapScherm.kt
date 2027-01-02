package nl.ltc.galerij.ui.verplaats

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import nl.ltc.galerij.R
import nl.ltc.galerij.index.IndexDatabase
import nl.ltc.galerij.index.MapInfo
import nl.ltc.galerij.miniatuur.omslag
import nl.ltc.galerij.regels.Verbergregel
import nl.ltc.galerij.ui.mappen.formatteerAantal
import nl.ltc.galerij.ui.theme.LtcKleuren
import nl.ltc.galerij.verplaats.NaamKeuring
import nl.ltc.galerij.verplaats.bepaalNieuweMapDoel
import nl.ltc.galerij.verplaats.bibliotheekMappen
import nl.ltc.galerij.verplaats.keurMapnaam
import nl.ltc.galerij.verplaats.kiesJaar
import nl.ltc.galerij.verplaats.kortBibliotheekPad
import java.time.LocalDate

/** Volledig scherm om een doelmap onder Pictures/Fotobibliotheek te kiezen of een nieuwe map aan te maken. */
@Composable
fun NaarMapScherm(
    ids: List<Long>,
    onTerug: () -> Unit,
    onKiesMap: (String) -> Unit,
) {
    val context = LocalContext.current
    val dao = remember(context) { IndexDatabase.van(context).dao() }
    val mappen by dao.mappen().collectAsState(initial = null)
    val jaar by produceState(initialValue = LocalDate.now().year, ids) {
        value = withContext(Dispatchers.IO) {
            val items = ids.chunked(500).flatMap { dao.itemsOpIds(it) }
            kiesJaar(items)
        }
    }

    var nieuweMapOpen by rememberSaveable { mutableStateOf(false) }
    var invoer by rememberSaveable { mutableStateOf("") }

    BackHandler {
        if (nieuweMapOpen) nieuweMapOpen = false else onTerug()
    }

    val bibMappen = remember(mappen) { mappen?.let { bibliotheekMappen(it) }.orEmpty() }
    val alleMappaden = remember(mappen) { mappen?.map { it.pad }.orEmpty() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(LtcKleuren.vlak0)
            .navigationBarsPadding(),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .height(72.dp)
                .padding(start = 6.dp, end = 16.dp),
        ) {
            IconButton(onClick = { if (nieuweMapOpen) nieuweMapOpen = false else onTerug() }) {
                Icon(
                    painter = painterResource(R.drawable.ic_terug),
                    contentDescription = "Terug",
                    tint = LtcKleuren.tekst,
                )
            }
            Text(
                text = if (nieuweMapOpen) "Nieuwe map" else "Naar map",
                style = MaterialTheme.typography.headlineSmall,
                color = LtcKleuren.tekst,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
        }

        if (nieuweMapOpen) {
            NieuweMapInvoer(
                jaar = jaar,
                invoer = invoer,
                bestaandeMappen = alleMappaden,
                onInvoer = { invoer = it },
                onBevestig = onKiesMap,
            )
        } else {
            LazyColumn(
                contentPadding = PaddingValues(bottom = 16.dp),
                modifier = Modifier.fillMaxSize(),
            ) {
                item(key = "nieuwe_map", contentType = "nieuwe_map") {
                    NieuweMapRij(
                        jaar = jaar,
                        onClick = { nieuweMapOpen = true },
                    )
                }
                if (mappen != null && bibMappen.isEmpty()) {
                    item(key = "leeg", contentType = "leeg") {
                        Text(
                            text = "Nog geen mappen in Fotobibliotheek",
                            style = MaterialTheme.typography.bodyMedium,
                            color = LtcKleuren.neutraal,
                            modifier = Modifier.padding(horizontal = 18.dp, vertical = 20.dp),
                        )
                    }
                } else {
                    items(
                        items = bibMappen,
                        key = { it.pad },
                        contentType = { "map" },
                    ) { mapInfo ->
                        val onClick = remember(mapInfo.pad, onKiesMap) { { onKiesMap(mapInfo.pad) } }
                        DoelMapRij(mapInfo = mapInfo, onClick = onClick)
                    }
                }
            }
        }
    }
}

@Composable
private fun NieuweMapRij(jaar: Int, onClick: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 10.dp),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(64.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(LtcKleuren.vlak2),
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_nieuwe_map),
                contentDescription = null,
                tint = LtcKleuren.accent,
                modifier = Modifier.size(28.dp),
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "Nieuwe map",
                style = MaterialTheme.typography.titleMedium,
                color = LtcKleuren.tekst,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = "Fotobibliotheek/$jaar/...",
                style = MaterialTheme.typography.bodySmall,
                color = LtcKleuren.neutraal,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun DoelMapRij(mapInfo: MapInfo, onClick: () -> Unit) {
    val omslag = remember(mapInfo.omslagId, mapInfo.omslagIsVideo, mapInfo.omslagGeneratie) { mapInfo.omslag }
    val kortPad = remember(mapInfo.pad) { kortBibliotheekPad(mapInfo.pad) }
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
                text = kortPad,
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

@Composable
private fun NieuweMapInvoer(
    jaar: Int,
    invoer: String,
    bestaandeMappen: List<String>,
    onInvoer: (String) -> Unit,
    onBevestig: (String) -> Unit,
) {
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }

    val keuring = keurMapnaam(invoer)
    val geldigeNaam = (keuring as? NaamKeuring.Geldig)?.naam
    val kandidaatPad = geldigeNaam?.let { "${Verbergregel.BIBLIOTHEEK}/$jaar/$it" }
    val doelPad = geldigeNaam?.let { bepaalNieuweMapDoel(jaar, it, bestaandeMappen) }
    val bestaatAl = doelPad != null && kandidaatPad != null && bestaandeMappen.any { it.equals(kandidaatPad, ignoreCase = true) }
    val getoondDoel = if (doelPad != null) {
        kortBibliotheekPad(doelPad)
    } else {
        "Fotobibliotheek/$jaar/${invoer.trim()}"
    }

    Column(
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier
            .fillMaxSize()
            .imePadding()
            .padding(horizontal = 18.dp, vertical = 8.dp),
    ) {
        Box(
            contentAlignment = Alignment.CenterStart,
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
                .background(LtcKleuren.vlak2, RoundedCornerShape(16.dp))
                .border(1.dp, LtcKleuren.lijn, RoundedCornerShape(16.dp))
                .padding(horizontal = 16.dp),
        ) {
            BasicTextField(
                value = invoer,
                onValueChange = onInvoer,
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyLarge.copy(color = LtcKleuren.tekst),
                cursorBrush = SolidColor(LtcKleuren.accent),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = {
                    if (doelPad != null) onBevestig(doelPad)
                }),
                decorationBox = { veld ->
                    Box(contentAlignment = Alignment.CenterStart) {
                        if (invoer.isEmpty()) {
                            Text(
                                text = "Naam van de map",
                                style = MaterialTheme.typography.bodyLarge,
                                color = LtcKleuren.neutraal,
                            )
                        }
                        veld()
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(focus),
            )
        }

        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = "Doel",
                style = MaterialTheme.typography.labelMedium,
                color = LtcKleuren.neutraal,
            )
            Text(
                text = getoondDoel,
                style = MaterialTheme.typography.bodyMedium,
                color = LtcKleuren.tekst,
            )
            if (invoer.isNotEmpty() && keuring is NaamKeuring.Ongeldig) {
                Text(
                    text = keuring.reden.melding,
                    style = MaterialTheme.typography.bodySmall,
                    color = LtcKleuren.accent,
                )
            } else if (bestaatAl) {
                Text(
                    text = "Bestaande map wordt gebruikt",
                    style = MaterialTheme.typography.bodySmall,
                    color = LtcKleuren.neutraal,
                )
            }
        }

        Button(
            onClick = { if (doelPad != null) onBevestig(doelPad) },
            enabled = doelPad != null,
            shape = CircleShape,
            colors = ButtonDefaults.buttonColors(
                containerColor = LtcKleuren.accent,
                contentColor = LtcKleuren.vlak0,
                disabledContainerColor = LtcKleuren.vlak3,
                disabledContentColor = LtcKleuren.neutraal,
            ),
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp),
        ) {
            Text(text = "Verplaatsen", style = MaterialTheme.typography.labelLarge)
        }
    }
}
