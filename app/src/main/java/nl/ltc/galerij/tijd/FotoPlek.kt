package nl.ltc.galerij.tijd

import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.channels.SeekableByteChannel

/**
 * De plek in een JPEG, ook als de EXIF een klein foutje heeft. Sommige programma's (zoals piexif, waarmee veel Snapchat-foto's
 * hun datum en plek kregen) vergeten de vier bytes achter een lijst. ExifInterface van Android stopt dan vóór de plek.
 * Dit gaat rechtstreeks naar de plek en kijkt niet naar die vier bytes. Alleen lezen.
 */
fun leesFotoPlek(bron: SeekableByteChannel): Pair<Double, Double>? {
    var plaats = 2L
    val begin = bron.stuk(0, 2) ?: return null
    if (begin.getShort(0) != JPEG_BEGIN) return null
    while (true) {
        val kop = bron.stuk(plaats, 4) ?: return null
        val merk = kop.getShort(0).toInt() and 0xFFFF
        // na FFDA komt het beeld; daarna staan er geen gegevens meer
        if (merk < 0xFFE0 && merk != 0xFFDB && merk != 0xFFC4 || merk == 0xFFDA) return null
        val lengte = kop.getShort(2).toInt() and 0xFFFF
        if (lengte < 2) return null
        if (merk == 0xFFE1 && lengte > 16) {
            val deel = bron.stuk(plaats + 4, lengte - 2)
            if (deel != null && EXIF.indices.all { deel.get(it) == EXIF[it] }) {
                deel.position(EXIF.size)
                return plekUitTiff(deel.slice())
            }
        }
        plaats += 2 + lengte
    }
}

private const val JPEG_BEGIN = 0xFFD8.toShort()
private val EXIF = byteArrayOf('E'.code.toByte(), 'x'.code.toByte(), 'i'.code.toByte(), 'f'.code.toByte(), 0, 0)
private const val VERWIJST_NAAR_PLEK = 0x8825

private class Veld(val nummer: Int, val aantal: Int, val waardePlaats: Int)

private fun plekUitTiff(tiff: ByteBuffer): Pair<Double, Double>? = try {
    tiff.order(if (tiff.get(0) == 'I'.code.toByte()) ByteOrder.LITTLE_ENDIAN else ByteOrder.BIG_ENDIAN)
    velden(tiff, tiff.getInt(4)).firstOrNull { it.nummer == VERWIJST_NAAR_PLEK }?.let { wijzer ->
        val plek = velden(tiff, tiff.getInt(wijzer.waardePlaats)).associateBy { it.nummer }
        geldigeCoordinaten(graden(tiff, plek[2], plek[1], 'S'), graden(tiff, plek[4], plek[3], 'W'))
    }
} catch (_: IndexOutOfBoundsException) {
    null // een plaats buiten het blok: kapot
}

private fun velden(tiff: ByteBuffer, plaats: Int): List<Veld> {
    val aantal = tiff.getShort(plaats).toInt() and 0xFFFF
    return List(aantal) { i ->
        val p = plaats + 2 + 12 * i
        Veld(tiff.getShort(p).toInt() and 0xFFFF, tiff.getInt(p + 4), p + 8)
    }
}

/** Graden, minuten en seconden als breuken; [min] is de letter voor zuid of west. */
private fun graden(tiff: ByteBuffer, waarde: Veld?, richting: Veld?, min: Char): Double? {
    if (waarde == null || waarde.aantal != 3) return null
    val p = tiff.getInt(waarde.waardePlaats)
    fun breuk(i: Int): Double {
        val teller = tiff.getInt(p + 8 * i).toLong() and 0xFFFFFFFFL
        val noemer = tiff.getInt(p + 8 * i + 4).toLong() and 0xFFFFFFFFL
        return if (noemer == 0L) (if (teller == 0L || i > 0) 0.0 else Double.NaN) else teller / noemer.toDouble()
    }
    val graden = breuk(0) + breuk(1) / 60 + breuk(2) / 3600
    val letter = richting?.let { tiff.get(it.waardePlaats).toInt().toChar().uppercaseChar() }
    return if (letter == min) -graden else graden
}

private fun SeekableByteChannel.stuk(plaats: Long, aantal: Int): ByteBuffer? {
    val buffer = ByteBuffer.allocate(aantal)
    position(plaats)
    while (buffer.hasRemaining()) if (read(buffer) < 0) return null
    buffer.flip()
    return buffer
}
