package nl.ltc.galerij.ui.alles

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import nl.ltc.galerij.R
import nl.ltc.galerij.index.MediaItem
import nl.ltc.galerij.miniatuur.Miniatuur
import nl.ltc.galerij.ui.theme.LtcKleuren

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun MiniatuurCel(
    item: MediaItem,
    onClick: () -> Unit,
    gekozen: Boolean = false,
    onLangKlik: (() -> Unit)? = null,
) {
    val model = remember(item.id, item.isVideo, item.generatie) { Miniatuur(item) }
    val duurMs = item.duurMs
    val duurTekst = remember(item.isVideo, duurMs) {
        if (item.isVideo && duurMs != null && duurMs >= 0L) formatteerDuur(duurMs) else null
    }
    val klikModifier = if (onLangKlik != null) {
        Modifier
            .semantics { selected = gekozen }
            .combinedClickable(onClick = onClick, onLongClick = onLangKlik)
    } else {
        Modifier.clickable(onClick = onClick)
    }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(1f)
            .background(LtcKleuren.vlak2)
            .then(klikModifier),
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
        if (gekozen) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(LtcKleuren.vlak0.copy(alpha = 0.3f))
                    .border(3.dp, LtcKleuren.accent),
            )
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(6.dp)
                    .size(24.dp)
                    .background(LtcKleuren.accent, CircleShape),
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_vinkje),
                    contentDescription = null,
                    tint = LtcKleuren.vlak0,
                    modifier = Modifier.size(16.dp),
                )
            }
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
