package nl.ltc.galerij.tijd

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.channels.FileChannel
import java.nio.file.Files
import java.nio.file.StandardOpenOption

class FotoPlekTest {
    private class Rij(val nummer: Int, val soort: Int, val aantal: Int, val waarde: ByteArray)

    /** [sluit]: de vier bytes achter elke lijst die piexif vergeet */
    private fun exif(lat: Double, lon: Double, orde: ByteOrder, sluit: Boolean): ByteArray {
        fun getal(v: Int) = ByteBuffer.allocate(4).order(orde).putInt(v).array()
        fun graden(v: Double) = ByteBuffer.allocate(24).order(orde).apply {
            val m = (v - v.toInt()) * 60
            putInt(v.toInt()).putInt(1).putInt(m.toInt()).putInt(1).putInt(((m - m.toInt()) * 60 * 10000).toInt()).putInt(10000)
        }.array()
        fun lijst(begin: Int, rijen: List<Rij>): ByteArray {
            var los = begin + 2 + 12 * rijen.size + if (sluit) 4 else 0
            val kop = ByteBuffer.allocate(los - begin).order(orde).putShort(rijen.size.toShort())
            var staart = ByteArray(0)
            for (r in rijen) {
                kop.putShort(r.nummer.toShort()).putShort(r.soort.toShort()).putInt(r.aantal)
                if (r.waarde.size <= 4) {
                    kop.put(r.waarde.copyOf(4))
                } else {
                    kop.putInt(los)
                    staart += r.waarde
                    los += r.waarde.size
                }
            }
            return kop.array() + staart
        }
        val datum = "2026:12:18 14:30:00\u0000".toByteArray()
        val lengte0 = 2 + 24 + if (sluit) 4 else 0
        val eigen = lijst(8 + lengte0, listOf(Rij(0x9003, 2, datum.size, datum)))
        val plek = lijst(
            8 + lengte0 + eigen.size,
            listOf(
                Rij(1, 2, 2, byteArrayOf((if (lat < 0) 'S' else 'N').code.toByte(), 0)), Rij(2, 5, 3, graden(kotlin.math.abs(lat))),
                Rij(3, 2, 2, byteArrayOf((if (lon < 0) 'W' else 'E').code.toByte(), 0)), Rij(4, 5, 3, graden(kotlin.math.abs(lon))),
            ),
        )
        val nul = lijst(8, listOf(Rij(0x8769, 4, 1, getal(8 + lengte0)), Rij(0x8825, 4, 1, getal(8 + lengte0 + eigen.size))))
        val begin = (if (orde == ByteOrder.LITTLE_ENDIAN) "II" else "MM").toByteArray() + ByteBuffer.allocate(6).order(orde).putShort(42).putInt(8).array()
        return "Exif\u0000\u0000".toByteArray() + begin + nul + eigen + plek
    }

    private fun blok(merk: Int, inhoud: ByteArray) =
        ByteBuffer.allocate(4).putShort(merk.toShort()).putShort((inhoud.size + 2).toShort()).array() + inhoud

    private val begin = byteArrayOf(0xFF.toByte(), 0xD8.toByte())
    private val jfif = blok(0xFFE0, "JFIF\u0000".toByteArray() + ByteArray(9))
    private val beeld = blok(0xFFDB, ByteArray(65)) + blok(0xFFDA, ByteArray(10)) + ByteArray(300)

    private fun plek(bestand: ByteArray): Pair<Double, Double>? {
        val pad = Files.createTempFile("foto", ".jpg")
        try {
            Files.write(pad, bestand)
            return FileChannel.open(pad, StandardOpenOption.READ).use { leesFotoPlek(it) }
        } finally {
            Files.delete(pad)
        }
    }

    @Test
    fun ookAlsDeAfsluitingVanEenLijstOntbreekt() {
        for (orde in listOf(ByteOrder.BIG_ENDIAN, ByteOrder.LITTLE_ENDIAN)) for (sluit in listOf(false, true)) {
            for ((lat, lon) in listOf(25.033 to 121.5654, -8.65 to 115.2166, 40.7 to -74.0)) {
                val e = blok(0xFFE1, exif(lat, lon, orde, sluit))
                for (volgorde in listOf(e + jfif, jfif + e, e)) {
                    val uit = plek(begin + volgorde + beeld)!!
                    assertEquals(lat, uit.first, 0.0001)
                    assertEquals(lon, uit.second, 0.0001)
                }
            }
        }
    }

    @Test
    fun zonderPlekOfKapot() {
        assertNull(plek(begin + jfif + beeld))
        assertNull(plek(ByteArray(0)))
        assertNull(plek("gewoon tekst".toByteArray()))
        val heel = begin + blok(0xFFE1, exif(25.0, 121.0, ByteOrder.BIG_ENDIAN, false))
        for (n in 0 until heel.size) assertNull(plek(heel.copyOf(n)))
        // plaatsen die nergens op slaan geven geen fout
        for (i in 14 until heel.size) plek(heel.copyOf().also { it[i] = 0x7F } + beeld)
    }
}
