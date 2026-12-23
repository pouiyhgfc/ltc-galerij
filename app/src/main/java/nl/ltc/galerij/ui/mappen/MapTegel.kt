package nl.ltc.galerij.ui.mappen

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import nl.ltc.galerij.index.MapInfo
import nl.ltc.galerij.miniatuur.Miniatuur
import nl.ltc.galerij.ui.theme.LtcKleuren
import java.text.NumberFormat
import java.util.Locale

private val TEGEL_VORM = RoundedCornerShape(14.dp)
private val NEDERLANDS = Locale.forLanguageTag("nl-NL")

fun formatteerAantal(aantal: Int): String = NumberFormat.getIntegerInstance(NEDERLANDS).format(aantal)

/** Namen die vaker voorkomen; daar moet de bovenliggende map bij staan. */
fun dubbeleNamen(mappen: List<MapInfo>): Set<String> =
    mappen.groupingBy { it.naam }.eachCount().filterValues { it > 1 }.keys

/** "1.204", of "412, in 2026" als er meer mappen met deze naam zijn. */
fun mapOnderregel(map: MapInfo, dubbel: Set<String>): String {
    val aantal = formatteerAantal(map.aantal)
    if (map.naam !in dubbel) return aantal
    return "$aantal, in ${map.pad.substringBeforeLast('/').substringAfterLast('/')}"
}

/** Een map als tegel: omslag met de naam en het aantal eronder. */
@Composable
fun MapTegel(
    omslag: Miniatuur,
    naam: String,
    onderregel: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    klein: Boolean = false,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(TEGEL_VORM)
            .clickable(onClick = onClick),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1.15f)
                .clip(TEGEL_VORM)
                .background(LtcKleuren.vlak2),
        ) {
            AsyncImage(
                model = omslag,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
        Text(
            text = naam,
            style = if (klein) MaterialTheme.typography.titleSmall else MaterialTheme.typography.titleMedium,
            color = LtcKleuren.tekst,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(start = 2.dp, end = 2.dp, top = 8.dp),
        )
        Text(
            text = onderregel,
            style = if (klein) MaterialTheme.typography.bodySmall else MaterialTheme.typography.bodyMedium,
            color = LtcKleuren.neutraal,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(start = 2.dp, end = 2.dp, bottom = 4.dp),
        )
    }
}
