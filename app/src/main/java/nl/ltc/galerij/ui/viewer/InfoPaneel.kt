package nl.ltc.galerij.ui.viewer

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import nl.ltc.galerij.index.MediaItem
import nl.ltc.galerij.index.effectiefMomentUtc
import nl.ltc.galerij.index.opnameZone
import nl.ltc.galerij.tijd.geldigeCoordinaten
import nl.ltc.galerij.tijd.parseZoneId
import nl.ltc.galerij.ui.alles.formatteerDuur
import nl.ltc.galerij.ui.theme.LtcKleuren
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import kotlin.math.abs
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

fun formatteerTijdzone(
    momentUtc: Long,
    tijdzoneId: String?,
    standaardZone: ZoneId = ZoneId.systemDefault(),
): String {
    val bronZone = parseZoneId(tijdzoneId)
    val actieveZone = bronZone ?: standaardZone
    val offset = actieveZone.rules.getOffset(Instant.ofEpochMilli(momentUtc))
    val offsetTekst = formatteerUtcOffset(offset)
    return when {
        bronZone == null -> "$offsetTekst (apparaat)"
        bronZone is ZoneOffset -> offsetTekst
        else -> "${bronZone.id} ($offsetTekst)"
    }
}

private fun formatteerUtcOffset(offset: ZoneOffset): String {
    val totaalSec = offset.totalSeconds
    if (totaalSec == 0) return "UTC"
    val teken = if (totaalSec < 0) "-" else "+"
    val absSec = abs(totaalSec)
    val uren = absSec / 3600
    val minuten = (absSec % 3600) / 60
    return if (minuten == 0) {
        "UTC$teken$uren"
    } else {
        "UTC$teken$uren:${minuten.toString().padStart(2, '0')}"
    }
}

fun formatteerCoordinaten(lat: Double?, lon: Double?): String? {
    val (geldigeLat, geldigeLon) = geldigeCoordinaten(lat, lon) ?: return null
    return "${formatteerGraden(geldigeLat)}, ${formatteerGraden(geldigeLon)}"
}

private fun formatteerGraden(waarde: Double): String {
    val geschaald = (waarde * 100_000.0).roundToLong()
    val teken = if (geschaald < 0L) "-" else ""
    val absWaarde = abs(geschaald)
    val geheel = absWaarde / 100_000L
    val breuk = (absWaarde % 100_000L).toString().padStart(5, '0')
    return "$teken$geheel.$breuk"
}

fun formatteerGrootteMb(grootteBytes: Long): String {
    val tienden = ((grootteBytes.coerceAtLeast(0L) * 10.0) / (1024.0 * 1024.0)).roundToLong()
    val geheel = tienden / 10L
    val rest = tienden % 10L
    return "$geheel,$rest MB"
}

/** "4,2 MB", en vanaf 1000 MB "2,1 GB". */
fun formatteerGrootte(bytes: Long): String =
    if (bytes < 1000L * 1024 * 1024) formatteerGrootteMb(bytes) else formatteerGrootteMb(bytes / 1024).replace("MB", "GB")

fun formatteerAfmetingen(breedte: Int, hoogte: Int): String? =
    if (breedte > 0 && hoogte > 0) "$breedte × $hoogte" else null

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InfoPaneel(
    item: MediaItem,
    onSluit: () -> Unit,
    onToonOpKaart: ((lat: Double, lon: Double) -> Unit)? = null,
) {
    val zone = item.opnameZone()
    val moment = item.effectiefMomentUtc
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

            InfoRij("Datum", formatteerDatumTijd(moment, zone))
            InfoRij("Tijdzone", formatteerTijdzone(moment, item.tijdzoneId, ZoneId.systemDefault()))
            InfoRij("Map", item.map.removePrefix("/storage/emulated/0/"))
            formatteerAfmetingen(item.breedte, item.hoogte)?.let {
                InfoRij("Afmetingen", it)
            }
            InfoRij("Grootte", formatteerGrootteMb(item.grootte))
            val duurMs = item.duurMs
            if (item.isVideo && duurMs != null && duurMs >= 0L) {
                InfoRij("Duur", formatteerDuur(duurMs))
            }
            if (formatteerCoordinaten(item.lat, item.lon) == null) {
                InfoRij("Locatie", if (item.metadataGelezen) "Zit niet in dit bestand" else "Wordt nog gelezen")
            }
            formatteerCoordinaten(item.lat, item.lon)?.let {
                InfoRij("Locatie", it)
                val coord = geldigeCoordinaten(item.lat, item.lon)
                if (coord != null && onToonOpKaart != null) {
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedButton(
                        onClick = {
                            onSluit()
                            onToonOpKaart(coord.first, coord.second)
                        },
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = LtcKleuren.accent),
                    ) {
                        Text("Toon op kaart")
                    }
                }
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
