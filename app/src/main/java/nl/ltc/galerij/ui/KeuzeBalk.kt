package nl.ltc.galerij.ui

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import nl.ltc.galerij.R
import nl.ltc.galerij.ui.mappen.formatteerAantal
import nl.ltc.galerij.ui.theme.LtcKleuren

/** Staat tijdens het kiezen op de plek van de tabbalk. */
@Composable
fun KeuzeBalk(
    aantal: Int,
    onSluit: () -> Unit,
    onVerplaats: () -> Unit,
    onDelen: () -> Unit,
    onVerwijder: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(LtcKleuren.vlak0)
            .navigationBarsPadding(),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(LtcKleuren.lijn),
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .height(80.dp)
                .padding(horizontal = 4.dp),
        ) {
            IconButton(onClick = onSluit) {
                Icon(
                    painter = painterResource(R.drawable.ic_sluiten),
                    contentDescription = "Kiezen stoppen",
                    tint = LtcKleuren.tekst,
                )
            }
            Text(
                text = "${formatteerAantal(aantal)} gekozen",
                style = MaterialTheme.typography.titleSmall,
                color = LtcKleuren.tekst,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .weight(1f)
                    .padding(start = 2.dp),
            )
            KeuzeKnop(label = "Verplaatsen", icoon = R.drawable.ic_verplaatsen, onClick = onVerplaats)
            KeuzeKnop(label = "Delen", icoon = R.drawable.ic_delen, onClick = onDelen)
            KeuzeKnop(label = "Verwijderen", icoon = R.drawable.ic_verwijderen, onClick = onVerwijder)
        }
    }
}

@Composable
private fun KeuzeKnop(label: String, @DrawableRes icoon: Int, onClick: () -> Unit) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(5.dp, Alignment.CenterVertically),
        modifier = Modifier
            .fillMaxHeight()
            .clip(RoundedCornerShape(16.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 8.dp),
    ) {
        Icon(
            painter = painterResource(icoon),
            contentDescription = null,
            tint = LtcKleuren.tekst,
            modifier = Modifier.size(24.dp),
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = LtcKleuren.tekst,
            maxLines = 1,
            softWrap = false,
        )
    }
}
