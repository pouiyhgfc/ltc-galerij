package nl.ltc.updates

import android.text.format.Formatter
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle

// dezelfde als in LtcKleuren van de app
private val accent = Color(0xFFE8925A)
private val zwart = Color(0xFF000000)
private val vlak2 = Color(0xFF121214)
private val vlak3 = Color(0xFF1A1A1D)
private val vlak4 = Color(0xFF222226)
private val lijn = Color(0xFF2C2C30)
private val neutraal = Color(0xFF9E9EA3)
private val tekst = Color(0xFFEDEDED)

/**
 * Rustige regel op het beginscherm als er een update is, en het vanzelf kijken als je de app opent.
 * Vindt hij er een terwijl je bezig bent, dan komt de regel pas als je de app weer opent: er verspringt niets onder je vinger.
 */
@Composable
fun UpdateRegel(taal: Taal, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val updates = remember { Updates.van(context) }
    val stand by updates.stand.collectAsStateWithLifecycle()
    var toon by remember { mutableStateOf(updates.magMelden()) }
    var open by rememberSaveable { mutableStateOf(false) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        toon = updates.magMelden()
        updates.kijk()
    }
    val nieuw = stand.nieuw
    LaunchedEffect(nieuw == null) { if (nieuw == null) open = false } // ingetrokken: springt later niet vanzelf weer open
    if (toon && stand.aan && nieuw != null) Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(vlak4)
            .clickable(role = Role.Button) { open = true }
            .heightIn(min = 52.dp)
            .padding(horizontal = 18.dp, vertical = 10.dp),
    ) {
        Text(taal.klaar.format(nieuw.versie), style = MaterialTheme.typography.bodyMedium, color = tekst, modifier = Modifier.weight(1f).padding(end = 12.dp))
        Text(taal.bekijk, style = MaterialTheme.typography.titleSmall, color = accent)
    }
    if (open && nieuw != null) UpdateBlad(taal, updates, stand, nieuw, onLater = { updates.later(); toon = false; open = false }, onSluit = { open = false })
}

/** Wat er nieuw is, en de knop om bij te werken. Sluiten stopt een download niet. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun UpdateBlad(taal: Taal, updates: Updates, stand: UpdateStand, nieuw: Uitgave, onLater: () -> Unit, onSluit: () -> Unit) {
    val context = LocalContext.current
    // een grote download stopt soms als het scherm uitgaat
    val scherm = LocalView.current
    DisposableEffect(scherm, stand.deel != null) {
        val wasAan = scherm.keepScreenOn
        if (stand.deel != null) scherm.keepScreenOn = true
        onDispose { scherm.keepScreenOn = wasAan }
    }
    ModalBottomSheet(onDismissRequest = onSluit, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = vlak2, contentColor = tekst) {
        Column(
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(start = 22.dp, end = 22.dp, bottom = 14.dp),
        ) {
            Text(taal.versie.format(nieuw.versie), style = MaterialTheme.typography.titleMedium)
            if (nieuw.nieuw.isNotEmpty()) Text(nieuw.nieuw, style = MaterialTheme.typography.bodyMedium)
            val deel = stand.deel
            val melding = stand.melding
            when {
                deel != null -> {
                    Uitleg(if (deel < 1f) taal.download.format((deel * 100).toInt()) else taal.openen)
                    Box(Modifier.fillMaxWidth().height(6.dp).clip(CircleShape).background(vlak4)) {
                        Box(Modifier.fillMaxWidth(deel).height(6.dp).background(accent))
                    }
                }
                melding != null -> Uitleg(taal.melding(melding))
                else -> Uitleg(taal.blijft.format(Formatter.formatShortFileSize(context, nieuw.grootte)))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (deel != null) Knop(taal.stop, updates::stop)
                else {
                    Knop(taal.werkBij, updates::installeer, hoofd = true)
                    Knop(taal.later, onLater)
                }
            }
        }
    }
}

/** Bij de instellingen: welke versie je hebt, een knop om te kijken, en of de app het zelf doet. */
@Composable
fun UpdateInstelling(taal: Taal, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val updates = remember { Updates.van(context) }
    val stand by updates.stand.collectAsStateWithLifecycle()
    var open by rememberSaveable { mutableStateOf(false) }
    val nieuw = stand.nieuw
    LaunchedEffect(nieuw == null) { if (nieuw == null) open = false }
    Column(modifier) {
        Text(taal.versie.format(updates.versie), style = MaterialTheme.typography.titleLarge, color = tekst)
        val melding = stand.melding
        Uitleg(
            when {
                stand.kijkt -> taal.bezig
                melding != null -> taal.melding(melding)
                nieuw != null -> taal.teInstalleren.format(nieuw.versie)
                stand.gekeken > 0 -> taal.bij.format(taal.moment(stand.gekeken))
                else -> taal.nooit
            },
            Modifier.padding(top = 2.dp, bottom = 12.dp),
        )
        // onder elkaar als het niet past, bijvoorbeeld met grote letters
        FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            if (nieuw != null) Knop(taal.naar.format(nieuw.versie), { open = true }, hoofd = true)
            Knop(taal.kijk, { updates.kijk(meteen = true) }, aan = !stand.kijkt && stand.deel == null)
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth().toggleable(stand.aan, role = Role.Switch, onValueChange = updates::zetAan).padding(vertical = 10.dp),
        ) {
            Column(Modifier.weight(1f).padding(end = 14.dp)) {
                Text(taal.vanzelf, style = MaterialTheme.typography.titleMedium, color = tekst)
                Uitleg(if (stand.aan) taal.vanzelfAan else taal.vanzelfUit)
            }
            Switch(
                stand.aan, null,
                colors = SwitchDefaults.colors(checkedThumbColor = zwart, checkedTrackColor = accent, uncheckedThumbColor = neutraal, uncheckedTrackColor = vlak3, uncheckedBorderColor = lijn),
            )
        }
    }
    if (open && nieuw != null) UpdateBlad(taal, updates, stand, nieuw, onLater = { updates.later(); open = false }, onSluit = { open = false })
}

@Composable
private fun Uitleg(wat: String, modifier: Modifier = Modifier) = Text(wat, modifier, style = MaterialTheme.typography.bodyMedium, color = neutraal)

@Composable
private fun Knop(wat: String, onClick: () -> Unit, hoofd: Boolean = false, aan: Boolean = true) = Button(
    onClick = onClick,
    enabled = aan,
    shape = CircleShape,
    contentPadding = PaddingValues(horizontal = 22.dp, vertical = 13.dp),
    colors = ButtonDefaults.buttonColors(
        containerColor = if (hoofd) accent else vlak4,
        contentColor = if (hoofd) zwart else tekst,
        disabledContainerColor = vlak2,
        disabledContentColor = neutraal,
    ),
) { Text(wat, style = MaterialTheme.typography.titleSmall) }
