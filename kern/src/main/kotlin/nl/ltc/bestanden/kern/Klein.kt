package nl.ltc.bestanden.kern

import java.io.File
import java.io.IOException

/** Kleine wijzigingen die meteen klaar zijn. */
class Klein(private val opslagen: Opslagen) {
    /** Uitleg waarom deze naam hier niet kan, of null. */
    fun naamFout(map: File, naam: String): String? = NaamRegels.fout(naam, opslagen.van(map)?.isFat == true)

    fun maakMap(ouder: File, naam: String): File {
        naamFout(ouder, naam)?.let { throw IOException(it) }
        val map = File(ouder, naam)
        if (map.exists()) throw BestaatAlFout(map)
        if (!map.mkdir()) throw IOException("De map kan hier niet gemaakt worden")
        return map
    }

    fun hernoem(bestand: File, naam: String): File {
        val ouder = bestand.absoluteFile.parentFile
        naamFout(ouder, naam)?.let { throw IOException(it) }
        val doel = File(ouder, naam)
        if (naam != bestand.name) Hernoemer.hernoem(bestand, doel)
        return doel
    }
}
