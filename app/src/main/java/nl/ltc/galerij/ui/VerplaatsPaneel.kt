package nl.ltc.galerij.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import java.time.LocalDate
import nl.ltc.galerij.R
import nl.ltc.galerij.index.MapInfo
import nl.ltc.galerij.miniatuur.omslag
import nl.ltc.galerij.ui.mappen.formatteerAantal
import nl.ltc.galerij.ui.theme.LtcKleuren
import nl.ltc.galerij.verplaats.bibliotheekMappen
import nl.ltc.galerij.verplaats.kiesbareJaren
import nl.ltc.galerij.verplaats.nieuweMapPad
import nl.ltc.galerij.verplaats.relatiefInBibliotheek
import nl.ltc.galerij.verplaats.valideerMapNaam

/** Paneel van onderen (zoals Info) om een doelmap in de Fotobibliotheek te kiezen of een nieuwe map te maken. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VerplaatsPaneel(
    aantal: Int,
    mappen: List<MapInfo>,
    onKiesMap: (String) -> Unit,
    onSluit: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val doelen = remember(mappen) { bibliotheekMappen(mappen) }
    val huidigJaar = remember { LocalDate.now().year }
    val jaren = remember(mappen, huidigJaar) { kiesbareJaren(mappen, huidigJaar) }

    var maakNieuw by remember { mutableStateOf(false) }
    var gekozenJaar by remember { mutableIntStateOf(jaren.firstOrNull() ?: huidigJaar) }
    var naam by remember { mutableStateOf("") }

    ModalBottomSheet(
        onDismissRequest = onSluit,
        sheetState = sheetState,
        containerColor = LtcKleuren.vlak2,
        contentColor = LtcKleuren.tekst,
    ) {
        if (!maakNieuw) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 20.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp),
                ) {
                    Text(
                        text = "Verplaatsen naar",
                        style = MaterialTheme.typography.titleMedium,
                        color = LtcKleuren.tekst,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = "${formatteerAantal(aantal)} gekozen",
                        style = MaterialTheme.typography.bodyMedium,
                        color = LtcKleuren.neutraal,
                    )
                }
                Spacer(modifier = Modifier.height(12.dp))
                HorizontalDivider(color = LtcKleuren.lijn)
                LazyColumn(
                    contentPadding = PaddingValues(vertical = 8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 460.dp),
                ) {
                    item(key = "nieuw") {
                        NieuweMapRij(onClick = { maakNieuw = true })
                    }
                    if (doelen.isEmpty()) {
                        item(key = "leeg") {
                            Text(
                                text = "Nog geen mappen in de Fotobibliotheek",
                                style = MaterialTheme.typography.bodyMedium,
                                color = LtcKleuren.neutraal,
                                modifier = Modifier.padding(horizontal = 20.dp, vertical = 16.dp),
                            )
                        }
                    } else {
                        items(items = doelen, key = { it.pad }) { mapInfo ->
                            val onClick = remember(mapInfo.pad, onKiesMap) { { onKiesMap(mapInfo.pad) } }
                            DoelMapRij(mapInfo = mapInfo, onClick = onClick)
                        }
                    }
                }
            }
        } else {
            val fout = valideerMapNaam(naam)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .imePadding()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 24.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    IconButton(onClick = { maakNieuw = false }) {
                        Icon(
                            painter = painterResource(R.drawable.ic_terug),
                            contentDescription = "Terug",
                            tint = LtcKleuren.tekst,
                        )
                    }
                    Text(
                        text = "Nieuwe map",
                        style = MaterialTheme.typography.titleMedium,
                        color = LtcKleuren.tekst,
                    )
                }
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = "Jaar",
                    style = MaterialTheme.typography.labelLarge,
                    color = LtcKleuren.neutraal,
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                ) {
                    jaren.forEach { jaar ->
                        val aan = jaar == gekozenJaar
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(if (aan) LtcKleuren.accent else LtcKleuren.vlak3)
                                .border(1.dp, if (aan) LtcKleuren.accent else LtcKleuren.lijn, CircleShape)
                                .clickable(role = Role.Button) { gekozenJaar = jaar }
                                .padding(horizontal = 16.dp, vertical = 8.dp),
                        ) {
                            Text(
                                text = jaar.toString(),
                                style = MaterialTheme.typography.labelLarge,
                                color = if (aan) LtcKleuren.vlak0 else LtcKleuren.tekst,
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = "Naam",
                    style = MaterialTheme.typography.labelLarge,
                    color = LtcKleuren.neutraal,
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = naam,
                    onValueChange = { naam = it },
                    singleLine = true,
                    placeholder = {
                        Text(
                            text = "Bijvoorbeeld Barbecue",
                            color = LtcKleuren.neutraal,
                        )
                    },
                    isError = naam.isNotEmpty() && fout != null,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(
                        onDone = {
                            if (fout == null) nieuweMapPad(gekozenJaar, naam)?.let(onKiesMap)
                        },
                    ),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = LtcKleuren.tekst,
                        unfocusedTextColor = LtcKleuren.tekst,
                        focusedBorderColor = LtcKleuren.accent,
                        unfocusedBorderColor = LtcKleuren.lijn,
                        errorBorderColor = LtcKleuren.accent,
                        errorTextColor = LtcKleuren.tekst,
                        cursorColor = LtcKleuren.accent,
                        focusedContainerColor = LtcKleuren.vlak3,
                        unfocusedContainerColor = LtcKleuren.vlak3,
                        errorContainerColor = LtcKleuren.vlak3,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(modifier = Modifier.height(6.dp))
                val ondertekst = when {
                    naam.isNotEmpty() && fout != null -> fout.melding
                    fout == null -> "Pictures/Fotobibliotheek/$gekozenJaar/${naam.trim()}"
                    else -> ""
                }
                if (ondertekst.isNotEmpty()) {
                    Text(
                        text = ondertekst,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (fout != null) LtcKleuren.accent else LtcKleuren.neutraal,
                    )
                }
                Spacer(modifier = Modifier.height(18.dp))
                Button(
                    onClick = { nieuweMapPad(gekozenJaar, naam)?.let(onKiesMap) },
                    enabled = fout == null,
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = LtcKleuren.accent,
                        contentColor = LtcKleuren.vlak0,
                        disabledContainerColor = LtcKleuren.vlak4,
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
    }
}

@Composable
private fun NieuweMapRij(onClick: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 10.dp),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(48.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(LtcKleuren.vlak3),
        ) {
            Text(
                text = "+",
                style = MaterialTheme.typography.headlineSmall,
                color = LtcKleuren.accent,
            )
        }
        Text(
            text = "Nieuwe map",
            style = MaterialTheme.typography.titleMedium,
            color = LtcKleuren.accent,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun DoelMapRij(mapInfo: MapInfo, onClick: () -> Unit) {
    val omslag = remember(mapInfo.omslagId, mapInfo.omslagIsVideo, mapInfo.omslagGeneratie) { mapInfo.omslag }
    val onder = remember(mapInfo.pad) { relatiefInBibliotheek(mapInfo.pad) }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 8.dp),
    ) {
        AsyncImage(
            model = omslag,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(48.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(LtcKleuren.vlak3),
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = mapInfo.naam,
                style = MaterialTheme.typography.titleSmall,
                color = LtcKleuren.tekst,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (onder.isNotEmpty()) {
                Text(
                    text = onder,
                    style = MaterialTheme.typography.bodySmall,
                    color = LtcKleuren.neutraal,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Text(
            text = formatteerAantal(mapInfo.aantal),
            style = MaterialTheme.typography.bodyMedium,
            color = LtcKleuren.neutraal,
        )
    }
}

/** Balk onderin na het verplaatsen, in dezelfde stijl als TerugzetBalk. */
@Composable
internal fun VerplaatsBalk(
    tekst: String,
    onTerugzetten: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier
            .padding(horizontal = 12.dp)
            .fillMaxWidth()
            .background(LtcKleuren.vlak2, RoundedCornerShape(20.dp))
            .padding(start = 18.dp, end = 10.dp, top = 8.dp, bottom = 8.dp),
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_verplaatsen),
            contentDescription = null,
            tint = LtcKleuren.neutraal,
            modifier = Modifier.size(22.dp),
        )
        Text(
            text = tekst,
            style = MaterialTheme.typography.titleSmall,
            color = LtcKleuren.tekst,
            modifier = Modifier.weight(1f),
        )
        if (onTerugzetten != null) {
            Button(
                onClick = onTerugzetten,
                shape = CircleShape,
                contentPadding = PaddingValues(horizontal = 18.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = LtcKleuren.accent,
                    contentColor = LtcKleuren.vlak0,
                ),
            ) {
                Text(text = "Terugzetten", style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}
