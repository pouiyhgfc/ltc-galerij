package nl.ltc.galerij.ui.zoek

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import nl.ltc.galerij.R
import nl.ltc.galerij.ui.theme.LtcKleuren
import nl.ltc.galerij.zoek.Periode
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

private val NL = Locale.forLanguageTag("nl-NL")
private val MAAND = DateTimeFormatter.ofPattern("MMMM yyyy", NL)
private val MAANDNAAM = DateTimeFormatter.ofPattern("MMMM", NL)
private val KORT = DateTimeFormatter.ofPattern("d MMM yyyy", NL)
private val VOLUIT = DateTimeFormatter.ofPattern("d MMMM yyyy", NL)
private val EERSTE_MAAND = YearMonth.of(2000, 1)

/** Wat er tot nu toe is aangetikt. */
data class DagKeuze(val van: LocalDate? = null, val tot: LocalDate? = null) {
    val periode: Periode? get() = van?.let { Periode(it, tot ?: it) }

    /** Eerst het begin, dan het eind. Andersom getikt draait hij zelf om; een derde tik begint opnieuw. */
    fun tik(dag: LocalDate): DagKeuze = when {
        van == null || tot != null -> DagKeuze(dag)
        dag < van -> DagKeuze(dag, van)
        else -> DagKeuze(van, dag)
    }
}

/** Altijd zes weken vanaf maandag, zodat de kalender niet verspringt. */
fun maandVakken(maand: YearMonth): List<LocalDate> {
    val eerste = maand.atDay(1)
    val begin = eerste.minusDays((eerste.dayOfWeek.value - 1).toLong())
    return List(42) { begin.plusDays(it.toLong()) }
}

/** Dagen kiezen om op te zoeken. [fotoDagen]: hoeveel foto's er per dag zijn; die dagen krijgen een stip. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun DagenKiezer(begin: Periode?, fotoDagen: Map<LocalDate, Int>, onKies: (Periode) -> Unit, onSluit: () -> Unit) {
    val vandaag = remember { LocalDate.now() }
    var keuze by remember { mutableStateOf(DagKeuze(begin?.van, begin?.tot)) }
    val laatste = remember { YearMonth.from(vandaag) }
    val aantal = remember { ChronoUnit.MONTHS.between(EERSTE_MAAND, laatste).toInt() + 1 }
    fun bladzijde(maand: YearMonth) = ChronoUnit.MONTHS.between(EERSTE_MAAND, maand).toInt().coerceIn(0, aantal - 1)
    val pager = rememberPagerState(initialPage = remember { bladzijde(YearMonth.from(begin?.tot ?: vandaag)) }) { aantal }
    val maand = EERSTE_MAAND.plusMonths(pager.currentPage.toLong())
    var maandenOpen by remember { mutableStateOf(false) }
    var jaar by remember { mutableIntStateOf(maand.year) }
    val scope = rememberCoroutineScope()

    ModalBottomSheet(
        onDismissRequest = onSluit,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = LtcKleuren.vlak2,
        contentColor = LtcKleuren.tekst,
    ) {
        Column(modifier = Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 16.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Vak("Van", keuze.van, aan = keuze.van == null || keuze.tot != null, Modifier.weight(1f))
                Vak("Tot en met", keuze.tot, aan = keuze.van != null && keuze.tot == null, Modifier.weight(1f))
            }
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(top = 10.dp)) {
                Pijl(if (maandenOpen) "Vorig jaar" else "Vorige maand", vooruit = false, enabled = if (maandenOpen) jaar > EERSTE_MAAND.year else pager.currentPage > 0) {
                    if (maandenOpen) jaar-- else scope.launch { pager.animateScrollToPage(pager.currentPage - 1) }
                }
                Text(
                    text = if (maandenOpen) "$jaar" else maand.format(MAAND),
                    style = MaterialTheme.typography.titleMedium,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(role = Role.Button, onClickLabel = if (maandenOpen) "Terug naar de dagen" else "Andere maand kiezen") {
                            jaar = maand.year
                            maandenOpen = !maandenOpen
                        }
                        .padding(vertical = 12.dp),
                )
                Pijl(if (maandenOpen) "Volgend jaar" else "Volgende maand", vooruit = true, enabled = if (maandenOpen) jaar < laatste.year else pager.currentPage < aantal - 1) {
                    if (maandenOpen) jaar++ else scope.launch { pager.animateScrollToPage(pager.currentPage + 1) }
                }
            }
            Box(modifier = Modifier.fillMaxWidth().height(HOOGTE)) {
                if (maandenOpen) {
                    val metFoto = remember(fotoDagen) { fotoDagen.keys.mapTo(HashSet()) { YearMonth.from(it) } }
                    Maanden(jaar, nu = maand, laatste = laatste, metFoto = metFoto) { gekozen ->
                        maandenOpen = false
                        scope.launch { pager.scrollToPage(bladzijde(gekozen)) }
                    }
                } else {
                    HorizontalPager(state = pager, modifier = Modifier.fillMaxSize()) { pagina ->
                        Dagen(EERSTE_MAAND.plusMonths(pagina.toLong()), vandaag, keuze, fotoDagen) { keuze = keuze.tik(it) }
                    }
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp)) {
                TextButton(enabled = !maandenOpen, onClick = { keuze = DagKeuze(maand.atDay(1), maand.atEndOfMonth()) }) {
                    Text("Hele maand", color = if (maandenOpen) LtcKleuren.neutraal else LtcKleuren.accent)
                }
                Box(modifier = Modifier.weight(1f))
                Button(
                    enabled = keuze.periode != null,
                    onClick = { keuze.periode?.let(onKies) },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = LtcKleuren.accent,
                        contentColor = LtcKleuren.vlak0,
                        disabledContainerColor = LtcKleuren.vlak4,
                        disabledContentColor = LtcKleuren.neutraal,
                    ),
                ) { Text("Zoeken") }
            }
        }
    }
}

private val RIJ = 46.dp
private val HOOGTE = 24.dp + RIJ * 6

@Composable
private fun Vak(naam: String, dag: LocalDate?, aan: Boolean, modifier: Modifier) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(LtcKleuren.vlak4)
            .border(1.5.dp, if (aan) LtcKleuren.accent else Color.Transparent, RoundedCornerShape(12.dp))
            .padding(horizontal = 14.dp, vertical = 8.dp),
    ) {
        Text(naam, style = MaterialTheme.typography.labelMedium, color = LtcKleuren.neutraal)
        Text(dag?.format(KORT) ?: "Tik een dag", style = MaterialTheme.typography.bodyLarge)
    }
}

@Composable
private fun Pijl(naam: String, vooruit: Boolean, enabled: Boolean, onClick: () -> Unit) {
    IconButton(onClick = onClick, enabled = enabled) {
        Icon(
            painterResource(R.drawable.ic_terug),
            contentDescription = naam,
            tint = if (enabled) LtcKleuren.tekst else LtcKleuren.lijn,
            modifier = Modifier.scale(scaleX = if (vooruit) -1f else 1f, scaleY = 1f),
        )
    }
}

@Composable
private fun Dagen(maand: YearMonth, vandaag: LocalDate, keuze: DagKeuze, fotoDagen: Map<LocalDate, Int>, onTik: (LocalDate) -> Unit) {
    val vakken = remember(maand) { maandVakken(maand) }
    Column(modifier = Modifier.fillMaxSize()) {
        Row(modifier = Modifier.height(24.dp)) {
            listOf("ma", "di", "wo", "do", "vr", "za", "zo").forEach {
                Text(it, style = MaterialTheme.typography.labelMedium, color = LtcKleuren.neutraal, textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
            }
        }
        vakken.chunked(7).forEach { week ->
            Row(modifier = Modifier.height(RIJ)) {
                week.forEach { dag ->
                    // dagen van een andere maand laat hij leeg: dan is er geen twijfel over welke 1 je tikt
                    if (YearMonth.from(dag) == maand) {
                        Dag(dag, dag == vandaag, dag > vandaag, keuze, fotoDagen[dag] ?: 0, Modifier.weight(1f)) { onTik(dag) }
                    } else {
                        Box(Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun Dag(dag: LocalDate, isVandaag: Boolean, later: Boolean, keuze: DagKeuze, aantal: Int, modifier: Modifier, onTik: () -> Unit) {
    val van = keuze.van
    val tot = keuze.tot ?: van
    val einde = dag == van || dag == tot
    val tussen = van != null && tot != null && van != tot && dag >= van && dag <= tot
    val band = LtcKleuren.accent.copy(alpha = 0.24f)
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .fillMaxSize()
            .clickable(enabled = !later, role = Role.Button, onClick = onTik)
            .semantics {
                contentDescription = dag.format(VOLUIT) + if (aantal > 0) ", $aantal ${if (aantal == 1) "foto" else "foto's"}" else ""
                selected = einde || tussen
            },
    ) {
        if (tussen) {
            // de band loopt van midden tot midden van de twee uiteinden
            Row(modifier = Modifier.fillMaxWidth().height(40.dp)) {
                Box(Modifier.weight(1f).fillMaxSize().background(if (dag == van) Color.Transparent else band))
                Box(Modifier.weight(1f).fillMaxSize().background(if (dag == tot) Color.Transparent else band))
            }
        }
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(40.dp)
                .then(if (einde) Modifier.background(LtcKleuren.accent, CircleShape) else if (isVandaag) Modifier.border(1.5.dp, LtcKleuren.neutraal, CircleShape) else Modifier),
        ) {
            Text(
                "${dag.dayOfMonth}",
                style = MaterialTheme.typography.bodyLarge,
                color = if (einde) LtcKleuren.vlak0 else if (later) LtcKleuren.lijn else LtcKleuren.tekst,
            )
            if (aantal > 0) Box(Modifier.offset(y = 14.dp).size(4.dp).background(if (einde) LtcKleuren.vlak0 else LtcKleuren.accent, CircleShape))
        }
    }
}

@Composable
private fun Maanden(jaar: Int, nu: YearMonth, laatste: YearMonth, metFoto: Set<YearMonth>, onKies: (YearMonth) -> Unit) {
    Column(verticalArrangement = Arrangement.SpaceEvenly, modifier = Modifier.fillMaxSize()) {
        (1..12).chunked(3).forEach { rij ->
            Row {
                rij.forEach { nummer ->
                    val maand = YearMonth.of(jaar, nummer)
                    val kan = maand <= laatste
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .weight(1f)
                            .height(56.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (maand == nu) LtcKleuren.accent else Color.Transparent)
                            .clickable(enabled = kan, role = Role.Button) { onKies(maand) },
                    ) {
                        Text(
                            maand.format(MAANDNAAM),
                            style = MaterialTheme.typography.bodyLarge,
                            color = if (maand == nu) LtcKleuren.vlak0 else if (kan) LtcKleuren.tekst else LtcKleuren.lijn,
                        )
                        if (maand in metFoto) Box(Modifier.offset(y = 17.dp).size(4.dp).background(if (maand == nu) LtcKleuren.vlak0 else LtcKleuren.accent, CircleShape))
                    }
                }
            }
        }
    }
}
