package nl.ltc.galerij.laptop

import nl.ltc.galerij.index.HOOFDVOLUME
import nl.ltc.galerij.tijd.RuweMetadata
import java.io.BufferedReader

/** Wat de laptop van één foto of video weet. */
data class LijstRegel(
    val grootte: Long,
    /** foto: zoals in EXIF ("2026:12:18 14:30:00"); video: UTC of met tijdzone ("2026-12-18T06:30:00Z") */
    val datum: String?,
    val lat: Double?,
    val lon: Double?,
) {
    fun alsMetadata(isVideo: Boolean) = RuweMetadata(
        exifDatumOrigineel = datum.takeUnless { isVideo },
        videoDatum = datum.takeIf { isVideo },
        lat = lat,
        lon = lon,
    )
}

/**
 * De lijst die de LTC-app op de laptop na een export stuurt: alles wat in de Fotobibliotheek op de telefoon hoort te staan.
 * Per regel, met tabs ertussen: pad binnen [map], grootte, datum, breedtegraad, lengtegraad.
 */
class LaptopLijst(
    /** moment waarop de laptop hem maakte, bv. 2026-12-30T09:15:00 */
    val gemaakt: String,
    /** absoluut pad op de telefoon, zonder slash aan het eind */
    val map: String,
    val regels: Map<String, LijstRegel>,
) {
    /** Wat de laptop van dit bestand weet; null als het er niet in staat of een andere versie is. */
    fun zoek(mapPad: String, naam: String, grootte: Long): LijstRegel? {
        if (mapPad != map && !mapPad.startsWith("$map/")) return null
        return regels["$mapPad/$naam".substring(map.length + 1)]?.takeIf { it.grootte == grootte }
    }

    companion object {
        const val KOP = "LTC1"
        const val EIND = "EINDE"

        /** null als er iets niet klopt: een halve lijst (kabel eruit) telt nooit mee. */
        fun lees(bron: BufferedReader): LaptopLijst? {
            val kop = bron.readLine()?.split('\t') ?: return null
            if (kop.size < 4 || kop[0] != KOP) return null
            val aantal = kop[2].toIntOrNull() ?: return null
            val regels = HashMap<String, LijstRegel>(aantal * 2)
            while (true) {
                val regel = bron.readLine() ?: return null
                if (regel == EIND) break
                val deel = regel.split('\t')
                if (deel.size < 5) return null
                regels[deel[0]] = LijstRegel(
                    grootte = deel[1].toLongOrNull() ?: return null,
                    datum = deel[2].ifEmpty { null },
                    lat = deel[3].toDoubleOrNull(),
                    lon = deel[4].toDoubleOrNull(),
                )
            }
            if (regels.size != aantal) return null
            return LaptopLijst(kop[1], "$HOOFDVOLUME/${kop[3].trim('/')}", regels)
        }
    }
}

/** Wat de app zelf las gaat voor; de laptop vult aan wat er ontbreekt. */
fun vulAan(zelf: RuweMetadata?, laptop: RuweMetadata?): RuweMetadata? {
    if (zelf == null || laptop == null) return zelf ?: laptop
    val plekVanLaptop = zelf.lat == null || zelf.lon == null
    return zelf.copy(
        exifDatumOrigineel = zelf.exifDatumOrigineel ?: laptop.exifDatumOrigineel,
        videoDatum = zelf.videoDatum ?: laptop.videoDatum,
        lat = if (plekVanLaptop) laptop.lat else zelf.lat,
        lon = if (plekVanLaptop) laptop.lon else zelf.lon,
    )
}

/** Hoe de telefoon ervoor staat volgens de lijst van de laptop. */
data class LaptopStand(
    val gemaakt: String,
    val verwacht: Int,
    /** staan wel in de lijst, maar (nog) niet in de app */
    val ontbreekt: List<String>,
    val plekVerwacht: Int,
    val plekGevonden: Int,
) {
    val klopt: Boolean get() = ontbreekt.isEmpty() && plekGevonden >= plekVerwacht
}

/** [inIndex]: absoluut pad naar (grootte, heeft een plek) van alles in de map van de lijst. */
fun vergelijk(lijst: LaptopLijst, inIndex: Map<String, Pair<Long, Boolean>>): LaptopStand {
    val ontbreekt = ArrayList<String>()
    var plekVerwacht = 0
    var plekGevonden = 0
    for ((pad, regel) in lijst.regels) {
        val gevonden = inIndex["${lijst.map}/$pad"]
        if (gevonden == null || gevonden.first != regel.grootte) ontbreekt += "${lijst.map}/$pad"
        if (regel.lat != null) {
            plekVerwacht++
            if (gevonden?.second == true) plekGevonden++
        }
    }
    return LaptopStand(lijst.gemaakt, lijst.regels.size, ontbreekt.sorted(), plekVerwacht, plekGevonden)
}
