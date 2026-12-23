package nl.ltc.galerij.index

import nl.ltc.galerij.regels.Verbergregel

/** Ruwe regel uit MediaStore, nog niet omgezet. */
data class Rij(
    val id: Long,
    val relativePath: String,
    val displayName: String,
    val mime: String,
    val dateTakenMs: Long?,
    val dateModifiedS: Long,
    val size: Long,
    val width: Int,
    val height: Int,
    val durationMs: Long?,
    val generation: Long,
)

const val HOOFDVOLUME = "/storage/emulated/0"

fun Rij.naarItem(volume: String = HOOFDVOLUME): MediaItem {
    val deel = relativePath.trim('/')
    val map = if (deel.isEmpty()) volume else "$volume/$deel"
    return MediaItem(
        id = id,
        map = map,
        naam = displayName,
        mime = mime,
        isVideo = mime.startsWith("video/"),
        // DATE_TAKEN ontbreekt vaak bij WhatsApp/LINE (null of 0): val terug op DATE_MODIFIED
        momentUtc = dateTakenMs?.takeIf { it > 0 } ?: (dateModifiedS * 1000),
        grootte = size,
        breedte = width,
        hoogte = height,
        duurMs = durationMs,
        generatie = generation,
        verborgen = Verbergregel.isVerborgen(map),
    )
}

/** Eén [MapInfo] per exact mappad; schrijfwijzen (Japan/japan) blijven apart. */
fun aggregeerMappen(items: List<MediaItem>): List<MapInfo> =
    items.groupBy { it.map }.map { (pad, inMap) ->
        val nieuwste = inMap.maxWith(compareBy<MediaItem>({ it.momentUtc }, { it.id }))
        MapInfo(
            pad = pad,
            naam = pad.substringAfterLast('/'),
            aantal = inMap.size,
            nieuwsteUtc = nieuwste.momentUtc,
            omslagId = nieuwste.id,
            omslagIsVideo = nieuwste.isVideo,
            omslagGeneratie = nieuwste.generatie,
        )
    }
