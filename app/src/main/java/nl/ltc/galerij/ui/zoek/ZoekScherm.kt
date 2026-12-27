package nl.ltc.galerij.ui.zoek

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia
import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import coil3.compose.AsyncImage
import kotlinx.coroutines.flow.filter
import nl.ltc.galerij.R
import nl.ltc.galerij.index.IndexDatabase
import nl.ltc.galerij.index.MediaItem
import nl.ltc.galerij.miniatuur.Miniatuur
import nl.ltc.galerij.ui.alles.FOTO_KOLOMMEN
import nl.ltc.galerij.ui.alles.FOTO_RUIMTE
import nl.ltc.galerij.ui.alles.MiniatuurCel
import nl.ltc.galerij.ui.alles.Terugkeer
import nl.ltc.galerij.ui.alles.toonPlek
import nl.ltc.galerij.ui.kaart.landNaam
import nl.ltc.galerij.ui.mappen.formatteerAantal
import nl.ltc.galerij.ui.theme.LtcKleuren
import nl.ltc.galerij.zoek.Voorbeeld
import nl.ltc.galerij.zoek.ZoekVoortgang
import nl.ltc.galerij.zoek.ZoekVraag

private val VOORBEELDEN = listOf("zonsondergang", "eten", "kat", "trein", "nachtmarkt", "bergen", "bonnetje", "schermafbeelding vorige maand")

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ZoekScherm(terugkeer: Terugkeer, onTerug: () -> Unit, onOpen: (id: Long) -> Unit) {
    val viewModel: ZoekViewModel = viewModel()
    val invoer by viewModel.invoer.collectAsState()
    val vraag by viewModel.vraag.collectAsState()
    val voorbeeld by viewModel.voorbeeld.collectAsState()
    val staat by viewModel.staat.collectAsState()
    val voortgang by viewModel.voortgang.collectAsState()
    val focus = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    var open by remember { mutableStateOf<Filter?>(null) }
    // het paneel pas openen als het toetsenbord weg is, anders krijgt het de verkeerde hoogte
    var straksOpen by remember { mutableStateOf<Filter?>(null) }
    val toetsenbord = WindowInsets.isImeVisible
    LaunchedEffect(straksOpen, toetsenbord) {
        if (straksOpen != null && !toetsenbord) {
            open = straksOpen
            straksOpen = null
        }
    }
    var naarVeld by remember { mutableStateOf(false) }
    LaunchedEffect(naarVeld) {
        if (naarVeld) {
            focus.requestFocus()
            naarVeld = false
        }
    }

    val kiesFoto = rememberLauncherForActivityResult(PickVisualMedia()) { uri ->
        if (uri != null) viewModel.kiesVoorbeeld(Voorbeeld.Gekozen(uri))
    }

    LaunchedEffect(Unit) {
        if (viewModel.eersteKeer) {
            viewModel.eersteKeer = false
            focus.requestFocus()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(LtcKleuren.vlak0),
    ) {
        ZoekVeld(
            invoer = invoer,
            voorbeeld = voorbeeld,
            focus = focus,
            onTyp = viewModel::typ,
            onTerug = onTerug,
            onWis = {
                viewModel.typ("")
                viewModel.kiesVoorbeeld(null)
                naarVeld = true
            },
            onKiesFoto = { kiesFoto.launch(PickVisualMediaRequest(PickVisualMedia.ImageOnly)) },
            onZoek = { focusManager.clearFocus() },
        )
        FilterRij(
            vraag = vraag,
            onOpen = {
                focusManager.clearFocus()
                straksOpen = it
            },
        )

        val resultaat = staat.resultaat
        val leeg = vraag.isLeeg && voorbeeld == null
        // het resultaat hoort nog bij de vorige vraag
        if (!leeg && (staat.vraag != vraag || staat.voorbeeld != voorbeeld)) {
            LinearProgressIndicator(
                color = LtcKleuren.accent,
                trackColor = LtcKleuren.vlak3,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.dp),
            )
        } else {
            Spacer(modifier = Modifier.height(2.dp))
        }
        when {
            leeg -> Beginscherm(voortgang = voortgang, onVoorbeeld = viewModel::typ)
            staat.mislukt -> Uitleg("Zoeken lukte niet", "Probeer het nog een keer.")
            // het resultaat van de vorige vraag blijft staan tot het nieuwe er is
            resultaat == null || (staat.vraag.isLeeg && staat.voorbeeld == null) -> Box(Modifier.fillMaxSize())
            resultaat.isLeeg -> Uitleg(
                titel = "Niets gevonden",
                tekst = if (voortgang.klaar) {
                    "Probeer een ander woord of haal een filter weg."
                } else {
                    "Nog niet alles is ingelezen. ${voortgangTekst(voortgang)}"
                },
            )
            else -> Resultaten(
                staat = staat,
                terugkeer = terugkeer,
                onOpen = onOpen,
                onScroll = { focusManager.clearFocus() },
            )
        }
    }

    open?.let { FilterPaneel(filter = it, viewModel = viewModel, onSluit = { open = null }) }
}

@Composable
private fun ZoekVeld(
    invoer: String,
    voorbeeld: Voorbeeld?,
    focus: FocusRequester,
    onTyp: (String) -> Unit,
    onTerug: () -> Unit,
    onWis: () -> Unit,
    onKiesFoto: () -> Unit,
    onZoek: () -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .height(72.dp)
            .padding(start = 6.dp, end = 14.dp),
    ) {
        Knop(R.drawable.ic_terug, "Terug", onTerug)
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .weight(1f)
                .height(52.dp)
                .clip(CircleShape)
                .background(LtcKleuren.vlak3)
                .padding(start = 18.dp, end = 4.dp),
        ) {
            if (voorbeeld != null) {
                VoorbeeldFoto(voorbeeld)
                Text(
                    text = "Lijkt op deze foto",
                    style = MaterialTheme.typography.bodyLarge,
                    color = LtcKleuren.tekst,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .weight(1f)
                        .padding(start = 12.dp),
                )
            } else {
                BasicTextField(
                    value = invoer,
                    onValueChange = onTyp,
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyLarge.copy(color = LtcKleuren.tekst),
                    cursorBrush = SolidColor(LtcKleuren.accent),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { onZoek() }),
                    decorationBox = { veld ->
                        Box(contentAlignment = Alignment.CenterStart) {
                            if (invoer.isEmpty()) {
                                Text(
                                    text = "Zoek in je foto's",
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = LtcKleuren.neutraal,
                                )
                            }
                            veld()
                        }
                    },
                    modifier = Modifier
                        .weight(1f)
                        .focusRequester(focus)
                        .semantics { contentDescription = "Zoekveld" },
                )
            }
            if (invoer.isNotEmpty() || voorbeeld != null) {
                Knop(R.drawable.ic_sluiten, "Wissen", onWis)
            } else {
                Knop(R.drawable.ic_vergelijkbaar, "Zoeken met een foto", onKiesFoto)
            }
        }
    }
}

@Composable
private fun VoorbeeldFoto(voorbeeld: Voorbeeld) {
    val context = LocalContext.current
    val model by produceState<Any?>(initialValue = null, voorbeeld) {
        value = when (voorbeeld) {
            is Voorbeeld.Gekozen -> voorbeeld.uri
            is Voorbeeld.Eigen -> IndexDatabase.van(context).dao().item(voorbeeld.id)?.let { Miniatuur(it) }
        }
    }
    AsyncImage(
        model = model,
        contentDescription = null,
        contentScale = ContentScale.Crop,
        modifier = Modifier
            .size(36.dp)
            .clip(RoundedCornerShape(9.dp))
            .background(LtcKleuren.vlak4),
    )
}

@Composable
private fun Knop(@DrawableRes icoon: Int, label: String, onClick: () -> Unit) {
    IconButton(onClick = onClick) {
        Icon(painter = painterResource(icoon), contentDescription = label, tint = LtcKleuren.tekst)
    }
}

@Composable
private fun FilterRij(vraag: ZoekVraag, onOpen: (Filter) -> Unit) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(start = 14.dp, end = 14.dp, bottom = 12.dp),
    ) {
        Filter.entries.forEach { filter ->
            val waarde = filter.waarde(vraag)
            Keuzeknop(tekst = waarde ?: filter.label, gekozen = waarde != null, onClick = { onOpen(filter) })
        }
    }
}

/** Ronde knop, oranje als er iets gekozen is. */
@Composable
internal fun Keuzeknop(tekst: String, gekozen: Boolean, onClick: () -> Unit) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .height(40.dp)
            .clip(CircleShape)
            .background(if (gekozen) LtcKleuren.accent else LtcKleuren.vlak1)
            .border(1.dp, if (gekozen) LtcKleuren.accent else LtcKleuren.lijn, CircleShape)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp),
    ) {
        Text(
            text = tekst,
            style = MaterialTheme.typography.labelLarge,
            color = if (gekozen) LtcKleuren.vlak0 else LtcKleuren.tekst,
            maxLines = 1,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Beginscherm(voortgang: ZoekVoortgang, onVoorbeeld: (String) -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp, vertical = 8.dp),
    ) {
        Text(
            text = "Typ wat je zoekt: wat er op de foto staat, tekst in de foto, een datum, een land of een map. " +
                "Combineren kan ook, zoals “eten kyoto november” of “zonsondergang zonder mensen”.",
            style = MaterialTheme.typography.bodyMedium,
            color = LtcKleuren.neutraal,
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(top = 18.dp),
        ) {
            VOORBEELDEN.forEach { tekst -> Keuzeknop(tekst = tekst, gekozen = false, onClick = { onVoorbeeld(tekst) }) }
        }
        if (!voortgang.klaar) {
            InlezenKaart(
                voortgang = voortgang,
                uitleg = "Tot dat klaar is, vind je nog niet alles.",
                modifier = Modifier.padding(top = 24.dp),
            )
        }
    }
}

/** Hoe ver het bekijken van de foto's is. */
internal fun voortgangTekst(v: ZoekVoortgang): String = when {
    v.totaal == 0 -> "Foto's worden zo bekeken."
    else -> "Bekeken: ${formatteerAantal(v.bekeken)}, tekst gelezen: ${formatteerAantal(v.gelezen)} van ${formatteerAantal(v.totaal)}. Dit gaat vanzelf verder."
}

@Composable
private fun Uitleg(titel: String, tekst: String) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically),
        modifier = Modifier
            .fillMaxSize()
            .imePadding()
            .padding(horizontal = 40.dp),
    ) {
        Text(text = titel, style = MaterialTheme.typography.titleMedium, color = LtcKleuren.tekst)
        Text(
            text = tekst,
            style = MaterialTheme.typography.bodyMedium,
            color = LtcKleuren.neutraal,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun Resultaten(staat: ZoekStaat, terugkeer: Terugkeer, onOpen: (Long) -> Unit, onScroll: () -> Unit) {
    val resultaat = staat.resultaat ?: return
    val gridState = rememberLazyGridState()
    // een nieuwe vraag begint weer bovenaan
    var getoond by remember { mutableStateOf(staat.vraag to staat.voorbeeld) }
    LaunchedEffect(staat.vraag, staat.voorbeeld) {
        if (getoond != staat.vraag to staat.voorbeeld) {
            getoond = staat.vraag to staat.voorbeeld
            gridState.scrollToItem(0)
        }
    }
    LaunchedEffect(terugkeer) {
        val id = terugkeer.neem()?.id ?: return@LaunchedEffect
        // net als hieronder: elke groep met foto's begint met een kop
        val rijen = listOf(resultaat.jaarOpFoto, resultaat.gevonden, resultaat.opFoto)
            .filter { it.isNotEmpty() }
            .flatMap { groep -> listOf(null) + groep.map { it.id } }
        rijen.indexOf(id).takeIf { it >= 0 }?.let { gridState.toonPlek(it) }
    }
    LaunchedEffect(gridState) {
        snapshotFlow { gridState.isScrollInProgress }.filter { it }.collect { onScroll() }
    }
    LazyVerticalGrid(
        columns = GridCells.Fixed(FOTO_KOLOMMEN),
        state = gridState,
        horizontalArrangement = Arrangement.spacedBy(FOTO_RUIMTE),
        verticalArrangement = Arrangement.spacedBy(FOTO_RUIMTE),
        modifier = Modifier
            .fillMaxSize()
            .imePadding(),
    ) {
        groep(titel = "“${staat.vraag.jaarOpFoto}” op de foto", fotos = resultaat.jaarOpFoto, onOpen = onOpen)
        groep(
            titel = if (staat.vraag.tekst.isBlank()) "Gevonden" else "In naam, map of tekst",
            fotos = resultaat.gevonden,
            onOpen = onOpen,
        )
        groep(
            titel = if (staat.voorbeeld != null) "Vergelijkbaar" else "Op de foto",
            fotos = resultaat.opFoto,
            onOpen = onOpen,
        )
    }
}

private fun LazyGridScope.groep(
    titel: String,
    fotos: List<MediaItem>,
    onOpen: (Long) -> Unit,
) {
    if (fotos.isEmpty()) return
    item(key = titel, span = { GridItemSpan(maxLineSpan) }, contentType = "kop") {
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(start = 18.dp, end = 18.dp, top = 12.dp, bottom = 8.dp),
        ) {
            Text(
                text = titel,
                style = MaterialTheme.typography.titleMedium,
                color = LtcKleuren.tekst,
                modifier = Modifier.alignByBaseline(),
            )
            Text(
                text = formatteerAantal(fotos.size),
                style = MaterialTheme.typography.bodyMedium,
                color = LtcKleuren.neutraal,
                modifier = Modifier.alignByBaseline(),
            )
        }
    }
    items(items = fotos, key = { it.id }, contentType = { "foto" }) { item ->
        MiniatuurCel(item = item, onClick = { onOpen(item.id) })
    }
}

internal fun landOfNiets(code: String?): String? = code?.let(::landNaam)
