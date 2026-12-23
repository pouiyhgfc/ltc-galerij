package nl.ltc.galerij.ui.alles

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import nl.ltc.galerij.index.MediaItem
import nl.ltc.galerij.miniatuur.Miniatuur
import nl.ltc.galerij.ui.theme.LtcKleuren

@Composable
fun MiniatuurCel(item: MediaItem, onClick: () -> Unit) {
    val model = remember(item.id, item.isVideo, item.generatie) { Miniatuur(item) }
    val duurMs = item.duurMs
    val duurTekst = remember(item.isVideo, duurMs) {
        if (item.isVideo && duurMs != null && duurMs >= 0L) formatteerDuur(duurMs) else null
    }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(1f)
            .background(LtcKleuren.vlak2)
            .clickable(onClick = onClick),
    ) {
        AsyncImage(
            model = model,
            contentDescription = item.naam,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )
        if (duurTekst != null) {
            Text(
                text = duurTekst,
                style = MaterialTheme.typography.labelSmall,
                color = LtcKleuren.tekst,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(6.dp)
                    .background(
                        color = LtcKleuren.vlak0.copy(alpha = 0.72f),
                        shape = RoundedCornerShape(9.dp),
                    )
                    .padding(horizontal = 6.dp, vertical = 2.dp),
            )
        }
    }
}

internal fun formatteerDuur(duurMs: Long): String {
    val totaalSeconden = (duurMs / 1000L).coerceAtLeast(0L)
    val uren = totaalSeconden / 3600L
    val minuten = (totaalSeconden % 3600L) / 60L
    val seconden = totaalSeconden % 60L
    val secTekst = seconden.toString().padStart(2, '0')
    return if (uren > 0L) {
        val minTekst = minuten.toString().padStart(2, '0')
        "$uren:$minTekst:$secTekst"
    } else {
        "$minuten:$secTekst"
    }
}
