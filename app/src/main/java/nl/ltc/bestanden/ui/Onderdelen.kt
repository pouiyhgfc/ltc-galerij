package nl.ltc.bestanden.ui

import android.text.format.DateUtils
import android.text.format.Formatter
import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import nl.ltc.bestanden.Miniatuur
import nl.ltc.bestanden.R
import nl.ltc.bestanden.openen.BestandSoort
import nl.ltc.bestanden.openen.soortVan
import nl.ltc.bestanden.ui.theme.LtcKleuren

/** De bovenste rij van elk scherm, altijd even hoog. */
@Composable
fun Kop(titel: String, onTerug: (() -> Unit)? = null, knoppen: @Composable RowScope.() -> Unit = {}) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .heightIn(min = 64.dp)
            .padding(start = if (onTerug == null) 18.dp else 6.dp, end = 6.dp),
    ) {
        if (onTerug != null) Knop(R.drawable.ic_terug, "Terug", onTerug)
        Text(
            text = titel,
            style = if (onTerug == null) MaterialTheme.typography.headlineMedium else MaterialTheme.typography.headlineSmall,
            color = LtcKleuren.tekst,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        knoppen()
    }
}

@Composable
fun Knop(@DrawableRes icoon: Int, naam: String, onClick: () -> Unit, kleur: Color = LtcKleuren.tekst) {
    IconButton(onClick = onClick) { Icon(painterResource(icoon), naam, tint = kleur) }
}

/** Een heel scherm over de tabs heen. */
@Composable
fun VolScherm(titel: String, onTerug: () -> Unit, knoppen: @Composable RowScope.() -> Unit = {}, inhoud: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxSize().background(LtcKleuren.vlak0).navigationBarsPadding()) {
        Kop(titel, onTerug, knoppen)
        inhoud()
    }
}

@Composable
fun HoofdKnop(tekst: String, onClick: () -> Unit, modifier: Modifier = Modifier, aan: Boolean = true) {
    Button(
        onClick = onClick,
        enabled = aan,
        shape = CircleShape,
        contentPadding = PaddingValues(horizontal = 22.dp, vertical = 13.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = LtcKleuren.accent,
            contentColor = LtcKleuren.vlak0,
            disabledContainerColor = LtcKleuren.vlak3,
            disabledContentColor = LtcKleuren.neutraal,
        ),
        modifier = modifier,
    ) { Text(tekst, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis) }
}

@Composable
fun StilleKnop(tekst: String, onClick: () -> Unit, modifier: Modifier = Modifier, aan: Boolean = true) {
    Button(
        onClick = onClick,
        enabled = aan,
        shape = CircleShape,
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 13.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = LtcKleuren.vlak3,
            contentColor = LtcKleuren.tekst,
            disabledContainerColor = LtcKleuren.vlak2,
            disabledContentColor = LtcKleuren.neutraal,
        ),
        modifier = modifier,
    ) { Text(tekst, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis) }
}

/** Keuze uit een paar korte opties naast elkaar. */
@Composable
fun <T> Keuzes(opties: List<Pair<T, String>>, gekozen: T?, onKies: (T) -> Unit, modifier: Modifier = Modifier) {
    Row(modifier.clip(RoundedCornerShape(14.dp)).background(LtcKleuren.vlak2).padding(3.dp)) {
        for ((waarde, naam) in opties) {
            val aan = waarde == gekozen
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(11.dp))
                    .background(if (aan) LtcKleuren.vlak4 else Color.Transparent)
                    .clickable { onKies(waarde) }
                    .heightIn(min = 42.dp)
                    .padding(horizontal = 6.dp),
            ) {
                Text(
                    naam,
                    style = MaterialTheme.typography.labelLarge,
                    color = if (aan) LtcKleuren.accent else LtcKleuren.neutraal,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
fun Vinkje(aan: Boolean, modifier: Modifier = Modifier) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(24.dp)
            .then(if (aan) Modifier.background(LtcKleuren.accent, CircleShape) else Modifier.border(1.8.dp, LtcKleuren.lijn, CircleShape)),
    ) {
        if (aan) Icon(painterResource(R.drawable.ic_vink), null, tint = LtcKleuren.vlak0, modifier = Modifier.size(20.dp))
    }
}

/** Het plaatje voor een bestand: de foto zelf, of een icoon voor de soort. */
@Composable
fun BestandPlaatje(pad: String, naam: String, gewijzigd: Long, grootte: Long) {
    val soort = soortVan(naam)
    Box(contentAlignment = Alignment.Center, modifier = Modifier.size(38.dp)) {
        Icon(
            painterResource(
                when (soort) {
                    BestandSoort.BEELD -> R.drawable.ic_beeld
                    BestandSoort.FILM -> R.drawable.ic_film
                    BestandSoort.MUZIEK -> R.drawable.ic_muziek
                    BestandSoort.DOCUMENT -> R.drawable.ic_document
                    BestandSoort.ZIP -> R.drawable.ic_zip
                    BestandSoort.APP -> R.drawable.ic_app
                    BestandSoort.OVERIG -> R.drawable.ic_bestand
                },
            ),
            null,
            tint = LtcKleuren.neutraal,
            modifier = Modifier.size(25.dp),
        )
        if (soort == BestandSoort.BEELD || soort == BestandSoort.FILM) {
            AsyncImage(
                model = remember(pad, gewijzigd, grootte) { Miniatuur(pad, gewijzigd, grootte, soort == BestandSoort.FILM) },
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.size(38.dp).clip(RoundedCornerShape(7.dp)),
            )
        }
    }
}

@Composable
fun Uitleg(tekst: String, modifier: Modifier = Modifier) {
    Text(tekst, style = MaterialTheme.typography.bodyMedium, color = LtcKleuren.neutraal, modifier = modifier)
}

@Composable
fun grootteTekst(bytes: Long): String {
    val context = LocalContext.current
    return remember(bytes) { Formatter.formatShortFileSize(context, bytes) }
}

@Composable
fun datumTekst(moment: Long): String {
    val context = LocalContext.current
    return remember(moment) {
        DateUtils.formatDateTime(context, moment, DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_ABBREV_MONTH or DateUtils.FORMAT_SHOW_YEAR)
    }
}

fun naamVan(pad: String): String = if (pad == HOOFDMAP) "Telefoon" else pad.substringAfterLast('/')

/** Telefoon › Download › reis */
fun leesbaarPad(pad: String): String =
    if (pad == HOOFDMAP || pad.startsWith("$HOOFDMAP/")) "Telefoon" + pad.removePrefix(HOOFDMAP).replace("/", " › ") else pad.removePrefix("/storage/").replace("/", " › ")

val HOOFDMAP: String = android.os.Environment.getExternalStorageDirectory().path

fun aantalTekst(n: Int) = if (n == 1) "1 item" else "$n items"
