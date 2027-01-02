package nl.ltc.galerij.ui.verplaats

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import nl.ltc.galerij.R
import nl.ltc.galerij.ui.mappen.formatteerAantal
import nl.ltc.galerij.ui.theme.LtcKleuren

/** Balk met Terugzetten na het verplaatsen (8 s zichtbaar, zelfde stijl als TerugzetBalk). */
@Composable
internal fun VerplaatsBalk(
    aantal: Int,
    mapNaam: String,
    onTerugzetten: () -> Unit,
    modifier: Modifier = Modifier,
) {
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
            painter = painterResource(R.drawable.ic_naar_map),
            contentDescription = null,
            tint = LtcKleuren.neutraal,
            modifier = Modifier.size(22.dp),
        )
        Text(
            text = "${formatteerAantal(aantal)} verplaatst naar $mapNaam",
            style = MaterialTheme.typography.titleSmall,
            color = LtcKleuren.tekst,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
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
