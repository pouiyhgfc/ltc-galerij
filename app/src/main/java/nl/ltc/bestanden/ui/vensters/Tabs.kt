package nl.ltc.bestanden.ui.vensters

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import nl.ltc.bestanden.R
import nl.ltc.bestanden.kern.Item
import nl.ltc.bestanden.kern.Ruimte
import nl.ltc.bestanden.kern.Zoeker
import nl.ltc.bestanden.openen.openBestand
import nl.ltc.bestanden.ui.AppModel
import nl.ltc.bestanden.ui.BestandPlaatje
import nl.ltc.bestanden.ui.HOOFDMAP
import nl.ltc.bestanden.ui.Keuzes
import nl.ltc.bestanden.ui.Knop
import nl.ltc.bestanden.ui.Kop
import nl.ltc.bestanden.ui.Uitleg
import nl.ltc.bestanden.ui.Venster
import nl.ltc.bestanden.ui.grootteTekst
import nl.ltc.bestanden.ui.leesbaarPad
import nl.ltc.bestanden.ui.naamVan
import nl.ltc.bestanden.ui.theme.LtcKleuren

/** Een rij met een map of bestand buiten de boom, met de plek eronder. */
@Composable
fun PlekRij(pad: String, naam: String, isMap: Boolean, onder: String, onTik: () -> Unit, gewijzigd: Long = 0, grootte: Long = 0, rechts: @Composable () -> Unit = {}) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().clickable(onClick = onTik).heightIn(min = 60.dp).padding(start = 14.dp, end = 4.dp),
    ) {
        if (isMap) {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.size(38.dp)) {
                Icon(painterResource(R.drawable.ic_map), null, tint = LtcKleuren.tekst, modifier = Modifier.size(26.dp))
            }
        } else {
            BestandPlaatje(pad, naam, gewijzigd, grootte)
        }
        Column(Modifier.weight(1f).padding(start = 10.dp, top = 8.dp, bottom = 8.dp)) {
            Text(naam, style = MaterialTheme.typography.titleSmall, color = LtcKleuren.tekst, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(onder, style = MaterialTheme.typography.labelMedium, color = LtcKleuren.neutraal, maxLines = 1, overflow = TextOverflow.StartEllipsis)
        }
        rechts()
    }
}

@Composable
fun FavorietenScherm(model: AppModel) {
    Column(Modifier.fillMaxSize()) {
        Kop("Favorieten")
        if (model.favorieten.isEmpty()) {
            Uitleg("Houd in Mappen een map ingedrukt en kies Meer, Bij favorieten. Dan staat hij hier.", Modifier.padding(18.dp))
        }
        val bestaat by produceState(emptyMap<String, Boolean>(), model.favorieten) {
            value = withContext(Dispatchers.IO) { model.favorieten.associateWith { File(it).isDirectory } }
        }
        LazyColumn {
            items(model.favorieten, key = { it }) { pad ->
                PlekRij(
                    pad, naamVan(pad), true,
                    if (bestaat[pad] == false) "Niet gevonden" else leesbaarPad(pad.substringBeforeLast('/')),
                    onTik = { model.toonInMappen(pad) },
                ) { Knop(R.drawable.ic_ster_vol, "Uit favorieten", { model.wisselFavoriet(pad) }, LtcKleuren.accent) }
            }
        }
    }
}

@Composable
fun ZoekScherm(model: AppModel) {
    val context = LocalContext.current
    val focus = remember { FocusRequester() }
    val beheer = LocalFocusManager.current
    var tekst by rememberSaveable { mutableStateOf("") }
    var overal by rememberSaveable { mutableStateOf(true) }
    val raak = remember { mutableStateListOf<Item>() }
    var bezig by remember { mutableStateOf(false) }
    var gezocht by rememberSaveable { mutableStateOf("") }
    val staat by model.paneel.boom.staat.collectAsStateWithLifecycle()
    val map = staat.huidigeMap

    LaunchedEffect(Unit) { if (tekst.isEmpty()) focus.requestFocus() }
    LaunchedEffect(tekst, overal) {
        raak.clear()
        bezig = false
        if (tekst.trim().length < 2) return@LaunchedEffect
        delay(300)
        bezig = true
        val begin = if (overal) model.opslagen.alle().map { it.wortel } else listOf(File(map))
        Zoeker().zoek(begin, tekst, model.weergave.metVerborgen).collect { groep ->
            // meer dan dit bekijkt niemand, en zo blijft de lijst licht
            if (raak.size < MEESTE) raak.addAll(groep.take(MEESTE - raak.size))
        }
        bezig = false
        gezocht = tekst
    }

    Column(Modifier.fillMaxSize()) {
        Kop("Zoeken")
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 14.dp).fillMaxWidth().background(LtcKleuren.vlak3, RoundedCornerShape(16.dp)).height(54.dp).padding(start = 16.dp),
        ) {
            Box(Modifier.weight(1f)) {
                if (tekst.isEmpty()) Text("Deel van een naam", style = MaterialTheme.typography.bodyLarge, color = LtcKleuren.neutraal)
                BasicTextField(
                    tekst, { tekst = it },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyLarge.copy(color = LtcKleuren.tekst),
                    cursorBrush = SolidColor(LtcKleuren.accent),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions { beheer.clearFocus() },
                    modifier = Modifier.fillMaxWidth().focusRequester(focus),
                )
            }
            if (tekst.isNotEmpty()) Knop(R.drawable.ic_sluiten, "Leegmaken", { tekst = ""; focus.requestFocus() }, LtcKleuren.neutraal)
        }
        Keuzes(listOf(true to "Overal", false to "In ${naamVan(map)}"), overal, { overal = it }, Modifier.padding(14.dp))
        Box(Modifier.fillMaxWidth().height(3.dp).padding(horizontal = 14.dp)) {
            if (bezig) LinearProgressIndicator(color = LtcKleuren.accent, trackColor = LtcKleuren.vlak3, modifier = Modifier.fillMaxWidth())
        }
        if (!bezig && raak.isEmpty() && gezocht == tekst && tekst.trim().length >= 2) Uitleg("Niets gevonden.", Modifier.padding(18.dp))
        LazyColumn(Modifier.fillMaxSize()) {
            items(raak, key = { it.pad }) { item ->
                PlekRij(
                    item.pad, item.naam, item.isMap, leesbaarPad(item.pad.substringBeforeLast('/')),
                    onTik = { if (item.isMap) model.toonInMappen(item.pad) else context.openBestand(item.pad) },
                    gewijzigd = item.gewijzigd, grootte = item.grootte,
                ) { if (!item.isMap) Knop(R.drawable.ic_map, "Toon in map", { model.toonInMappen(item.pad) }, LtcKleuren.neutraal) }
            }
        }
    }
}

private const val MEESTE = 500

@Composable
fun OpslagScherm(model: AppModel) {
    val context = LocalContext.current
    var keer by remember { mutableStateOf(0) }
    var geteld by remember { mutableLongStateOf(0) }
    var map by rememberSaveable { mutableStateOf(HOOFDMAP) }
    val ruimte by produceState<Ruimte?>(null, keer) {
        value = null
        val hier = this
        value = withContext(Dispatchers.IO) { Ruimte.meet(File(HOOFDMAP), { !hier.isActive }) { geteld = it } }
    }
    val inhoud by produceState(emptyList<Pair<Item, Long>>(), ruimte, map) {
        value = withContext(Dispatchers.IO) { ruimte?.kinderen(File(map)).orEmpty() }
    }
    val wortel = remember { File(HOOFDMAP) }
    val totaal = remember(keer) { wortel.totalSpace }
    val vrij = remember(keer) { wortel.usableSpace }
    if (map != HOOFDMAP) androidx.activity.compose.BackHandler { map = map.substringBeforeLast('/') }

    Column(Modifier.fillMaxSize()) {
        Kop(if (map == HOOFDMAP) "Opslag" else naamVan(map), if (map == HOOFDMAP) null else ({ map = map.substringBeforeLast('/') })) {
            if (map != HOOFDMAP) Knop(R.drawable.ic_map, "Toon in Mappen", { model.toonInMappen(map) })
            Knop(R.drawable.ic_ongedaan, "Opnieuw meten", { geteld = 0; keer++ })
        }
        LazyColumn(Modifier.fillMaxSize()) {
            if (map == HOOFDMAP) {
                item(key = "totaal") {
                    Column(Modifier.padding(horizontal = 18.dp, vertical = 6.dp)) {
                        Text("${grootteTekst(vrij)} vrij", style = MaterialTheme.typography.titleLarge, color = LtcKleuren.tekst)
                        Uitleg("van ${grootteTekst(totaal)}", Modifier.padding(bottom = 10.dp))
                        Deel(1f - vrij.toFloat() / totaal.coerceAtLeast(1))
                        if (ruimte == null) Uitleg("Bezig met meten: ${grootteTekst(geteld)}", Modifier.padding(top = 14.dp))
                    }
                }
                item(key = "bak") {
                    PlekRij(HOOFDMAP, "Prullenbak", true, "Leegmaken geeft ruimte terug", { model.venster = Venster.Prullenbak })
                }
            }
            val grootste = inhoud.firstOrNull()?.second?.coerceAtLeast(1) ?: 1
            items(inhoud, key = { it.first.pad }) { (item, bytes) ->
                Column(Modifier.clickable { if (item.isMap) map = item.pad else context.openBestand(item.pad) }.padding(horizontal = 18.dp, vertical = 10.dp)) {
                    Row {
                        Text(item.naam, style = MaterialTheme.typography.titleSmall, color = LtcKleuren.tekst, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                        Text(grootteTekst(bytes), style = MaterialTheme.typography.labelLarge, color = LtcKleuren.neutraal, modifier = Modifier.padding(start = 12.dp))
                    }
                    Spacer(Modifier.height(8.dp))
                    Deel(bytes.toFloat() / grootste, 5)
                }
            }
            if (ruimte != null && map == HOOFDMAP) {
                item(key = "uitleg") { Uitleg("Apps zelf en hun eigen gegevens mag geen enkele bestandsbeheerder meten. Die staan er niet bij.", Modifier.padding(18.dp)) }
            }
        }
    }
}

@Composable
private fun Deel(deel: Float, hoogte: Int = 9) {
    Box(Modifier.fillMaxWidth().height(hoogte.dp).clip(CircleShape).background(LtcKleuren.vlak3)) {
        Box(Modifier.fillMaxWidth(deel.coerceIn(0.004f, 1f)).height(hoogte.dp).background(LtcKleuren.accent, CircleShape))
    }
}
