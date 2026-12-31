package nl.ltc.bestanden.ui.mappen

import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import nl.ltc.bestanden.FOTOBIBLIOTHEEK
import nl.ltc.bestanden.R
import nl.ltc.bestanden.kern.BoomRij
import nl.ltc.bestanden.kern.RijSoort
import nl.ltc.bestanden.kern.Sortering
import nl.ltc.bestanden.kern.ligtIn
import nl.ltc.bestanden.openen.openBestand
import nl.ltc.bestanden.ui.AppModel
import nl.ltc.bestanden.ui.BestandPlaatje
import nl.ltc.bestanden.ui.Knop
import nl.ltc.bestanden.ui.Paneel
import nl.ltc.bestanden.ui.Venster
import nl.ltc.bestanden.ui.Vinkje
import nl.ltc.bestanden.ui.datumTekst
import nl.ltc.bestanden.ui.grootteTekst
import nl.ltc.bestanden.ui.leesbaarPad
import nl.ltc.bestanden.ui.naamVan
import nl.ltc.bestanden.ui.theme.LtcKleuren

private val INSPRINGEN = 18.dp

@Composable
fun MappenScherm(model: AppModel) {
    val lijsten = listOf(rememberLazyListState(), rememberLazyListState())
    BoxWithConstraints(Modifier.fillMaxSize()) {
        if (maxWidth > 640.dp) {
            Column {
                MappenKop(model, onKies = model::wordActief)
                Row(Modifier.fillMaxSize()) {
                    for (nummer in 0..1) {
                        PaneelLijst(model, model.panelen[nummer], lijsten[nummer], Modifier.weight(1f))
                        if (nummer == 0) Box(Modifier.width(1.dp).fillMaxHeight().background(LtcKleuren.lijn))
                    }
                }
            }
        } else {
            val bladen = rememberPagerState(initialPage = model.actief) { 2 }
            val scope = rememberCoroutineScope()
            LaunchedEffect(bladen) { snapshotFlow { bladen.settledPage }.drop(1).collect { model.wordActief(it) } }
            Column {
                MappenKop(model, onKies = { nummer ->
                    model.wordActief(nummer)
                    scope.launch { bladen.animateScrollToPage(nummer, animationSpec = tween(180)) }
                })
                // beide panelen blijven klaarstaan, zodat vegen niet hapert
                HorizontalPager(bladen, beyondViewportPageCount = 1, modifier = Modifier.fillMaxSize()) { nummer ->
                    PaneelLijst(model, model.panelen[nummer], lijsten[nummer], Modifier.fillMaxSize())
                }
            }
        }
    }
}

@Composable
private fun MappenKop(model: AppModel, onKies: (Int) -> Unit) {
    val staat by model.paneel.boom.staat.collectAsStateWithLifecycle()
    Column(Modifier.statusBarsPadding().padding(bottom = 6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = 12.dp, end = 4.dp, top = 8.dp)) {
            for (paneel in model.panelen) PaneelKnop(paneel, model.actief == paneel.nummer, Modifier.weight(1f)) { onKies(paneel.nummer) }
            Knop(R.drawable.ic_verwijderen, "Prullenbak", { model.venster = Venster.Prullenbak })
            Knop(R.drawable.ic_instellingen, "Instellingen", { model.venster = Venster.Instellingen })
        }
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = 18.dp, end = 4.dp)) {
            Text(
                leesbaarPad(staat.huidigeMap),
                style = MaterialTheme.typography.labelMedium,
                color = LtcKleuren.neutraal,
                maxLines = 1,
                overflow = TextOverflow.StartEllipsis,
                modifier = Modifier.weight(1f),
            )
            SorteerKnop(model)
            Knop(R.drawable.ic_nieuwe_map, "Nieuwe map", { model.venster = Venster.NieuweMap(staat.huidigeMap) })
        }
        if (staat.huidigeMap.ligtIn(FOTOBIBLIOTHEEK)) {
            Text(
                "Je laptop houdt deze map bij en kan wijzigingen terugzetten.",
                style = MaterialTheme.typography.labelMedium,
                color = LtcKleuren.accent,
                modifier = Modifier.padding(horizontal = 18.dp).padding(bottom = 4.dp),
            )
        }
    }
}

@Composable
private fun SorteerKnop(model: AppModel) {
    var open by remember { mutableStateOf(false) }
    Box {
        Knop(R.drawable.ic_sorteren, "Sorteren", { open = true })
        DropdownMenu(open, { open = false }, containerColor = LtcKleuren.vlak3) {
            for ((soort, naam) in listOf(Sortering.NAAM to "Naam", Sortering.DATUM to "Datum", Sortering.GROOTTE to "Grootte")) {
                val aan = model.weergave.sortering == soort
                DropdownMenuItem(
                    text = {
                        Text(
                            naam + if (!aan) "" else if (model.weergave.oplopend) "  ↑" else "  ↓",
                            style = MaterialTheme.typography.titleSmall,
                            color = if (aan) LtcKleuren.accent else LtcKleuren.tekst,
                        )
                    },
                    onClick = {
                        open = false
                        // nog eens op dezelfde draait om; nieuwste en grootste staan de eerste keer bovenaan
                        val oplopend = if (aan) !model.weergave.oplopend else soort == Sortering.NAAM
                        model.zetWeergave(model.weergave.copy(sortering = soort, oplopend = oplopend))
                    },
                )
            }
        }
    }
}

@Composable
private fun PaneelKnop(paneel: Paneel, actief: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val staat by paneel.boom.staat.collectAsStateWithLifecycle()
    val naam = naamVan(staat.huidigeMap)
    val letter = if (paneel.nummer == 0) "A" else "B"
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .padding(end = 6.dp)
            .height(48.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(if (actief) LtcKleuren.vlak4 else LtcKleuren.vlak1)
            .clickable(onClick = onClick)
            .semantics { selected = actief; contentDescription = "Paneel $letter, $naam" }
            .padding(horizontal = 12.dp),
    ) {
        Text(letter, style = MaterialTheme.typography.titleSmall, color = if (actief) LtcKleuren.accent else LtcKleuren.neutraal)
        Spacer(Modifier.width(9.dp))
        Text(
            naam,
            style = MaterialTheme.typography.titleSmall,
            color = if (actief) LtcKleuren.tekst else LtcKleuren.neutraal,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun PaneelLijst(model: AppModel, paneel: Paneel, lijst: LazyListState, modifier: Modifier) {
    val context = LocalContext.current
    val tril = LocalHapticFeedback.current
    val staat by paneel.boom.staat.collectAsStateWithLifecycle()
    ToonGeopendeMap(paneel, lijst)

    val onTik = remember(model, paneel) { { rij: BoomRij -> model.wordActief(paneel.nummer); model.tik(rij) { pad -> context.openBestand(pad) } } }
    val onKies = remember(model, paneel) {
        { rij: BoomRij ->
            tril.performHapticFeedback(HapticFeedbackType.LongPress)
            model.wordActief(paneel.nummer)
            paneel.kies(rij.pad)
        }
    }
    LazyColumn(state = lijst, modifier = modifier) {
        items(staat.rijen, key = { it.sleutel }, contentType = { it.soort == RijSoort.MELDING }) { rij ->
            if (rij.soort == RijSoort.MELDING) {
                Text(
                    rij.naam,
                    style = MaterialTheme.typography.bodyMedium,
                    color = LtcKleuren.neutraal,
                    modifier = Modifier.padding(start = 30.dp + INSPRINGEN * rij.diepte, top = 12.dp, bottom = 12.dp),
                )
            } else {
                Rij(rij, rij.pad in paneel.gekozen, onTik, onKies)
            }
        }
        // zodat de laatste rij niet achter de regel onderin blijft
        item(key = "ruimte", contentType = "ruimte") { Spacer(Modifier.height(84.dp)) }
    }
}

/** Een map die onderaan opengaat schuift net genoeg omhoog om te zien wat erin zit. */
@Composable
private fun ToonGeopendeMap(paneel: Paneel, lijst: LazyListState) {
    var vorige by remember { mutableStateOf<Set<String>?>(null) }
    val staat by paneel.boom.staat.collectAsStateWithLifecycle()
    LaunchedEffect(staat) {
        val open = staat.rijen.filter { it.open }.mapTo(HashSet()) { it.pad }
        val eerder = vorige
        vorige = open
        val nieuw = staat.huidigeMap
        if (eerder == null || nieuw !in open || nieuw in eerder) return@LaunchedEffect
        val plek = staat.rijen.indexOfFirst { it.pad == nieuw }
        val kinderen = staat.rijen.drop(plek + 1).takeWhile { it.diepte > staat.rijen[plek].diepte }.size
        val beeld = lijst.layoutInfo
        val rij = beeld.visibleItemsInfo.firstOrNull { it.index == plek } ?: return@LaunchedEffect lijst.scrollToItem(plek)
        val onder = rij.offset + rij.size * (1 + minOf(kinderen, 6))
        val tekort = onder - beeld.viewportEndOffset
        if (tekort > 0) lijst.animateScrollBy(minOf(tekort, rij.offset).toFloat(), tween(180))
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun Rij(rij: BoomRij, gekozen: Boolean, onTik: (BoomRij) -> Unit, onKies: (BoomRij) -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .background(if (gekozen) LtcKleuren.vlak3 else if (rij.huidig) LtcKleuren.vlak2 else Color.Transparent)
            .drawBehind {
                for (niveau in 1..rij.diepte) {
                    val x = (INSPRINGEN * niveau + 10.dp).toPx()
                    drawLine(LtcKleuren.lijn, Offset(x, 0f), Offset(x, size.height), 1.dp.toPx())
                }
            }
            .combinedClickable(
                onClick = { onTik(rij) },
                onLongClick = if (rij.soort == RijSoort.OPSLAG) null else ({ onKies(rij) }),
            )
            .heightIn(min = 56.dp)
            .padding(start = 10.dp + INSPRINGEN * rij.diepte),
    ) {
        when (rij.soort) {
            RijSoort.BESTAND -> BestandPlaatje(rij.pad, rij.naam, rij.gewijzigd, rij.grootte)
            else -> Box(contentAlignment = Alignment.Center, modifier = Modifier.size(38.dp)) {
                Icon(
                    painterResource(
                        when {
                            rij.soort == RijSoort.OPSLAG -> if (rij.naam == "Telefoon") R.drawable.ic_telefoon else R.drawable.ic_usb
                            rij.open -> R.drawable.ic_map_vol
                            else -> R.drawable.ic_map
                        },
                    ),
                    null,
                    tint = if (rij.open) LtcKleuren.accent else LtcKleuren.tekst,
                    modifier = Modifier.size(26.dp),
                )
            }
        }
        Column(Modifier.weight(1f).padding(start = 10.dp, top = 7.dp, bottom = 7.dp)) {
            Text(
                rij.naam,
                style = if (rij.soort == RijSoort.BESTAND) MaterialTheme.typography.bodyMedium else MaterialTheme.typography.titleSmall,
                color = if (rij.huidig) LtcKleuren.accent else LtcKleuren.tekst,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (rij.soort == RijSoort.BESTAND) {
                Text(
                    "${grootteTekst(rij.grootte)}  ·  ${datumTekst(rij.gewijzigd)}",
                    style = MaterialTheme.typography.labelMedium,
                    color = LtcKleuren.neutraal,
                    maxLines = 1,
                )
            }
        }
        if (rij.soort != RijSoort.OPSLAG) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(width = 54.dp, height = 56.dp)
                    .clickable { onKies(rij) }
                    .semantics { selected = gekozen; contentDescription = "${rij.naam} kiezen" },
            ) { Vinkje(gekozen) }
        }
    }
}
