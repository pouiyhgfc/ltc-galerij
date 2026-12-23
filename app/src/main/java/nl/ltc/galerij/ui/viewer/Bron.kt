package nl.ltc.galerij.ui.viewer

import android.net.Uri

sealed interface Bron {
    data object Alles : Bron
    data class Map(val pad: String) : Bron
    data class Lijst(val ids: List<Long>) : Bron

    /** het laatste zoekresultaat; te lang om in het adres te zetten */
    data object Zoek : Bron

    fun routeWaarde(): String = when (this) {
        Alles -> "alles"
        Zoek -> "zoek"
        is Map -> "map:${Uri.encode(pad)}"
        is Lijst -> "lijst:${ids.joinToString(",")}"
    }

    companion object {
        fun vanRoute(waarde: String?): Bron = when {
            waarde == null || waarde == "alles" -> Alles
            waarde == "zoek" -> Zoek
            waarde.startsWith("map:") -> Map(waarde.removePrefix("map:"))
            waarde.startsWith("lijst:") -> {
                val ids = waarde.removePrefix("lijst:")
                    .split(',')
                    .mapNotNull { it.trim().toLongOrNull() }
                if (ids.isEmpty()) Alles else Lijst(ids)
            }
            else -> Alles
        }
    }
}
