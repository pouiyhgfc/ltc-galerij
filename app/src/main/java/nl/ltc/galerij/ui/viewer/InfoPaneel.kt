package nl.ltc.galerij.ui.viewer

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import nl.ltc.galerij.index.MediaItem
import nl.ltc.galerij.ui.alles.formatteerDuur
import nl.ltc.galerij.ui.theme.LtcKleuren
import java.time.Instant
import java.time.ZoneId
import kotlin.math.roundToLong

private val MAANDNAMEN = listOf(
    "januari",
    "februari",
    "maart",
    "april",
    "mei",
    "juni",
    "juli",
    "augustus",
    "september",
    "oktober",
    "november",
    "december",
)

fun formatteerDatumTijd(momentUtc: Long, zone: ZoneId): String {
    val datumTijd = Instant.ofEpochMilli(momentUtc).atZone(zone)
    val maand = MAANDNAMEN[datumTijd.monthValue - 1]
    val uur = datumTijd.hour.toString().padStart(2, '0')
    val minuut = datumTijd.minute.toString().padStart(2, '0')
    return "${datumTijd.dayOfMonth} $maand ${datumTijd.year}, $uur:$minuut"
}

fun formatteerGrootteMb(grootteBytes: Long): String {
    val tienden = ((grootteBytes.coerceAtLeast(0L) * 10.0) / (1024.0 * 1024.0)).roundToLong()
    val geheel = tienden / 10L
    val rest = tienden % 10L
    return "$geheel,$rest MB"
}

fun formatteerAfmetingen(breedte: Int, hoogte: Int): String? =
    if (breedte > 0 && hoogte > 0) "$breedte × $hoogte" else null

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InfoPaneel(
    item: MediaItem,
    onSluit: () -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onSluit,
        containerColor = LtcKleuren.vlak2,
        contentColor = LtcKleuren.tekst,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
        ) {
            Text(
                text = item.naam,
                style = MaterialTheme.typography.titleMedium,
                color = LtcKleuren.tekst,
            )
            Spacer(modifier = Modifier.height(12.dp))
            HorizontalDivider(color = LtcKleuren.lijn)
            Spacer(modifier = Modifier.height(12.dp))

            InfoRij("Datum", formatteerDatumTijd(item.momentUtc, ZoneId.systemDefault()))
            InfoRij("Map", item.map.removePrefix("/storage/emulated/0/"))
            formatteerAfmetingen(item.breedte, item.hoogte)?.let {
                InfoRij("Afmetingen", it)
            }
            InfoRij("Grootte", formatteerGrootteMb(item.grootte))
            val duurMs = item.duurMs
            if (item.isVideo && duurMs != null && duurMs >= 0L) {
                InfoRij("Duur", formatteerDuur(duurMs))
            }
        }
    }
}

@Composable
private fun InfoRij(label: String, waarde: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = LtcKleuren.neutraal,
            modifier = Modifier.width(104.dp),
        )
        Text(
            text = waarde,
            style = MaterialTheme.typography.bodyMedium,
            color = LtcKleuren.tekst,
            modifier = Modifier.weight(1f),
        )
    }
}
