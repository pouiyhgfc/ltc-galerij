package nl.ltc.galerij.ui.instellingen

import android.content.pm.PackageManager
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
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

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
    ) {
        Text(
            text = "Versie",
            style = MaterialTheme.typography.labelMedium,
            color = LtcKleuren.neutraal,
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = appVersie,
            style = MaterialTheme.typography.bodyLarge,
            color = LtcKleuren.tekst,
        )
    }
}
