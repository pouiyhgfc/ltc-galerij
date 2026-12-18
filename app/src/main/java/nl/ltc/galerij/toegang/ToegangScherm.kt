package nl.ltc.galerij.toegang

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import nl.ltc.galerij.ui.theme.LtcKleuren

/** Rustig scherm zolang er geen volledige toegang tot foto's en video's is. */
@Composable
fun ToegangScherm(status: ToegangStatus, onGewijzigd: () -> Unit) {
    val context = LocalContext.current
    val vraag = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { onGewijzigd() }

    Column(
        modifier = Modifier.fillMaxSize().padding(32.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("LTC Galerij", style = MaterialTheme.typography.headlineSmall, color = LtcKleuren.accent)
        Text(
            text = when (status) {
                ToegangStatus.GEDEELTELIJK ->
                    "Je hebt alleen toegang gegeven tot een paar foto's. LTC Galerij heeft toegang tot al je foto's en video's nodig om je bibliotheek te tonen. Kies in de instellingen bij Foto's en video's voor \"Altijd alles toestaan\"."
                else ->
                    "LTC Galerij heeft toegang tot je foto's en video's nodig om ze te tonen. De app verandert niets aan je bestanden."
            },
            color = LtcKleuren.tekst,
        )
        if (status == ToegangStatus.GEEN) {
            Button(onClick = { vraag.launch(gevraagdeRechten) }) { Text("Toegang geven") }
        }
        Button(onClick = {
            context.startActivity(
                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null)),
            )
        }) { Text("Open instellingen") }
    }
}
