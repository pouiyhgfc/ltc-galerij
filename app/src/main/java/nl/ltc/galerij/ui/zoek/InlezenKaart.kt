package nl.ltc.galerij.ui.zoek

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import nl.ltc.galerij.ui.mappen.formatteerAantal
import nl.ltc.galerij.ui.theme.LtcKleuren
import nl.ltc.galerij.zoek.ZoekVoortgang
import kotlin.math.roundToInt

/** Hoe ver het inlezen voor het zoeken is, groot in beeld. */
@Composable
fun InlezenKaart(voortgang: ZoekVoortgang, uitleg: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(LtcKleuren.vlak2)
            .padding(18.dp),
    ) {
        Text(
            text = when {
                voortgang.klaar -> "Alles is ingelezen"
                voortgang.bezig -> "Bezig met inlezen"
                else -> "Inlezen voor zoeken"
            },
            style = MaterialTheme.typography.titleMedium,
            color = LtcKleuren.tekst,
        )
        if (voortgang.klaar) {
            Regel("Je kunt zoeken in alle ${formatteerAantal(voortgang.totaal)} foto's en video's.")
            return@Column
        }
        if (voortgang.totaal == 0) {
            Regel("Begint zo.")
            return@Column
        }
        Stap("Foto's bekijken", voortgang.bekeken, voortgang.totaal)
        Stap("Tekst lezen", voortgang.gelezen, voortgang.totaal)
        restTekst(voortgang)?.let { Regel(it) }
        Regel(uitleg)
    }
}

@Composable
private fun Regel(tekst: String) {
    Text(
        text = tekst,
        style = MaterialTheme.typography.bodyMedium,
        color = LtcKleuren.neutraal,
        modifier = Modifier.padding(top = 10.dp),
    )
}

@Composable
private fun Stap(naam: String, gedaan: Int, totaal: Int) {
    Spacer(modifier = Modifier.height(14.dp))
    Row(modifier = Modifier.fillMaxWidth()) {
        Text(text = naam, style = MaterialTheme.typography.bodyLarge, color = LtcKleuren.tekst, modifier = Modifier.weight(1f))
        Text(
            text = "${formatteerAantal(gedaan)} van ${formatteerAantal(totaal)}",
            style = MaterialTheme.typography.bodyMedium,
            color = LtcKleuren.neutraal,
        )
    }
    LinearProgressIndicator(
        progress = { gedaan / totaal.toFloat() },
        color = LtcKleuren.accent,
        trackColor = LtcKleuren.lijn,
        modifier = Modifier
            .padding(top = 6.dp)
            .fillMaxWidth()
            .height(6.dp),
    )
}

/** "Nog ongeveer 40 minuten voor het bekijken", of null als het tempo nog niet bekend is. */
internal fun restTekst(v: ZoekVoortgang): String? {
    val perStuk = v.msPerStuk ?: return null
    val bekijken = v.bekeken < v.totaal
    val nog = v.totaal - if (bekijken) v.bekeken else v.gelezen
    val minuten = (nog * perStuk / 60_000).roundToInt()
    val tijd = when {
        minuten < 2 -> "een paar minuten"
        minuten < 90 -> "$minuten minuten"
        else -> "${(minuten / 60f).roundToInt()} uur"
    }
    return "Nog ongeveer $tijd voor ${if (bekijken) "het bekijken, daarna de rest van de tekst" else "de tekst"}."
}
