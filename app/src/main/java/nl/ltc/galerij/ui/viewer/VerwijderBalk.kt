package nl.ltc.galerij.ui.viewer

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import nl.ltc.galerij.R
import nl.ltc.galerij.ui.theme.LtcKleuren

/** Even bij de duim na het verwijderen, voor alles van daarnet samen. Daarna staat het nog 30 dagen in Mappen, Prullenbak. */
@Composable
internal fun TerugzetBalk(aantal: Int, onTerugzetten: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier
            .padding(horizontal = 12.dp)
            .fillMaxWidth()
            .background(LtcKleuren.vlak2, RoundedCornerShape(20.dp))
            .padding(start = 18.dp, end = 10.dp, top = 8.dp, bottom = 8.dp),
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_verwijderen),
            contentDescription = null,
            tint = LtcKleuren.neutraal,
            modifier = Modifier.size(22.dp),
        )
        Text(
            text = if (aantal == 1) "Verwijderd" else "$aantal verwijderd",
            style = MaterialTheme.typography.titleSmall,
            color = LtcKleuren.tekst,
            modifier = Modifier.weight(1f),
        )
        Button(
            onClick = onTerugzetten,
            shape = CircleShape,
            contentPadding = PaddingValues(horizontal = 18.dp),
            colors = ButtonDefaults.buttonColors(containerColor = LtcKleuren.accent, contentColor = LtcKleuren.vlak0),
        ) {
            Text(text = "Terugzetten", style = MaterialTheme.typography.labelLarge)
        }
    }
}

/** Eén keer, bij de eerste keer Verwijderen: met 'Media beheren' aan komt Android er niet meer tussen. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun VerwijderUitleg(onAanzetten: () -> Unit, onNietNu: () -> Unit, onSluit: () -> Unit) {
    ModalBottomSheet(
        onDismissRequest = onSluit,
        containerColor = LtcKleuren.vlak2,
        contentColor = LtcKleuren.tekst,
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
        ) {
            Text(text = "Verwijderen met één tik", style = MaterialTheme.typography.titleLarge)
            Text(
                text = "Zet hiervoor één keer Media beheren aan. Foto's gaan altijd eerst 30 dagen naar de prullenbak.",
                style = MaterialTheme.typography.bodyMedium,
                color = LtcKleuren.neutraal,
            )
            Button(
                onClick = onAanzetten,
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(containerColor = LtcKleuren.accent, contentColor = LtcKleuren.vlak0),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
            ) {
                Text(text = "Aanzetten", style = MaterialTheme.typography.labelLarge)
            }
            TextButton(onClick = onNietNu, modifier = Modifier.fillMaxWidth()) {
                Text(text = "Nee, laat Android het elke keer vragen", color = LtcKleuren.neutraal)
            }
        }
    }
}
