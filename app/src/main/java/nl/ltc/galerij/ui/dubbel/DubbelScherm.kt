package nl.ltc.galerij.ui.dubbel

import android.app.Activity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import nl.ltc.galerij.R
import nl.ltc.galerij.dubbel.DubbelGroep
import nl.ltc.galerij.dubbel.DubbelVoortgang
import nl.ltc.galerij.dubbel.mindere
import nl.ltc.galerij.index.MediaItem
import nl.ltc.galerij.prullenbak.Wachtrij
import nl.ltc.galerij.prullenbak.magDirect
import nl.ltc.galerij.prullenbak.prullenbakVraag
import nl.ltc.galerij.ui.alles.MiniatuurCel
import nl.ltc.galerij.ui.mappen.formatteerAantal
import nl.ltc.galerij.ui.theme.LtcKleuren
import nl.ltc.galerij.ui.viewer.formatteerAfmetingen
import nl.ltc.galerij.ui.viewer.formatteerGrootte

/** Zoveel foto's tegelijk vragen kan Android aan. */
private const val MEESTE_TEGELIJK = 500

/** Foto's die er vaker op staan. De app vinkt alleen aan wat precies gelijk is; de gebruiker beslist en gooit weg. */
@Composable
fun DubbelScherm(onBekijk: (ids: List<Long>, id: Long) -> Unit) {
    val viewModel: DubbelViewModel = viewModel()
    val staat by viewModel.staat.collectAsState()
    val voortgang by viewModel.voortgang.collectAsState()
    val context = LocalContext.current
    val wachtrij = remember(context) { Wachtrij.van(context) }

    val bezig = voortgang != null || staat.groepen == null
    val scherm = LocalView.current
    DisposableEffect(scherm, bezig) {
        scherm.keepScreenOn = bezig
        onDispose { scherm.keepScreenOn = false }
    }

    var gevraagd by remember { mutableStateOf<List<MediaItem>>(emptyList()) }
    val vraag = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { antwoord ->
        if (antwoord.resultCode == Activity.RESULT_OK) {
            wachtrij.legWeg(gevraagd, gedaan = true)
            viewModel.isWeg(gevraagd.mapTo(HashSet()) { it.id })
        }
        gevraagd = emptyList()
    }

    val groepen = staat.groepen
    if (groepen == null) {
        Box(modifier = Modifier.fillMaxSize().padding(horizontal = 18.dp, vertical = 12.dp)) { Zoekt(voortgang) }
        return
    }
    if (groepen.isEmpty()) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(text = "Geen dubbele foto's gevonden", color = LtcKleuren.neutraal)
        }
        return
    }

    val precies = remember(groepen) { groepen.filter { it.precies } }
    val lijkt = remember(groepen) { groepen.filter { !it.precies } }
    val weg = remember(groepen, staat.weg) { groepen.flatMap { groep -> groep.items.filter { it.id in staat.weg } } }

    Column(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            contentPadding = PaddingValues(bottom = 24.dp),
            modifier = Modifier.weight(1f),
        ) {
            if (voortgang != null) {
                item(key = "bezig") { Box(modifier = Modifier.padding(horizontal = 18.dp, vertical = 8.dp)) { Zoekt(voortgang) } }
            }
            deel(
                titel = "Precies hetzelfde",
                uitleg = "Hier is geen verschil tussen. Er blijft er altijd één staan.",
                groepen = precies,
                weg = staat.weg,
                viewModel = viewModel,
                onBekijk = onBekijk,
            )
            deel(
                titel = "Lijkt hetzelfde",
                uitleg = "Dezelfde foto, maar bijvoorbeeld kleiner of via WhatsApp. De beste staat vooraan. Alleen precieze kopieën zijn al aangevinkt; de rest kies je zelf.",
                groepen = lijkt,
                weg = staat.weg,
                viewModel = viewModel,
                onBekijk = onBekijk,
            )
        }
        if (weg.isNotEmpty()) {
            Button(
                onClick = {
                    if (magDirect(context)) {
                        wachtrij.legWeg(weg, gedaan = false)
                        viewModel.isWeg(staat.weg)
                    } else {
                        gevraagd = weg.take(MEESTE_TEGELIJK)
                        vraag.launch(prullenbakVraag(context, gevraagd, erin = true))
                    }
                },
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(containerColor = LtcKleuren.accent, contentColor = LtcKleuren.vlak0),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 12.dp)
                    .height(48.dp),
            ) {
                Text(
                    text = "${formatteerAantal(weg.size)} naar de prullenbak, ${formatteerGrootte(weg.sumOf { it.grootte })}",
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        }
    }
}

private fun LazyListScope.deel(
    titel: String,
    uitleg: String,
    groepen: List<DubbelGroep>,
    weg: Set<Long>,
    viewModel: DubbelViewModel,
    onBekijk: (ids: List<Long>, id: Long) -> Unit,
) {
    if (groepen.isEmpty()) return
    item(key = titel, contentType = "kop") {
        val alles = groepen.all { groep -> weg.containsAll(mindere(groep)) }
        Column(modifier = Modifier.padding(start = 18.dp, end = 18.dp, top = 12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = titel,
                    style = MaterialTheme.typography.titleLarge,
                    color = LtcKleuren.tekst,
                    modifier = Modifier.weight(1f),
                )
                TextButton(onClick = { viewModel.zetAlles(groepen, aan = !alles) }) {
                    Text(text = if (alles) "Alles uit" else "Alles aan", color = LtcKleuren.accent)
                }
            }
            Text(text = uitleg, style = MaterialTheme.typography.bodyMedium, color = LtcKleuren.neutraal)
        }
    }
    items(items = groepen, key = { "g${it.items.first().id}" }, contentType = { "groep" }) { groep ->
        Groep(groep = groep, weg = weg, onTik = { viewModel.tik(groep, it) }, onBekijk = onBekijk)
    }
}

@Composable
private fun Groep(
    groep: DubbelGroep,
    weg: Set<Long>,
    onTik: (Long) -> Unit,
    onBekijk: (ids: List<Long>, id: Long) -> Unit,
) {
    Column(modifier = Modifier.padding(top = 14.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(start = 18.dp, end = 10.dp),
        ) {
            Text(
                text = "${groep.items.size} keer",
                style = MaterialTheme.typography.titleSmall,
                color = LtcKleuren.tekst,
                modifier = Modifier.weight(1f),
            )
            TextButton(onClick = { onBekijk(groep.items.map { it.id }, groep.items.first().id) }) {
                Text(text = "Groot bekijken", color = LtcKleuren.neutraal)
            }
        }
        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 18.dp),
        ) {
            groep.items.forEach { item ->
                Kaartje(item = item, gaatWeg = item.id in weg, toonPlek = !groep.precies, onTik = { onTik(item.id) })
            }
        }
    }
}

@Composable
private fun Kaartje(item: MediaItem, gaatWeg: Boolean, toonPlek: Boolean, onTik: () -> Unit) {
    Column(
        modifier = Modifier
            .width(132.dp)
            .semantics(mergeDescendants = true) { stateDescription = if (gaatWeg) "Gaat weg" else "Blijft" },
    ) {
        Box(modifier = Modifier.clip(RoundedCornerShape(12.dp))) {
            MiniatuurCel(item = item, onClick = onTik)
            if (gaatWeg) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .matchParentSize()
                        .background(LtcKleuren.vlak0.copy(alpha = 0.55f))
                        .border(2.dp, LtcKleuren.accent, RoundedCornerShape(12.dp)),
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_verwijderen),
                        contentDescription = null,
                        tint = LtcKleuren.accent,
                        modifier = Modifier.size(30.dp),
                    )
                }
            }
        }
        Text(
            text = if (gaatWeg) "Gaat weg" else "Blijft",
            style = MaterialTheme.typography.labelMedium,
            color = if (gaatWeg) LtcKleuren.accent else LtcKleuren.tekst,
            modifier = Modifier.padding(top = 6.dp),
        )
        Regel(item.map.substringAfterLast('/'))
        Regel(listOfNotNull(formatteerAfmetingen(item.breedte, item.hoogte), formatteerGrootte(item.grootte)).joinToString("\n"), regels = 2)
        if (toonPlek) Regel(if (item.lat != null) "Met plek" else "Zonder plek")
    }
}

@Composable
private fun Regel(tekst: String, regels: Int = 1) {
    Text(
        text = tekst,
        style = MaterialTheme.typography.bodySmall,
        color = LtcKleuren.neutraal,
        maxLines = regels,
        overflow = TextOverflow.Ellipsis,
    )
}

@Composable
private fun Zoekt(voortgang: DubbelVoortgang?) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = if (voortgang?.controleert == true) "Kopieën controleren" else "Foto's vergelijken",
            style = MaterialTheme.typography.titleMedium,
            color = LtcKleuren.tekst,
        )
        Text(
            text = if (voortgang == null) {
                "Begint zo."
            } else {
                "${formatteerAantal(voortgang.gedaan)} van ${formatteerAantal(voortgang.totaal)}. De eerste keer duurt dit even; je kunt tussendoor stoppen."
            },
            style = MaterialTheme.typography.bodyMedium,
            color = LtcKleuren.neutraal,
            modifier = Modifier.padding(top = 4.dp, bottom = 10.dp),
        )
        if (voortgang != null) {
            LinearProgressIndicator(
                progress = { voortgang.gedaan / voortgang.totaal.coerceAtLeast(1).toFloat() },
                color = LtcKleuren.accent,
                trackColor = LtcKleuren.lijn,
                modifier = Modifier.fillMaxWidth().height(6.dp),
            )
        }
    }
}
