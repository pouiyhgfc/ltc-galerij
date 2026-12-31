package nl.ltc.bestanden.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Environment
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import nl.ltc.bestanden.R
import nl.ltc.bestanden.kern.RijSoort
import nl.ltc.bestanden.kern.Soort
import nl.ltc.bestanden.openen.deelBestanden
import nl.ltc.bestanden.openen.openBestand
import nl.ltc.bestanden.ui.mappen.MappenScherm
import nl.ltc.bestanden.ui.theme.LtcKleuren
import nl.ltc.bestanden.ui.vensters.FavorietenScherm
import nl.ltc.bestanden.ui.vensters.OpslagScherm
import nl.ltc.bestanden.ui.vensters.VensterInhoud
import nl.ltc.bestanden.ui.vensters.ZoekScherm

@Composable
fun LtcApp() {
    var toegang by remember { mutableStateOf(Environment.isExternalStorageManager()) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { toegang = Environment.isExternalStorageManager() }
    if (!toegang) return ToegangScherm()

    val model: AppModel = viewModel()
    val eigenaar = LocalLifecycleOwner.current
    LaunchedEffect(model) {
        model.begin()
        eigenaar.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) { model.inBeeld() }
    }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { model.bewaar() }
    VraagMelding(model)

    val kiest = model.tab == Tab.MAPPEN && model.paneel.gekozen.isNotEmpty()
    // de laatste die hier staat en aan is, krijgt de terugknop
    val staat by model.paneel.boom.staat.collectAsStateWithLifecycle()
    val opWortel = staat.rijen.any { it.soort == RijSoort.OPSLAG && it.pad == staat.huidigeMap }
    BackHandler(model.tab == Tab.MAPPEN && !opWortel) { model.paneel.boom.terug() }
    BackHandler(model.tab != Tab.MAPPEN) { model.gaNaar(Tab.MAPPEN) }
    BackHandler(kiest) { model.paneel.kiesNiets() }

    Box(Modifier.fillMaxSize().background(LtcKleuren.vlak0)) {
        Column(Modifier.fillMaxSize()) {
            Box(Modifier.weight(1f)) {
                if (model.klaar) {
                    when (model.tab) {
                        Tab.MAPPEN -> MappenScherm(model)
                        Tab.FAVORIETEN -> FavorietenScherm(model)
                        Tab.ZOEKEN -> ZoekScherm(model)
                        Tab.OPSLAG -> OpslagScherm(model)
                    }
                }
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.align(Alignment.BottomCenter).padding(horizontal = 12.dp, vertical = 8.dp),
                ) {
                    HerstelRegel(model)
                    BerichtRegel(model)
                    BezigRegel(model)
                }
            }
            if (kiest) KeuzeBalk(model) else TabBalk(model)
        }
        model.venster?.let { venster ->
            BackHandler { model.venster = null }
            Box(Modifier.fillMaxSize().background(LtcKleuren.vlak0).clickable(enabled = false) {}.imePadding()) { VensterInhoud(model, venster) }
        }
    }
}

@Composable
private fun ToegangScherm() {
    val context = LocalContext.current
    Column(
        verticalArrangement = Arrangement.spacedBy(18.dp, Alignment.CenterVertically),
        modifier = Modifier.fillMaxSize().background(LtcKleuren.vlak0).padding(30.dp),
    ) {
        Text("LTC Bestanden", style = MaterialTheme.typography.headlineMedium, color = LtcKleuren.tekst)
        Uitleg("Om je bestanden te tonen en te verplaatsen heeft de app toegang tot alle bestanden nodig. Zet dat in het volgende scherm aan en ga terug. Er gaat niets naar internet: de app heeft daar geen toegang toe.")
        HoofdKnop("Toegang geven", onClick = {
            val hier = Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, Uri.fromParts("package", context.packageName, null))
            runCatching { context.startActivity(hier) }.onFailure { context.startActivity(Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION)) }
        })
    }
}

/** Het recht op een melding pas vragen als er echt iets lang duurt. */
@Composable
private fun VraagMelding(model: AppModel) {
    val context = LocalContext.current
    val vraag = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
    val bezig by model.motor.bezig.collectAsStateWithLifecycle()
    val groot = (bezig?.totaal ?: 0) > 200L shl 20
    LaunchedEffect(groot) {
        if (groot && context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            vraag.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
}

private val BALK_HOOGTE = 72.dp

@Composable
private fun TabBalk(model: AppModel) = Balk {
    for (tab in Tab.entries) {
        val aan = model.tab == tab
        BalkKnop(if (aan) tab.icoonVol else tab.icoon, tab.label, if (aan) LtcKleuren.accent else LtcKleuren.neutraal, aan) { model.gaNaar(tab) }
    }
}

/** Staat precies op de plek van de tabs, even hoog, zodat er niets verspringt. */
@Composable
private fun KeuzeBalk(model: AppModel) = Balk {
    val context = LocalContext.current
    var meer by remember { mutableStateOf(false) }
    val paden = model.gekozenPaden()
    val staat by model.paneel.boom.staat.collectAsStateWithLifecycle()
    BalkKnop(R.drawable.ic_sluiten, aantalTekst(paden.size), LtcKleuren.accent) { model.paneel.kiesNiets() }
    BalkKnop(R.drawable.ic_kopie, "Kopieer") { model.vraagDoel(Soort.KOPIEER) }
    BalkKnop(R.drawable.ic_verplaats, "Verplaats") { model.vraagDoel(Soort.VERPLAATS) }
    BalkKnop(R.drawable.ic_verwijderen, "Verwijder") { model.verwijderGekozen() }
    Box(Modifier.weight(1f)) {
        Row { BalkKnop(R.drawable.ic_meer, "Meer") { meer = true } }
        DropdownMenu(meer, { meer = false }, containerColor = LtcKleuren.vlak3) {
            val gekozen = staat.rijen.filter { it.pad in paden }
            val alleenBestanden = gekozen.all { it.soort == RijSoort.BESTAND }
            @Composable
            fun keuze(tekst: String, wat: () -> Unit) = DropdownMenuItem(
                text = { Text(tekst, style = MaterialTheme.typography.titleSmall, color = LtcKleuren.tekst) },
                onClick = { meer = false; wat() },
            )
            if (paden.size == 1) keuze("Hernoemen") { model.venster = Venster.Hernoem(paden.single()) }
            if (alleenBestanden) keuze("Delen") { context.deelBestanden(paden) }
            if (alleenBestanden && paden.size == 1) keuze("Openen met") { context.openBestand(paden.single(), kies = true) }
            if (paden.size == 1 && !alleenBestanden) {
                keuze(if (paden.single() in model.favorieten) "Uit favorieten" else "Bij favorieten") {
                    model.wisselFavoriet(paden.single())
                    model.paneel.kiesNiets()
                }
            }
            keuze("Alles in deze map") {
                val map = staat.huidigeMap
                model.paneel.kiesAlles(staat.rijen.filter { it.soort != RijSoort.MELDING && it.pad.substringBeforeLast('/') == map }.map { it.pad })
            }
            keuze("Eigenschappen") { model.venster = Venster.Eigenschappen(paden) }
        }
    }
}

@Composable
private fun Balk(knoppen: @Composable RowScope.() -> Unit) {
    Row(
        Modifier.fillMaxWidth().background(LtcKleuren.vlak0).navigationBarsPadding().height(BALK_HOOGTE).padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        content = knoppen,
    )
}

@Composable
private fun RowScope.BalkKnop(icoon: Int, tekst: String, kleur: androidx.compose.ui.graphics.Color = LtcKleuren.tekst, gekozen: Boolean = false, onClick: () -> Unit) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(5.dp, Alignment.CenterVertically),
        modifier = Modifier.weight(1f).height(BALK_HOOGTE).clickable(role = Role.Tab, onClick = onClick).semantics { selected = gekozen },
    ) {
        Icon(painterResource(icoon), null, tint = kleur, modifier = Modifier.size(25.dp))
        Text(tekst, style = MaterialTheme.typography.labelMedium, color = kleur, maxLines = 1)
    }
}

@Composable
private fun Regel(knoppen: @Composable RowScope.() -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .background(LtcKleuren.vlak4, RoundedCornerShape(18.dp))
            .padding(start = 18.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
        content = knoppen,
    )
}

@Composable
private fun BerichtRegel(model: AppModel) {
    val bericht by model.motor.bericht.collectAsStateWithLifecycle()
    val b = bericht ?: return
    Regel {
        Column(Modifier.weight(1f).padding(vertical = 7.dp)) {
            Text(b.tekst, style = MaterialTheme.typography.titleSmall, color = LtcKleuren.tekst, maxLines = 2, overflow = TextOverflow.Ellipsis)
            for ((naam, uitleg) in b.problemen.take(3)) {
                Text("$naam: $uitleg", style = MaterialTheme.typography.labelMedium, color = LtcKleuren.neutraal, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            if (b.problemen.size > 3) Text("en nog ${b.problemen.size - 3} niet gelukt", style = MaterialTheme.typography.labelMedium, color = LtcKleuren.neutraal)
        }
        if (b.prullenbak.isNotEmpty()) {
            HoofdKnop("Terugzetten", onClick = {
                model.motor.berichtWeg()
                model.motor.zetTerug(b.prullenbak)
            })
        } else {
            Knop(R.drawable.ic_sluiten, "Sluiten", { model.motor.berichtWeg() }, LtcKleuren.neutraal)
        }
    }
}

@Composable
private fun BezigRegel(model: AppModel) {
    val bezig by model.motor.bezig.collectAsStateWithLifecycle()
    val b = bezig ?: return
    Regel {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.weight(1f).padding(vertical = 8.dp)) {
            Text(b.titel, style = MaterialTheme.typography.titleSmall, color = LtcKleuren.tekst, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (b.totaal > 0) {
                LinearProgressIndicator(progress = { b.deel }, color = LtcKleuren.accent, trackColor = LtcKleuren.lijn, drawStopIndicator = {}, modifier = Modifier.fillMaxWidth())
                Text(
                    "${grootteTekst(b.bytes)} van ${grootteTekst(b.totaal)}  ·  ${b.bestand}",
                    style = MaterialTheme.typography.labelMedium,
                    color = LtcKleuren.neutraal,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Knop(R.drawable.ic_sluiten, "Stoppen", { model.motor.stop() })
    }
}

@Composable
private fun HerstelRegel(model: AppModel) {
    val open by model.motor.teHerstellen.collectAsStateWithLifecycle()
    if (open.isEmpty()) return
    val dubbel = open.sumOf { it.dubbel.size }
    val gered = open.flatMap { it.gered }
    Column(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxWidth().background(LtcKleuren.vlak4, RoundedCornerShape(18.dp)).padding(18.dp),
    ) {
        Text("Het verplaatsen is de vorige keer afgebroken", style = MaterialTheme.typography.titleSmall, color = LtcKleuren.tekst)
        Uitleg(
            listOfNotNull(
                if (dubbel > 0) "${aantalTekst(dubbel)} staat nu op allebei de plekken. Er is niets kwijt." else null,
                if (gered.isNotEmpty()) "Van ${aantalTekst(gered.size)} was het origineel weg. De kopie heet nu ${gered.first().name} en kan onvolledig zijn." else null,
            ).joinToString(" "),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (dubbel > 0) HoofdKnop("Origineel weg", onClick = { model.motor.rondHerstelAf(nl.ltc.bestanden.kern.DubbelKeuze.BRON_NAAR_PRULLENBAK) })
            StilleKnop(if (dubbel > 0) "Beide houden" else "Begrepen", onClick = { model.motor.rondHerstelAf(nl.ltc.bestanden.kern.DubbelKeuze.BEIDE_HOUDEN) })
        }
    }
}
