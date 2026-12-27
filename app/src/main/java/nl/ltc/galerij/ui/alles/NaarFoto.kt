package nl.ltc.galerij.ui.alles

import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.runtime.snapshotFlow
import androidx.lifecycle.SavedStateHandle
import androidx.paging.compose.LazyPagingItems
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull

/** De foto die je in de viewer het laatst zag. Terug in het overzicht hoort die in beeld te staan. */
class Terugkeer(private val opslag: SavedStateHandle) {
    class Plek(val id: Long, val nummer: Int)

    fun onthoud(id: Long, nummer: Int) {
        opslag[SLEUTEL] = longArrayOf(id, nummer.toLong())
    }

    /** Eén keer: daarna scrolt de gebruiker weer zelf. */
    fun neem(): Plek? = opslag.remove<LongArray>(SLEUTEL)?.let { Plek(it[0], it[1].toInt()) }

    private companion object {
        const val SLEUTEL = "bekeken"
    }
}

/** Scrolt alleen als de foto op plek [index] niet al te zien is, en zet hem dan in het midden. */
suspend fun LazyGridState.toonPlek(index: Int) {
    snapshotFlow { layoutInfo.totalItemsCount }.first { it > index }
    val beeld = layoutInfo
    val cel = beeld.visibleItemsInfo.firstOrNull { it.index == index }
    if (cel != null && cel.offset.y + cel.size.height / 2 in 0..beeld.viewportEndOffset) return
    val celHoogte = beeld.viewportSize.width / FOTO_KOLOMMEN
    scrollToItem(index, -((beeld.viewportSize.height - celHoogte) / 2).coerceAtLeast(0))
}

/** Hetzelfde voor een lijst met maandkoppen die in stukken laadt. [eerder]: wat er in het raster boven de foto's staat. */
suspend fun LazyGridState.toonFoto(rijen: LazyPagingItems<TijdlijnRij>, doel: Terugkeer.Plek, eerder: Int = 0) {
    fun zoek() = rijen.itemSnapshotList.indexOfFirst { (it as? TijdlijnRij.Foto)?.item?.id == doel.id }
    var index = zoek()
    if (index < 0) {
        val geladen = rijen.itemSnapshotList
        // hij had hier moeten staan, dus hij is net verwijderd
        if (doel.nummer in geladen.placeholdersBefore until geladen.size - geladen.placeholdersAfter) return
        // ver doorgeveegd: ongeveer goed gaan staan, dan laadt dat stuk vanzelf
        scrollToItem(eerder + doel.nummer.coerceIn(0, (rijen.itemCount - 1).coerceAtLeast(0)))
        index = withTimeoutOrNull(2_000) { snapshotFlow { zoek() }.first { it >= 0 } } ?: return
    }
    toonPlek(eerder + index)
}
