package nl.ltc.bestanden.ui.vensters

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import java.io.File
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import nl.ltc.bestanden.BuildConfig
import nl.ltc.bestanden.FOTOBIBLIOTHEEK
import nl.ltc.bestanden.R
import nl.ltc.bestanden.kern.Boom
import nl.ltc.bestanden.kern.Conflict
import nl.ltc.bestanden.kern.Keuze
import nl.ltc.bestanden.kern.MapLezer
import nl.ltc.bestanden.kern.PrulItem
import nl.ltc.bestanden.kern.Reden
import nl.ltc.bestanden.kern.RijSoort
import nl.ltc.bestanden.kern.Ruimte
import nl.ltc.bestanden.kern.Soort
import nl.ltc.bestanden.kern.ZipRegel
import nl.ltc.bestanden.kern.ligtIn
import nl.ltc.bestanden.ui.AppModel
import nl.ltc.bestanden.ui.HoofdKnop
import nl.ltc.bestanden.ui.Keuzes
import nl.ltc.bestanden.ui.Knop
import nl.ltc.bestanden.ui.StilleKnop
import nl.ltc.bestanden.ui.Uitleg
import nl.ltc.bestanden.ui.Venster
import nl.ltc.bestanden.ui.Vinkje
import nl.ltc.bestanden.ui.VolScherm
import nl.ltc.bestanden.ui.aantalTekst
import nl.ltc.bestanden.ui.datumTekst
import nl.ltc.bestanden.ui.grootteTekst
import nl.ltc.bestanden.ui.leesbaarPad
import nl.ltc.bestanden.ui.naamVan
import nl.ltc.bestanden.ui.theme.LtcKleuren

@Composable
fun VensterInhoud(model: AppModel, venster: Venster) {
    val sluit = { model.venster = null }
    when (venster) {
        is Venster.Doel -> DoelScherm(model, venster, sluit)
        is Venster.Conflicten -> ConflictScherm(model, venster, sluit)
        is Venster.NieuweMap -> NaamScherm("Nieuwe map", "in ${naamVan(venster.ouder)}", "", "Maken", { model.motor.naamFout(venster.ouder, it) }, sluit) { naam ->
            model.motor.maakMap(venster.ouder, naam)
        }
        is Venster.Hernoem -> {
            val pad = venster.pad
            NaamScherm("Hernoemen", leesbaarPad(pad.substringBeforeLast('/')), naamVan(pad), "Hernoem", { model.motor.naamFout(pad.substringBeforeLast('/'), it) }, sluit) { naam ->
                model.motor.hernoem(pad, naam).also { if (it == null) model.paneel.kiesNiets() }
            }
        }
        is Venster.Eigenschappen -> EigenschappenScherm(venster.paden, sluit)
        is Venster.ZipBestand -> ZipScherm(model, venster.pad, sluit)
        Venster.Prullenbak -> PrullenbakScherm(model, sluit)
        Venster.Instellingen -> InstellingenScherm(model, sluit)
    }
}

/** Waar moet het heen? Begint bij de map van het andere paneel; een andere map kies je in dezelfde boom. */
@Composable
private fun DoelScherm(model: AppModel, venster: Venster.Doel, sluit: () -> Unit) {
    val scope = rememberCoroutineScope()
    val boom = remember { Boom(MapLezer(), model.weergave) }
    val lijst = rememberLazyListState()
    val staat by boom.staat.collectAsStateWithLifecycle()
    var bezwaar by remember { mutableStateOf<String?>(null) }
    var wacht by remember { mutableStateOf(false) }
    val wat = if (venster.soort == Soort.VERPLAATS) "Verplaats" else "Kopieer"
    LaunchedEffect(boom) {
        boom.begin(model.opslagen.alle(), emptyList(), null)
        boom.toon(model.ander.boom.staat.value.huidigeMap)
        val plek = boom.staat.value.rijen.filter { it.soort != RijSoort.BESTAND }.indexOfFirst { it.huidig }
        if (plek > 3) lijst.scrollToItem(plek - 3)
        // een nieuwe map die hier gemaakt is
        model.motor.gewijzigd.collect { boom.ververs(it) }
    }
    val doel = staat.huidigeMap
    val rijen = remember(staat) { staat.rijen.filter { it.soort == RijSoort.MAP || it.soort == RijSoort.OPSLAG } }
    val vrij by produceState(0L, doel) { value = withContext(Dispatchers.IO) { File(doel).usableSpace } }
    LaunchedEffect(doel) { bezwaar = null }

    VolScherm("$wat ${aantalTekst(venster.bronnen.size)}", sluit) {
        Uitleg(
            if (venster.bronnen.size == 1) naamVan(venster.bronnen.single()) else venster.bronnen.take(3).joinToString { naamVan(it) } + if (venster.bronnen.size > 3) " en meer" else "",
            Modifier.padding(horizontal = 18.dp),
        )
        LazyColumn(state = lijst, modifier = Modifier.weight(1f).padding(top = 8.dp)) {
            items(rijen, key = { it.pad }) { rij ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(if (rij.huidig) LtcKleuren.vlak3 else Color.Transparent)
                        .clickable { scope.launch { boom.tik(rij.pad, eerstKiezen = true) } }
                        .heightIn(min = 50.dp)
                        .padding(start = 16.dp + 18.dp * rij.diepte, end = 14.dp),
                ) {
                    Icon(
                        painterResource(if (rij.soort == RijSoort.OPSLAG) (if (rij.naam == "Telefoon") R.drawable.ic_telefoon else R.drawable.ic_usb) else if (rij.open) R.drawable.ic_map_vol else R.drawable.ic_map),
                        null,
                        tint = if (rij.open) LtcKleuren.accent else LtcKleuren.tekst,
                        modifier = Modifier.size(25.dp),
                    )
                    Text(rij.naam, style = MaterialTheme.typography.titleSmall, color = if (rij.huidig) LtcKleuren.accent else LtcKleuren.tekst, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(start = 14.dp, top = 8.dp, bottom = 8.dp))
                }
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.background(LtcKleuren.vlak2).padding(18.dp)) {
            Text("Naar", style = MaterialTheme.typography.labelMedium, color = LtcKleuren.neutraal)
            Text(leesbaarPad(doel), style = MaterialTheme.typography.titleMedium, color = LtcKleuren.tekst)
            Uitleg(bezwaar ?: if ((venster.bronnen + doel).any { it.ligtIn(FOTOBIBLIOTHEEK) }) "Let op: je laptop houdt je fotobibliotheek bij en kan dit terugzetten." else "${grootteTekst(vrij)} vrij")
            HoofdKnop(
                if (wacht) "Even kijken…" else "$wat naar ${naamVan(doel)}",
                aan = !wacht && bezwaar == null && doel.isNotEmpty(),
                modifier = Modifier.fillMaxWidth(),
                onClick = {
                    wacht = true
                    scope.launch {
                        bezwaar = model.voerUit(venster.soort, venster.bronnen, doel)
                        wacht = false
                    }
                },
            )
        }
    }
}

@Composable
private fun ConflictScherm(model: AppModel, venster: Venster.Conflicten, sluit: () -> Unit) {
    val keuzes = remember(venster) { mutableStateMapOf<Conflict, Keuze>().apply { venster.conflicten.forEach { put(it, it.standaard) } } }
    val aantal = venster.conflicten.size
    val alles = keuzes.values.distinct().singleOrNull()
    VolScherm(if (aantal == 1) "Bestaat al" else "$aantal bestaan al", sluit) {
        Uitleg("In ${naamVan(venster.opdracht.doelMap)} staat al iets met dezelfde naam. Een bestand dat je overschrijft, gaat naar de prullenbak.", Modifier.padding(horizontal = 18.dp))
        val opties = listOf(Keuze.OVERSLAAN to "Overslaan", Keuze.BEIDE to "Beide", Keuze.OVERSCHRIJVEN to "Overschrijf")
        if (aantal > 1) {
            Text("Voor allemaal", style = MaterialTheme.typography.titleSmall, color = LtcKleuren.tekst, modifier = Modifier.padding(start = 18.dp, top = 18.dp))
            Keuzes(opties, alles, { keuze -> venster.conflicten.forEach { keuzes[it] = if (keuze == Keuze.OVERSCHRIJVEN && !it.magOverschrijven) Keuze.BEIDE else keuze } }, Modifier.padding(horizontal = 14.dp, vertical = 8.dp))
        }
        LazyColumn(Modifier.weight(1f)) {
            items(venster.conflicten, key = { it.bron.path }) { c ->
                Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
                    Text(c.bron.name, style = MaterialTheme.typography.titleSmall, color = LtcKleuren.tekst, modifier = Modifier.padding(horizontal = 4.dp))
                    val vergelijk by produceState<Pair<Pair<Long, Long>, Pair<Long, Long>>?>(null, c) {
                        value = withContext(Dispatchers.IO) { (c.bron.length() to c.bron.lastModified()) to (c.doel.length() to c.doel.lastModified()) }
                    }
                    vergelijk?.let { (nieuw, oud) ->
                        if (c.magOverschrijven) Uitleg("Nieuw: ${grootteTekst(nieuw.first)}, ${datumTekst(nieuw.second)}\nStaat er al: ${grootteTekst(oud.first)}, ${datumTekst(oud.second)}", Modifier.padding(horizontal = 4.dp))
                    }
                    Keuzes(if (c.magOverschrijven) opties else opties.take(2), keuzes[c], { keuzes[c] = it })
                }
            }
        }
        HoofdKnop(
            if (alles == Keuze.OVERSLAAN) "Ga door zonder deze" else "Ga door",
            onClick = { model.start(venster.opdracht, keuzes.toMap()) },
            modifier = Modifier.fillMaxWidth().padding(18.dp),
        )
    }
}

@Composable
private fun NaamScherm(titel: String, onder: String, begin: String, knop: String, fout: (String) -> String?, sluit: () -> Unit, klaar: suspend (String) -> String?) {
    val scope = rememberCoroutineScope()
    val focus = remember { FocusRequester() }
    // bij een bestand staat alleen de naam geselecteerd, niet .jpg
    var veld by remember { mutableStateOf(TextFieldValue(begin, TextRange(0, begin.lastIndexOf('.').takeIf { it > 0 } ?: begin.length))) }
    var melding by remember { mutableStateOf<String?>(null) }
    fun doe() {
        val naam = veld.text.trim()
        melding = fout(naam)
        if (melding != null) return
        scope.launch { melding = klaar(naam); if (melding == null) sluit() }
    }
    LaunchedEffect(Unit) { focus.requestFocus() }
    VolScherm(titel, sluit) {
        Column(verticalArrangement = Arrangement.spacedBy(14.dp), modifier = Modifier.padding(18.dp)) {
            Uitleg(onder)
            BasicTextField(
                veld, { veld = it; melding = null },
                singleLine = true,
                textStyle = MaterialTheme.typography.titleMedium.copy(color = LtcKleuren.tekst),
                cursorBrush = SolidColor(LtcKleuren.accent),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions { doe() },
                modifier = Modifier.fillMaxWidth().background(LtcKleuren.vlak3, RoundedCornerShape(16.dp)).padding(18.dp).focusRequester(focus),
            )
            melding?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = LtcKleuren.accent) }
            HoofdKnop(knop, ::doe, Modifier.fillMaxWidth())
        }
    }
}

@Composable
private fun EigenschappenScherm(paden: List<String>, sluit: () -> Unit) {
    val gegevens by produceState<Triple<Long, Int, Long>?>(null, paden) {
        val hier = this
        value = withContext(Dispatchers.IO) {
            var bytes = 0L
            var bestanden = 0
            for (pad in paden) {
                val bestand = File(pad)
                if (bestand.isDirectory) {
                    val r = Ruimte.meet(bestand, { !hier.isActive })?.van(pad) ?: continue
                    bytes += r.bytes
                    bestanden += r.bestanden
                } else {
                    bytes += bestand.length()
                    bestanden++
                }
            }
            Triple(bytes, bestanden, File(paden.first()).lastModified())
        }
    }
    VolScherm(if (paden.size == 1) naamVan(paden.single()) else aantalTekst(paden.size), sluit) {
        Column(verticalArrangement = Arrangement.spacedBy(16.dp), modifier = Modifier.padding(18.dp)) {
            Gegeven("Plek", leesbaarPad(paden.first().substringBeforeLast('/')))
            Gegeven("Grootte", gegevens?.let { grootteTekst(it.first) } ?: "Bezig met tellen")
            gegevens?.let { if (it.second != 1 || paden.size > 1) Gegeven("Bestanden", it.second.toString()) }
            if (paden.size == 1) gegevens?.let { Gegeven("Gewijzigd", datumTekst(it.third)) }
        }
    }
}

@Composable
private fun Gegeven(naam: String, waarde: String) = Column {
    Text(naam, style = MaterialTheme.typography.labelMedium, color = LtcKleuren.neutraal)
    Text(waarde, style = MaterialTheme.typography.titleMedium, color = LtcKleuren.tekst)
}

@Composable
private fun ZipScherm(model: AppModel, pad: String, sluit: () -> Unit) {
    var fout by remember { mutableStateOf<String?>(null) }
    val inhoud by produceState<List<ZipRegel>?>(null, pad) {
        value = try {
            model.motor.zipInhoud(pad)
        } catch (e: IOException) {
            fout = e.message
            null
        }
    }
    VolScherm(naamVan(pad), sluit) {
        val regels = inhoud.orEmpty().filter { !it.isMap }
        val totaal = regels.sumOf { it.grootte }
        Uitleg(fout ?: if (inhoud == null) "Bezig met lezen" else "${regels.size} bestanden, uitgepakt ${grootteTekst(totaal)}", Modifier.padding(horizontal = 18.dp))
        LazyColumn(Modifier.weight(1f).padding(top = 10.dp)) {
            items(regels) { regel ->
                Row(Modifier.padding(horizontal = 18.dp, vertical = 9.dp)) {
                    Text(regel.naam, style = MaterialTheme.typography.bodyMedium, color = LtcKleuren.tekst, modifier = Modifier.weight(1f))
                    Text(grootteTekst(regel.grootte), style = MaterialTheme.typography.labelLarge, color = LtcKleuren.neutraal, modifier = Modifier.padding(start = 12.dp))
                }
            }
        }
        HoofdKnop("Uitpakken in ${naamVan(pad.substringBeforeLast('/'))}", { model.motor.pakUit(pad, totaal); sluit() }, Modifier.fillMaxWidth().padding(18.dp), aan = inhoud != null)
    }
}

@Composable
private fun PrullenbakScherm(model: AppModel, sluit: () -> Unit) {
    var keer by remember { mutableStateOf(0) }
    val items by produceState<List<PrulItem>?>(null, keer) { value = model.motor.prullenbak() }
    LaunchedEffect(Unit) { model.motor.gewijzigd.collect { keer++ } }
    var gekozen by remember { mutableStateOf(emptySet<String>()) }
    var zeker by remember { mutableStateOf(false) }
    val lijst = items.orEmpty()
    val teDoen = if (gekozen.isEmpty()) lijst else lijst.filter { it.map.path in gekozen }
    LaunchedEffect(gekozen, keer) { zeker = false }
    VolScherm("Prullenbak", sluit) {
        Uitleg(if (items != null && lijst.isEmpty()) "Leeg. Wat je verwijdert blijft hier staan tot jij het wist." else "Hier verdwijnt niets vanzelf.", Modifier.padding(horizontal = 18.dp))
        LazyColumn(Modifier.weight(1f).padding(top = 8.dp)) {
            items(lijst, key = { it.map.path }) { item ->
                val meta = item.meta
                PlekRij(
                    item.inhoud.path, item.naam, item.meta?.isMap == true,
                    listOfNotNull(
                        meta?.let { if (it.reden == Reden.OVERSCHREVEN) "Overschreven ${datumTekst(it.verwijderdOp)}" else datumTekst(it.verwijderdOp) },
                        item.oudePlek?.parent?.let(::leesbaarPad) ?: "Oude plek onbekend",
                    ).joinToString("  ·  "),
                    onTik = { gekozen = if (item.map.path in gekozen) gekozen - item.map.path else gekozen + item.map.path },
                    gewijzigd = meta?.verwijderdOp ?: 0, grootte = meta?.grootte ?: 0,
                ) { Box(Modifier.padding(end = 12.dp)) { Vinkje(item.map.path in gekozen) } }
            }
        }
        if (lijst.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.background(LtcKleuren.vlak2).padding(18.dp)) {
                if (zeker) Uitleg("Dit kan niet meer terug. ${aantalTekst(teDoen.size)} definitief wissen?")
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (zeker) {
                        StilleKnop("Niet wissen", { zeker = false }, Modifier.weight(1f))
                        HoofdKnop("Wis definitief", { model.motor.wisDefinitief(teDoen); gekozen = emptySet() }, Modifier.weight(1f))
                    } else {
                        StilleKnop(if (gekozen.isEmpty()) "Leegmaken" else "Wissen", { zeker = true }, Modifier.weight(1f))
                        HoofdKnop("Zet terug", { model.motor.zetTerug(teDoen); gekozen = emptySet() }, Modifier.weight(1f), aan = gekozen.isNotEmpty())
                    }
                }
            }
        }
    }
}

@Composable
private fun InstellingenScherm(model: AppModel, sluit: () -> Unit) {
    val context = LocalContext.current
    VolScherm("Instellingen", sluit) {
        Column(verticalArrangement = Arrangement.spacedBy(26.dp), modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f).padding(end = 14.dp)) {
                    Text("Verborgen bestanden", style = MaterialTheme.typography.titleMedium, color = LtcKleuren.tekst)
                    Uitleg("Toon ook namen die met een punt beginnen.")
                }
                Switch(
                    model.weergave.metVerborgen,
                    { model.zetWeergave(model.weergave.copy(metVerborgen = it)) },
                    colors = SwitchDefaults.colors(checkedThumbColor = LtcKleuren.vlak0, checkedTrackColor = LtcKleuren.accent, uncheckedThumbColor = LtcKleuren.neutraal, uncheckedTrackColor = LtcKleuren.vlak3, uncheckedBorderColor = LtcKleuren.lijn),
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Doorgaan met het scherm uit", style = MaterialTheme.typography.titleMedium, color = LtcKleuren.tekst)
                Uitleg("Xiaomi stopt apps soms als het scherm uitgaat. Kies hieronder bij Batterijbesparing voor Geen beperkingen. Stopt hij toch, dan raakt er niets kwijt: de app ruimt op als je hem weer opent.")
                StilleKnop("Open app-info", { context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null))) })
            }
            Uitleg("LTC Bestanden ${BuildConfig.VERSION_NAME}\nGeen internet, geen account, geen reclame.\nLetters: Figtree (SIL Open Font License).")
        }
    }
}
