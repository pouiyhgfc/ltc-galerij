package nl.ltc.galerij.ui.instellingen

import android.content.pm.PackageManager
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import nl.ltc.galerij.index.IndexDatabase
import nl.ltc.galerij.index.Indexeerder
import nl.ltc.galerij.ui.theme.LtcKleuren

@Composable
fun InstellingenScherm() {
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
    val bezig by indexeerder.bezig.collectAsState()
    val scope = rememberCoroutineScope()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
    ) {
        Kop("Versie")
        Waarde(appVersie)

        Spacer(modifier = Modifier.height(24.dp))
        Kop("Index")
        Waarde(if (bezig) "Bezig met inlezen…" else "Index: $items items, $mappen mappen")
        Spacer(modifier = Modifier.height(12.dp))
        OutlinedButton(
            onClick = { scope.launch { indexeerder.opnieuwInlezen() } },
            enabled = !bezig,
            colors = ButtonDefaults.outlinedButtonColors(contentColor = LtcKleuren.accent),
        ) {
            Text("Opnieuw inlezen")
        }

        Spacer(modifier = Modifier.height(24.dp))
        Kop("Verborgen mappen")
        Text(
            text = "Mappen van WhatsApp, Telegram en LINE worden overgeslagen, " +
                "behalve alles onder Pictures/Fotobibliotheek.",
            style = MaterialTheme.typography.bodyMedium,
            color = LtcKleuren.tekst,
        )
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
