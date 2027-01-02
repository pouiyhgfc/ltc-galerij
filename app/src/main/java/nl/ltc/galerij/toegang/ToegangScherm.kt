package nl.ltc.galerij.toegang

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.LocalActivity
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import nl.ltc.galerij.ui.theme.LtcKleuren
import nl.ltc.updates.Taal
import nl.ltc.updates.UpdateRegel

/** Rustig scherm zolang er geen volledige toegang tot foto's en video's is. */
@Composable
fun ToegangScherm(status: ToegangStatus, onGewijzigd: () -> Unit) {
    val context = LocalContext.current
    val activity = LocalActivity.current
    var geweigerd by rememberSaveable { mutableStateOf(false) }
    var magVragen by rememberSaveable { mutableStateOf(true) }
    val vraag = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        geweigerd = true
        // na twee keer weigeren toont Android de vraag niet meer; dan kan het alleen nog in de instellingen
        magVragen = activity?.kanNogVragen() ?: true
        onGewijzigd()
    }

    Column(
        modifier = Modifier.fillMaxSize().padding(32.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        UpdateRegel(Taal.NL)
        Text("LTC Galerij", style = MaterialTheme.typography.headlineSmall, color = LtcKleuren.accent)
        Text(
            text = when (status) {
                ToegangStatus.GEDEELTELIJK ->
                    "Je hebt alleen toegang gegeven tot een paar foto's. LTC Galerij heeft toegang tot al je foto's en video's nodig om je bibliotheek te tonen. Kies in de instellingen bij Foto's en video's voor \"Altijd alles toestaan\"."
                else -> when {
                    !geweigerd ->
                        "LTC Galerij heeft toegang tot je foto's en video's nodig om ze te tonen. Je originele bestanden blijven zoals ze zijn."
                    magVragen -> "Zonder toegang kan LTC Galerij je foto's niet tonen."
                    else ->
                        "Zonder toegang kan LTC Galerij je foto's niet tonen. Kies in de instellingen bij Rechten, Foto's en video's voor \"Altijd alles toestaan\"."
                }
            },
            color = LtcKleuren.tekst,
        )
        // één knop: vragen zolang dat kan, anders naar de instellingen
        if (status == ToegangStatus.GEEN && magVragen) {
            Button(onClick = { vraag.launch(gevraagdeRechten) }) { Text("Toegang geven") }
        } else {
            Button(onClick = {
                context.startActivity(
                    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null)),
                )
            }) { Text("Open instellingen") }
        }
    }
}

private fun Activity.kanNogVragen(): Boolean = shouldShowRequestPermissionRationale(Manifest.permission.READ_MEDIA_IMAGES)
