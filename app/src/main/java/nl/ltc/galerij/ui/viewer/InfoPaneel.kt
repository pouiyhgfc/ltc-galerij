package nl.ltc.galerij.ui.viewer

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import nl.ltc.galerij.index.MediaItem
import nl.ltc.galerij.index.effectiefMomentUtc
import nl.ltc.galerij.tijd.Bestandsgegevens
import nl.ltc.galerij.tijd.MetadataLezer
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

/** Eén regel in Info. */
data class InfoRegel(val label: String, val waarde: String)

/**
 * De regels van Info. Wat in het bestand staat gaat voor; de index vult aan, bijvoorbeeld met wat de laptop doorgaf.
 * [gelezen]: is het bestand al geprobeerd? Is [bestand] dan nog null, dan was het niet te openen.
 */
fun infoRegels(
    item: MediaItem,
    bestand: Bestandsgegevens?,
    gelezen: Boolean,
    standaardZone: ZoneId = ZoneId.systemDefault(),
): List<InfoRegel> = buildList {
    val zoneId = item.tijdzoneId ?: bestand?.offset?.id
    val zone = parseZoneId(zoneId) ?: standaardZone
    val moment = when {
        bestand?.genomen != null -> bestand.genomen.atZone(zone).toInstant().toEpochMilli()
        else -> bestand?.videoMomentUtc ?: item.effectiefMomentUtc
    }
    // zonder opnametijd is dit alleen het moment waarop WhatsApp het bestand neerzette
    val alleenOpgeslagen = item.verborgen && bestand != null && !bestand.heeftDatum
    add(InfoRegel(if (alleenOpgeslagen) "Opgeslagen" else "Datum", formatteerDatumTijd(moment, zone)))
    add(InfoRegel("Tijdzone", formatteerTijdzone(moment, zoneId, standaardZone)))
    bestand?.camera?.let { add(InfoRegel("Camera", it)) }
    bestand?.lens?.let { add(InfoRegel("Lens", it)) }
    bestand?.instellingen?.let { add(InfoRegel("Instellingen", it)) }
    add(
        InfoRegel(
            "Locatie",
            formatteerCoordinaten(infoPlek(item, bestand)?.first, infoPlek(item, bestand)?.second) ?: when {
                !gelezen -> "Wordt gelezen"
                bestand == null -> "Bestand is niet te openen"
                bestand.plekLeeggemaakt && item.verborgen -> "Al weggehaald voordat je de foto kreeg"
                else -> "Zit niet in dit bestand"
            },
        ),
    )
    add(InfoRegel("Map", item.map.removePrefix("/storage/emulated/0/")))
    formatteerAfmetingen(item.breedte, item.hoogte)?.let { add(InfoRegel("Afmetingen", it)) }
    add(InfoRegel("Grootte", formatteerGrootteMb(item.grootte)))
    val duurMs = item.duurMs
    if (item.isVideo && duurMs != null && duurMs >= 0L) add(InfoRegel("Duur", formatteerDuur(duurMs)))
}

fun infoPlek(item: MediaItem, bestand: Bestandsgegevens?): Pair<Double, Double>? =
    bestand?.plek ?: geldigeCoordinaten(item.lat, item.lon)

/** Waarom er bij een foto uit WhatsApp niets te zien is; null als er wel iets in zit. */
fun uitlegZonderGegevens(item: MediaItem, bestand: Bestandsgegevens?): String? =
    if (bestand?.leeg == true && item.map.contains("whatsapp", ignoreCase = true)) {
        "In dit bestand zitten geen datum, camera of plek. WhatsApp haalt die weg bij een gewone foto. " +
<<<<<<< HEAD
            "Laat hem sturen als document, dan blijft alles erin."
=======
            "Bij sturen als document blijven ze er meestal in."
>>>>>>> feat/kalender
    } else {
        null
    }

private class Gelezen(val bestand: Bestandsgegevens?)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InfoPaneel(
    item: MediaItem,
    onSluit: () -> Unit,
    onToonOpKaart: ((lat: Double, lon: Double) -> Unit)? = null,
) {
    val context = LocalContext.current
    val gelezen by produceState<Gelezen?>(initialValue = null, item.id, item.generatie) {
        value = null
        value = withContext(Dispatchers.IO) { Gelezen(MetadataLezer(context).leesVoorInfo(item.id, item.isVideo, item.mime)) }
    }
    val bestand = gelezen?.bestand
    ModalBottomSheet(
        onDismissRequest = onSluit,
        containerColor = LtcKleuren.vlak2,
        contentColor = LtcKleuren.tekst,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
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

            infoRegels(item, bestand, gelezen != null).forEach { InfoRij(it.label, it.waarde) }
            uitlegZonderGegevens(item, bestand)?.let {
                Spacer(modifier = Modifier.height(8.dp))
                Text(text = it, style = MaterialTheme.typography.bodyMedium, color = LtcKleuren.neutraal)
            }
            val plek = infoPlek(item, bestand)
            if (plek != null && onToonOpKaart != null) {
                Spacer(modifier = Modifier.height(12.dp))
                OutlinedButton(
                    onClick = {
                        onSluit()
                        onToonOpKaart(plek.first, plek.second)
                    },
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = LtcKleuren.accent),
                ) {
                    Text("Toon op kaart")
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
