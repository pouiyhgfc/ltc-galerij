package nl.ltc.galerij.tijd

import java.nio.ByteBuffer
import java.nio.channels.SeekableByteChannel

/**
 * De plek in een mp4 of mov. Android zelf leest alleen het `©xyz`-blok dat telefooncamera's schrijven. Snapchat zet de
 * plek in een `loci`-blok en ExifTool (LTC-app op de laptop) en iPhones in `location.ISO6709`: die leest dit erbij.
 * Alleen lezen, en alleen de kleine blokken met gegevens; het beeld zelf wordt overgeslagen.
 */
fun leesVideoPlek(bron: SeekableByteChannel): Pair<Double, Double>? {
    val moov = bron.dozen(0, bron.size()).firstOrNull { it.soort == "moov" } ?: return null
    for (doos in bron.dozen(moov.van, moov.tot)) {
        val plek = when (doos.soort) {
            "meta" -> plekUitSleutels(bron.inhoud(doos))
            "udta" -> bron.dozen(doos.van, doos.tot).firstNotNullOfOrNull { deel ->
                when (deel.soort) {
                    "\u00A9xyz" -> plekUitTekst(bron.inhoud(deel))
                    "loci" -> plekUitLoci(bron.inhoud(deel))
                    "meta" -> plekUitSleutels(bron.inhoud(deel))
                    else -> null
                }
            }
            else -> null
        }
        if (plek != null) return plek
    }
    return null
}

private class Doos(val soort: String, val van: Long, val tot: Long)

private const val GROOTSTE_DOOS = 256 * 1024L
private val PLEK_IN_TEKST = Regex("""([+-]\d{1,2}(?:\.\d+)?)([+-]\d{1,3}(?:\.\d+)?)""")

/** De blokken achter elkaar tussen [van] en [tot]; stopt zodra een lengte niet kan kloppen. */
private fun SeekableByteChannel.dozen(van: Long, tot: Long): Sequence<Doos> = sequence {
    var plaats = van
    while (plaats + 8 <= tot) {
        val kop = lees(plaats, 8) ?: break
        var lengte = kop.int.toLong() and 0xFFFFFFFFL
        val soort = ByteArray(4).also { kop.get(it) }.toString(Charsets.ISO_8859_1)
        var begin = plaats + 8
        if (lengte == 1L) {
            lengte = lees(begin, 8)?.long ?: break
            begin += 8
        } else if (lengte == 0L) {
            lengte = tot - plaats
        }
        val eind = plaats + lengte
        if (eind < begin || eind > tot) break
        yield(Doos(soort, begin, eind))
        plaats = eind
    }
}

private fun SeekableByteChannel.lees(plaats: Long, aantal: Int): ByteBuffer? {
    val buffer = ByteBuffer.allocate(aantal)
    position(plaats)
    while (buffer.hasRemaining()) if (read(buffer) < 0) return null
    buffer.flip()
    return buffer
}

private fun SeekableByteChannel.inhoud(doos: Doos): ByteArray =
    lees(doos.van, minOf(doos.tot - doos.van, GROOTSTE_DOOS).toInt())?.array() ?: ByteArray(0)

private fun plekUitTekst(inhoud: ByteArray, vanaf: Int = 0): Pair<Double, Double>? {
    val gevonden = PLEK_IN_TEKST.find(inhoud.toString(Charsets.ISO_8859_1), vanaf) ?: return null
    return geldigeCoordinaten(gevonden.groupValues[1].toDoubleOrNull(), gevonden.groupValues[2].toDoubleOrNull())
}

/** Eerst een lijst met namen, daarna `ilst` met de waarden. */
private fun plekUitSleutels(inhoud: ByteArray): Pair<Double, Double>? {
    val tekst = inhoud.toString(Charsets.ISO_8859_1)
    if ("location.ISO6709" !in tekst) return null
    return plekUitTekst(inhoud, tekst.indexOf("ilst").coerceAtLeast(0))
}

/** 3GPP TS 26.244: versie (4), taal (2), naam (tot nul), rol (1), dan lengte- en breedtegraad als 16.16. */
private fun plekUitLoci(inhoud: ByteArray): Pair<Double, Double>? {
    var i = 6
    if (inhoud.size < i + 2) return null
    val merk = (inhoud[i].toInt() and 0xFF shl 8) or (inhoud[i + 1].toInt() and 0xFF)
    if (merk == 0xFEFF || merk == 0xFFFE) {
        i += 2
        while (i + 1 < inhoud.size && (inhoud[i].toInt() != 0 || inhoud[i + 1].toInt() != 0)) i += 2
        i += 2
    } else {
        while (i < inhoud.size && inhoud[i].toInt() != 0) i++
        i++
    }
    i++ // rol
    if (i + 8 > inhoud.size) return null
    val getallen = ByteBuffer.wrap(inhoud, i, 8)
    val lon = getallen.int / 65536.0
    val lat = getallen.int / 65536.0
    return geldigeCoordinaten(lat, lon)
}
