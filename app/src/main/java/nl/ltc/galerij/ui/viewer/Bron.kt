package nl.ltc.galerij.ui.viewer

import android.net.Uri

sealed interface Bron {
    data object Alles : Bron
    data class Map(val pad: String) : Bron

    fun routeWaarde(): String = when (this) {
        Alles -> "alles"
        is Map -> "map:${Uri.encode(pad)}"
    }

    companion object {
        fun vanRoute(waarde: String?): Bron = when {
            waarde == null || waarde == "alles" -> Alles
            waarde.startsWith("map:") -> Map(waarde.removePrefix("map:"))
            else -> Alles
        }
    }
}
