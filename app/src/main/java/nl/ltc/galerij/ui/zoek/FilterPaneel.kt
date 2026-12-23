package nl.ltc.galerij.ui.zoek

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.DatePickerDefaults
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DateRangePicker
import androidx.compose.material3.DateRangePickerState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import nl.ltc.galerij.ui.kaart.Vlag
import nl.ltc.galerij.ui.kaart.formatteerPeriode
import nl.ltc.galerij.ui.mappen.formatteerAantal
import nl.ltc.galerij.ui.theme.LtcKleuren
import nl.ltc.galerij.zoek.Periode
import nl.ltc.galerij.zoek.Soort
import nl.ltc.galerij.zoek.ZoekVraag
import nl.ltc.galerij.zoek.leesZoekVraag
import java.time.Instant
import java.time.LocalDate
import java.time.Month
import java.time.ZoneOffset
import java.time.format.TextStyle
import java.util.Locale

private val NEDERLANDS = Locale.forLanguageTag("nl-NL")

enum class Filter(val label: String) {
    DATUM("Datum"),
    LAND("Land"),
    SOORT("Soort"),
    MAP("Map"),
    ;

    /** wat er nu gekozen of getypt is, of null */
    fun waarde(vraag: ZoekVraag): String? = when (this) {
        DATUM -> vraag.periode?.let(::periodeTekst)
            ?: vraag.maand?.let { Month.of(it).getDisplayName(TextStyle.FULL, NEDERLANDS) }
        LAND -> vraag.plaats?.naam ?: landOfNiets(vraag.land)
        SOORT -> vraag.soort?.label
        MAP -> vraag.map?.substringAfterLast('/')
    }
}

/** "2026" voor een heel jaar, anders de dagen. */
internal fun periodeTekst(p: Periode): String =
    if (p.van == LocalDate.of(p.van.year, 1, 1) && p.tot == LocalDate.of(p.van.year, 12, 31)) {
        "${p.van.year}"
    } else {
        formatteerPeriode(p.van, p.tot)
    }

private val SNELLE_DATUMS = listOf("Vandaag", "Deze week", "Vorige week", "Deze maand", "Vorige maand")
private const val JAREN = 6

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun FilterPaneel(filter: Filter, viewModel: ZoekViewModel, onSluit: () -> Unit) {
    val keuzes by viewModel.keuzes.collectAsState()
    var kiesDagen by remember { mutableStateOf(false) }

    if (kiesDagen) {
        DagenKiezer(
            onKies = {
                viewModel.kiesPeriode(it)
                onSluit()
            },
            onSluit = onSluit,
        )
        return
    }

    fun kies(actie: () -> Unit) {
        actie()
        onSluit()
    }

    ModalBottomSheet(
        onDismissRequest = onSluit,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = LtcKleuren.vlak2,
        contentColor = LtcKleuren.tekst,
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 520.dp)
                .navigationBarsPadding(),
        ) {
            when (filter) {
                Filter.DATUM -> {
                    val vandaag = LocalDate.now()
                    item { Regel("Alle datums", gekozen = keuzes.periode == null) { kies { viewModel.kiesPeriode(null) } } }
                    item { Regel("Kies dagen…", gekozen = false) { kiesDagen = true } }
                    items(SNELLE_DATUMS) { tekst ->
                        val periode = leesZoekVraag(tekst, vandaag, emptyMap()).periode
                        Regel(tekst, gekozen = periode == keuzes.periode) { kies { viewModel.kiesPeriode(periode) } }
                    }
                    items(List(JAREN) { vandaag.year - it }) { jaar ->
                        val periode = Periode(LocalDate.of(jaar, 1, 1), LocalDate.of(jaar, 12, 31))
                        Regel("$jaar", gekozen = periode == keuzes.periode) { kies { viewModel.kiesPeriode(periode) } }
                    }
                }
                Filter.LAND -> {
                    item { LandRegels(viewModel, keuzes, ::kies) }
                }
                Filter.SOORT -> {
                    item { Regel("Alles", gekozen = keuzes.soort == null) { kies { viewModel.kiesSoort(null) } } }
                    items(Soort.entries) { soort ->
                        Regel(soort.label, gekozen = keuzes.soort == soort) { kies { viewModel.kiesSoort(soort) } }
                    }
                }
                Filter.MAP -> {
                    item { MapRegels(viewModel, keuzes, ::kies) }
                }
            }
        }
    }
}

@Composable
private fun LandRegels(viewModel: ZoekViewModel, keuzes: Keuzes, kies: (() -> Unit) -> Unit) {
    val landen by viewModel.landen.collectAsState()
    Column {
        Regel("Alle landen", gekozen = keuzes.land == null) { kies { viewModel.kiesLand(null) } }
        landen.forEach { land ->
            Regel(land.naam, gekozen = keuzes.land == land.code, aantal = land.aantal, vlag = land.code) {
                kies { viewModel.kiesLand(land.code) }
            }
        }
    }
}

@Composable
private fun MapRegels(viewModel: ZoekViewModel, keuzes: Keuzes, kies: (() -> Unit) -> Unit) {
    val mappen by viewModel.mappen.collectAsState()
    Column {
        Regel("Alle mappen", gekozen = keuzes.map == null) { kies { viewModel.kiesMap(null) } }
        mappen.forEach { map ->
            Regel(map.naam, gekozen = keuzes.map == map.pad, aantal = map.aantal) { kies { viewModel.kiesMap(map.pad) } }
        }
    }
}

@Composable
private fun Regel(
    tekst: String,
    gekozen: Boolean,
    aantal: Int? = null,
    vlag: String? = null,
    onClick: () -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 22.dp),
    ) {
        if (vlag != null) Vlag(vlag, 28.dp)
        Text(
            text = tekst,
            style = MaterialTheme.typography.bodyLarge,
            color = if (gekozen) LtcKleuren.accent else LtcKleuren.tekst,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (aantal != null) {
            Text(
                text = formatteerAantal(aantal),
                style = MaterialTheme.typography.bodyMedium,
                color = LtcKleuren.neutraal,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DagenKiezer(onKies: (Periode) -> Unit, onSluit: () -> Unit) {
    // vast Nederlands, net als de rest van de app
    val staat = remember { DateRangePickerState(locale = NEDERLANDS) }
    val van = staat.selectedStartDateMillis
    val kleuren = DatePickerDefaults.colors(
        containerColor = LtcKleuren.vlak2,
        titleContentColor = LtcKleuren.neutraal,
        headlineContentColor = LtcKleuren.tekst,
        weekdayContentColor = LtcKleuren.neutraal,
        subheadContentColor = LtcKleuren.tekst,
        dayContentColor = LtcKleuren.tekst,
        todayContentColor = LtcKleuren.accent,
        todayDateBorderColor = LtcKleuren.accent,
        selectedDayContainerColor = LtcKleuren.accent,
        selectedDayContentColor = LtcKleuren.vlak0,
        dayInSelectionRangeContainerColor = LtcKleuren.accent.copy(alpha = 0.28f),
        dayInSelectionRangeContentColor = LtcKleuren.tekst,
    )
    DatePickerDialog(
        onDismissRequest = onSluit,
        colors = kleuren,
        confirmButton = {
            TextButton(
                enabled = van != null,
                onClick = {
                    val eerste = dag(van ?: return@TextButton)
                    onKies(Periode(eerste, staat.selectedEndDateMillis?.let(::dag) ?: eerste))
                },
            ) { Text("Zoeken", color = if (van != null) LtcKleuren.accent else LtcKleuren.neutraal) }
        },
        dismissButton = {
            TextButton(onClick = onSluit) { Text("Terug", color = LtcKleuren.tekst) }
        },
    ) {
        Box(modifier = Modifier.weight(1f)) {
            DateRangePicker(state = staat, showModeToggle = false, title = null, headline = {
                Text(
                    text = "Kies de eerste en de laatste dag",
                    style = MaterialTheme.typography.titleMedium,
                    color = LtcKleuren.tekst,
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 16.dp),
                )
            }, colors = kleuren)
        }
    }
}

/** de kiezer werkt met middernacht in UTC */
private fun dag(millis: Long): LocalDate = Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate()
