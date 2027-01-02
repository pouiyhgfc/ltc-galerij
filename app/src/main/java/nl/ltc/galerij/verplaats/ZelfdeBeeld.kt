package nl.ltc.galerij.verplaats

import nl.ltc.galerij.index.MediaItem
import nl.ltc.galerij.regels.Verbergregel
import java.io.InputStream
import java.security.MessageDigest
import java.util.Locale
import kotlin.math.abs

/** Hooguit zoveel bytes verschil tussen origineel en kopie in Fotobibliotheek voor JPEG-vergelijking. */
const val MAX_GROOTTE_VERSCHIL = 70_000L

private const val BLOK_GROOTTE = 64 * 1024
private val KOPIE_ACHTERVOEGSEL = Regex("""( \(\d+\))+$""")

fun isInBibliotheek(mapPad: String, bibliotheek: String = Verbergregel.BIBLIOTHEEK): Boolean =
    mapPad.equals(bibliotheek, ignoreCase = true) ||
        mapPad.startsWith("$bibliotheek/", ignoreCase = true)

/** Naam zonder achtervoegsels als " (1)" voor de extensie, in kleine letters. */
fun genormaliseerdeNaam(naam: String): String {
    val punt = naam.lastIndexOf('.')
    val stam: String
    val ext: String
    if (punt > 0) {
        stam = naam.substring(0, punt)
        ext = naam.substring(punt)
    } else {
        stam = naam
        ext = ""
    }
    val schoneStam = KOPIE_ACHTERVOEGSEL.replace(stam, "")
    return "$schoneStam$ext".lowercase(Locale.ROOT)
}

fun isJpeg(item: MediaItem): Boolean =
    !item.isVideo && (
        item.mime.equals("image/jpeg", ignoreCase = true) ||
            item.mime.equals("image/jpg", ignoreCase = true) ||
            item.naam.endsWith(".jpg", ignoreCase = true) ||
            item.naam.endsWith(".jpeg", ignoreCase = true)
        )

/** Zeeft kandidaten uit Fotobibliotheek op naam en grootte (voor JPEG hooguit [MAX_GROOTTE_VERSCHIL] verschil). */
fun zeefKandidaten(bron: MediaItem, bibliotheekItems: List<MediaItem>): List<MediaItem> {
    if (bron.grootte <= 0L) return emptyList()
    val bronNaam = genormaliseerdeNaam(bron.naam)
    val bronIsJpeg = isJpeg(bron)
    return bibliotheekItems.filter { kandidaat ->
        kandidaat.id != bron.id &&
            kandidaat.grootte > 0L &&
            kandidaat.isVideo == bron.isVideo &&
            isJpeg(kandidaat) == bronIsJpeg &&
            genormaliseerdeNaam(kandidaat.naam) == bronNaam &&
            if (bronIsJpeg) {
                abs(kandidaat.grootte - bron.grootte) <= MAX_GROOTTE_VERSCHIL
            } else {
                kandidaat.grootte == bron.grootte
            }
    }
}

/**
 * SHA-256 vanaf het eerste echte SOS-blok (FF DA) tot het eind van het JPEG-bestand.
 * Loopt JPEG-blokken af via hun lengte zodat FF DA in het EXIF-voorbeeld wordt overgeslagen.
 * Geeft null bij leesfout, geen JPEG, ontbrekend SOS-blok of afgekapt bestand.
 */
fun jpegBeeldHash(bron: InputStream): String? {
    if (leesByte(bron) != 0xFF || leesByte(bron) != 0xD8) return null
    while (true) {
        if (leesByte(bron) != 0xFF) return null
        var marker = leesByte(bron)
        while (marker == 0xFF) {
            marker = leesByte(bron)
        }
        if (marker < 0 || marker == 0x00 || marker == 0xD8 || marker == 0xD9) return null
        // Standalone markers zonder lengteveld
        if (marker == 0x01 || marker in 0xD0..0xD7) continue

        val lenHoog = leesByte(bron)
        val lenLaag = leesByte(bron)
        if (lenHoog < 0 || lenLaag < 0) return null
        val lengte = (lenHoog shl 8) or lenLaag
        if (lengte < 2) return null

        if (marker == 0xDA) {
            val digest = MessageDigest.getInstance("SHA-256")
            digest.update(byteArrayOf(0xFF.toByte(), 0xDA.toByte(), lenHoog.toByte(), lenLaag.toByte()))
            val restKop = lengte - 2
            if (!leesExactNaarDigest(bron, restKop, digest)) return null

            val buffer = ByteArray(BLOK_GROOTTE)
            var vorigeWasFf = false
            var heeftEoi = false
            while (true) {
                val gelezen = bron.read(buffer)
                if (gelezen < 0) break
                if (gelezen == 0) continue
                digest.update(buffer, 0, gelezen)
                if (!heeftEoi) {
                    var i = 0
                    if (vorigeWasFf && (buffer[0].toInt() and 0xFF) == 0xD9) {
                        heeftEoi = true
                    }
                    while (!heeftEoi && i < gelezen - 1) {
                        if ((buffer[i].toInt() and 0xFF) == 0xFF &&
                            (buffer[i + 1].toInt() and 0xFF) == 0xD9
                        ) {
                            heeftEoi = true
                        }
                        i++
                    }
                    vorigeWasFf = (buffer[gelezen - 1].toInt() and 0xFF) == 0xFF
                }
            }
            if (!heeftEoi) return null
            return digest.digest().toHex()
        }

        if (!slaOverExact(bron, lengte - 2)) return null
    }
}

/** SHA-256 over het hele bestand; geeft null als het bestand leeg is. */
fun bestandHash(bron: InputStream): String? {
    val digest = MessageDigest.getInstance("SHA-256")
    val buffer = ByteArray(BLOK_GROOTTE)
    var totaal = 0L
    while (true) {
        val gelezen = bron.read(buffer)
        if (gelezen < 0) break
        if (gelezen == 0) continue
        digest.update(buffer, 0, gelezen)
        totaal += gelezen
    }
    if (totaal == 0L) return null
    return digest.digest().toHex()
}

/**
 * Kiest alleen een exemplaar uit [kandidaten] als precies één kandidaat dezelfde hash heeft
 * en geen enkele hash-lezing mislukte.
 */
fun kiesExemplaar(
    bron: MediaItem,
    kandidaten: List<MediaItem>,
    leesHash: (MediaItem) -> String?,
): MediaItem? {
    if (kandidaten.isEmpty()) return null
    val bronHash = leesHash(bron) ?: return null
    var twijfel = false
    val treffers = ArrayList<MediaItem>()
    for (kandidaat in kandidaten) {
        val hash = leesHash(kandidaat)
        if (hash == null) {
            twijfel = true
        } else if (hash == bronHash) {
            treffers += kandidaat
        }
    }
    return if (!twijfel && treffers.size == 1) treffers.single() else null
}

private fun leesByte(bron: InputStream): Int = bron.read()

private fun slaOverExact(bron: InputStream, aantal: Int): Boolean {
    if (aantal <= 0) return true
    val buffer = ByteArray(minOf(aantal, BLOK_GROOTTE))
    var over = aantal
    while (over > 0) {
        val gelezen = bron.read(buffer, 0, minOf(over, buffer.size))
        if (gelezen < 0) return false
        over -= gelezen
    }
    return true
}

private fun leesExactNaarDigest(bron: InputStream, aantal: Int, digest: MessageDigest): Boolean {
    if (aantal <= 0) return true
    val buffer = ByteArray(minOf(aantal, BLOK_GROOTTE))
    var over = aantal
    while (over > 0) {
        val gelezen = bron.read(buffer, 0, minOf(over, buffer.size))
        if (gelezen < 0) return false
        digest.update(buffer, 0, gelezen)
        over -= gelezen
    }
    return true
}

private fun ByteArray.toHex(): String = joinToString("") { "%02x".format(it) }
