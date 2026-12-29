package nl.ltc.galerij.ui.instellingen

import android.content.ActivityNotFoundException
import android.content.pm.PackageManager
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import kotlinx.coroutines.launch
import nl.ltc.galerij.R
import nl.ltc.galerij.index.IndexDatabase
import nl.ltc.galerij.index.Indexeerder
import nl.ltc.galerij.laptop.Laptop
import nl.ltc.galerij.prullenbak.magDirect
import nl.ltc.galerij.prullenbak.mediaBeherenScherm
import nl.ltc.galerij.regels.Voorkeuren
import nl.ltc.galerij.ui.alles.korteDatumTijd
import nl.ltc.galerij.ui.mappen.formatteerAantal
import nl.ltc.galerij.ui.theme.LtcKleuren
import nl.ltc.galerij.ui.zoek.InlezenKaart
import nl.ltc.galerij.zoek.ZoekIndexeerder
import java.time.ZoneId

@Composable
fun InstellingenScherm(onDubbel: () -> Unit) {
    val context = LocalContext.current
    val appVersie = remember(context) {
        try {
            context.packageManager.getPackageInfo(
                context.packageName,
                PackageManager.PackageInfoFlags.of(0),
            ).versionName ?: ""
        } catch (_: PackageManager.NameNotFoundException) {
            ""
        }
    }
    val indexeerder = remember(context) { Indexeerder.van(context) }
    val dao = remember(context) { IndexDatabase.van(context).dao() }
    val items by remember(dao) { dao.aantalItems() }.collectAsState(initial = 0)
    val mappen by remember(dao) { dao.aantalMappen() }.collectAsState(initial = 0)
    val verrijkt by remember(dao) { dao.aantalVerrijkt() }.collectAsState(initial = 0)
    val wachtendeTijden by remember(dao) { dao.aantalWachtendeTijden() }.collectAsState(initial = 0)
    val laptopStand by remember(context) { Laptop.van(context).stand }.collectAsState()
    val bezig by indexeerder.bezig.collectAsState()
    val metadataBezig by indexeerder.metadataBezig.collectAsState()
    val zoekVoortgang by remember(context) { ZoekIndexeerder.van(context).voortgang }.collectAsState()
    val scope = rememberCoroutineScope()
    val voorkeuren = remember(context) { Voorkeuren.van(context) }
    val appsInAlles by voorkeuren.appsInAlles.collectAsState()
    val vanApps by remember(dao) { dao.vanApps() }.collectAsState(initial = null)

    var metEenTik by remember { mutableStateOf(magDirect(context)) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { metEenTik = magDirect(context) }

    // inlezen kan alleen met de app open; dan moet het scherm hier niet vanzelf uitgaan
    val scherm = LocalView.current
    DisposableEffect(scherm, zoekVoortgang.bezig) {
        scherm.keepScreenOn = zoekVoortgang.bezig
        onDispose { scherm.keepScreenOn = false }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp, vertical = 12.dp),
    ) {
        InlezenKaart(
            voortgang = zoekVoortgang,
            uitleg = "Met dit scherm open (het blijft aan) gaat het het snelst. Is de app dicht, dan gaat het in stukjes verder; " +
                "aan de lader het vlotst. Documenten en bonnetjes gaan voor. Alles blijft op je telefoon.",
        )

        Spacer(modifier = Modifier.height(24.dp))
        Kop("Opruimen")
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .clickable(role = Role.Button, onClick = onDubbel)
                .padding(vertical = 12.dp),
        ) {
            Text(
                text = "Dubbele foto's zoeken",
                style = MaterialTheme.typography.bodyLarge,
                color = LtcKleuren.tekst,
                modifier = Modifier.weight(1f),
            )
            // de pijl terug, maar dan de andere kant op
            Icon(
                painter = painterResource(R.drawable.ic_terug),
                contentDescription = null,
                tint = LtcKleuren.neutraal,
                modifier = Modifier
                    .size(20.dp)
                    .rotate(180f),
            )
        }

        Spacer(modifier = Modifier.height(24.dp))
        Kop("Versie")
        Waarde(appVersie)

        Spacer(modifier = Modifier.height(24.dp))
        Kop("Index")
        Waarde(if (bezig) "Bezig met inlezen…" else "Index: $items items, $mappen mappen")
        if (items > 0) {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = if (metadataBezig) {
                    "Tijden en locaties lezen: $verrijkt / $items"
                } else {
                    "Tijden en locaties: $verrijkt / $items"
                },
                style = MaterialTheme.typography.bodyMedium,
                color = LtcKleuren.neutraal,
            )
        }
        Spacer(modifier = Modifier.height(12.dp))
        OutlinedButton(
            onClick = { scope.launch { indexeerder.opnieuwInlezen() } },
            enabled = !bezig,
            colors = ButtonDefaults.outlinedButtonColors(contentColor = LtcKleuren.accent),
        ) {
            Text("Opnieuw inlezen")
        }
        if (!metadataBezig && wachtendeTijden > 0) {
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = if (wachtendeTijden == 1) "1 tijd bijgewerkt" else "$wachtendeTijden tijden bijgewerkt",
                style = MaterialTheme.typography.bodyMedium,
                color = LtcKleuren.neutraal,
            )
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedButton(
                onClick = { scope.launch { indexeerder.pasTijdenToe() } },
                enabled = !bezig,
                colors = ButtonDefaults.outlinedButtonColors(contentColor = LtcKleuren.accent),
            ) {
                Text("Volgorde toepassen")
            }
        }

        laptopStand?.let { stand ->
            Spacer(modifier = Modifier.height(24.dp))
            Kop("Laptop")
            Waarde(
                if (stand.ontbreekt.isEmpty()) {
                    "Alle ${formatteerAantal(stand.verwacht)} foto's en video's van je laptop staan hier"
                } else {
                    "${formatteerAantal(stand.ontbreekt.size)} van de ${formatteerAantal(stand.verwacht)} foto's en video's van je laptop ontbreken"
                },
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Op de kaart: ${formatteerAantal(stand.plekGevonden)} van ${formatteerAantal(stand.plekVerwacht)}. " +
                    "Lijst van ${stand.gemaakt.take(16).replace('T', ' ')}.",
                style = MaterialTheme.typography.bodyMedium,
                color = LtcKleuren.neutraal,
            )
        }

        Spacer(modifier = Modifier.height(24.dp))
        Kop("Verwijderen")
        SchakelRij(tekst = "Met één tik, zonder vraag van Android", aan = metEenTik) {
            try {
                context.startActivity(mediaBeherenScherm(context))
            } catch (_: ActivityNotFoundException) {
                // dit toestel kent het scherm niet; dan blijft Android het vragen
            }
        }

        Spacer(modifier = Modifier.height(24.dp))
        Kop("Foto's van WhatsApp, Telegram en LINE")
        SchakelRij(tekst = "Ook in Alles tonen", aan = appsInAlles, onWissel = voorkeuren::zetAppsInAlles)
        val apps = vanApps
        if (apps != null) {
            val nieuwste = apps.nieuwsteUtc
            Text(
                text = if (apps.aantal == 0 || nieuwste == null) {
                    "Android geeft geen foto's van deze apps door. Zet in WhatsApp bij Instellingen, Chats de " +
                        "zichtbaarheid van media aan. Nieuwe foto's komen daarna vanzelf in de app."
                } else {
                    "${formatteerAantal(apps.aantal)} gevonden, de nieuwste van " +
                        korteDatumTijd(nieuwste, ZoneId.systemDefault())
                },
                style = MaterialTheme.typography.bodyMedium,
                color = LtcKleuren.neutraal,
            )
        }
    }
}

@Composable
private fun Kop(tekst: String) {
    Text(text = tekst, style = MaterialTheme.typography.labelMedium, color = LtcKleuren.neutraal)
    Spacer(modifier = Modifier.height(4.dp))
}

@Composable
private fun Waarde(tekst: String) {
    Text(text = tekst, style = MaterialTheme.typography.bodyLarge, color = LtcKleuren.tekst)
}

@Composable
private fun SchakelRij(tekst: String, aan: Boolean, onWissel: (Boolean) -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .toggleable(value = aan, role = Role.Switch, onValueChange = onWissel)
            .padding(vertical = 8.dp),
    ) {
        Text(
            text = tekst,
            style = MaterialTheme.typography.bodyLarge,
            color = LtcKleuren.tekst,
            modifier = Modifier.weight(1f),
        )
        Switch(
            checked = aan,
            onCheckedChange = null,
            colors = SwitchDefaults.colors(
                checkedThumbColor = LtcKleuren.vlak0,
                checkedTrackColor = LtcKleuren.accent,
                uncheckedThumbColor = LtcKleuren.neutraal,
                uncheckedTrackColor = LtcKleuren.vlak3,
                uncheckedBorderColor = LtcKleuren.lijn,
            ),
        )
    }
}
