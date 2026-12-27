package nl.ltc.galerij.ui.kaart

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import nl.ltc.galerij.R
import nl.ltc.galerij.index.MediaItem
import nl.ltc.galerij.ui.alles.FOTO_RUIMTE
import nl.ltc.galerij.ui.alles.MiniatuurCel
import nl.ltc.galerij.ui.alles.Terugkeer
import nl.ltc.galerij.ui.alles.toonPlek
import nl.ltc.galerij.ui.mappen.formatteerAantal
import nl.ltc.galerij.ui.theme.LtcKleuren

/** Vlag van flag-icons (MIT, zie assets/MIT-flag-icons.txt). */
@Composable
internal fun Vlag(code: String, breedte: Dp, modifier: Modifier = Modifier) {
    val vorm = RoundedCornerShape(3.dp)
    AsyncImage(
        model = "file:///android_asset/vlaggen/${code.lowercase()}.webp",
        contentDescription = null,
        contentScale = ContentScale.Crop,
        modifier = modifier
            .size(width = breedte, height = breedte * 0.72f)
            .clip(vorm)
            .border(0.5.dp, LtcKleuren.tekst.copy(alpha = 0.25f), vorm),
    )
}

/** Alles en daarna elk land met foto's. [gekozen] is null als Alles gekozen is. */
@Composable
internal fun LandenRij(
    landen: List<LandGroep>,
    totaal: Int,
    alles: Boolean,
    gekozen: String?,
    onAlles: () -> Unit,
    onLand: (LandGroep) -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        contentPadding = PaddingValues(horizontal = 14.dp),
        modifier = modifier.fillMaxWidth(),
    ) {
        item(key = "alles") {
            LandKnop(naam = "Alles", aantal = totaal, code = null, gekozen = alles, onClick = onAlles)
        }
        items(items = landen, key = { it.code }) { land ->
            LandKnop(
                naam = land.naam,
                aantal = land.aantal,
                code = land.code,
                gekozen = land.code == gekozen,
                onClick = { onLand(land) },
            )
        }
    }
}

@Composable
private fun LandKnop(naam: String, aantal: Int, code: String?, gekozen: Boolean, onClick: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier
            .height(44.dp)
            .clip(CircleShape)
            .background(if (gekozen) LtcKleuren.accent else LtcKleuren.vlak1.copy(alpha = 0.94f))
            .border(1.dp, if (gekozen) LtcKleuren.accent else LtcKleuren.lijn, CircleShape)
            .selectable(selected = gekozen, role = Role.Tab, onClick = onClick)
            .padding(horizontal = 14.dp),
    ) {
        if (code != null) Vlag(code, 24.dp)
        Text(
            text = naam,
            style = MaterialTheme.typography.labelLarge,
            color = if (gekozen) LtcKleuren.vlak0 else LtcKleuren.tekst,
        )
        Text(
            text = formatteerAantal(aantal),
            style = MaterialTheme.typography.labelMedium,
            color = if (gekozen) LtcKleuren.vlak0 else LtcKleuren.neutraal,
        )
    }
}

/** De foto's van een aangetikte plek, onderin over de kaart. */
@Composable
internal fun GroepPaneel(
    groep: KaartGroep,
    terugkeer: Terugkeer,
    onSluit: () -> Unit,
    onOpen: (ids: List<Long>, id: Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val ids = remember(groep) { groep.items.map(MediaItem::id) }
    val gridState = rememberLazyGridState()
    LaunchedEffect(terugkeer) {
        terugkeer.neem()?.let { doel -> ids.indexOf(doel.id).takeIf { it >= 0 }?.let { gridState.toonPlek(it) } }
    }
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp))
            .background(LtcKleuren.vlak1)
            // tikken naast een foto mag niet door naar de kaart
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {},
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 18.dp, end = 6.dp, top = 10.dp, bottom = 10.dp),
        ) {
            if (groep.land != null) Vlag(groep.land, 32.dp)
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = groep.land?.let(::landNaam) ?: "Deze plek",
                    style = MaterialTheme.typography.titleMedium,
                    color = LtcKleuren.tekst,
                )
                Text(
                    text = "${formatteerGroepTitel(groep.items.size, groep.totaal)}, ${groep.periode}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = LtcKleuren.neutraal,
                )
            }
            IconButton(onClick = onSluit) {
                Icon(
                    painter = painterResource(R.drawable.ic_sluiten),
                    contentDescription = "Sluiten",
                    tint = LtcKleuren.tekst,
                )
            }
        }
        LazyVerticalGrid(
            columns = GridCells.Fixed(4),
            state = gridState,
            horizontalArrangement = Arrangement.spacedBy(FOTO_RUIMTE),
            verticalArrangement = Arrangement.spacedBy(FOTO_RUIMTE),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 300.dp),
        ) {
            items(items = groep.items, key = { it.id }) { item ->
                MiniatuurCel(item = item, onClick = { onOpen(ids, item.id) })
            }
        }
    }
}
