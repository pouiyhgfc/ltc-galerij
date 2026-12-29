package nl.ltc.galerij.tijd

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.nio.ByteBuffer
import java.nio.channels.FileChannel
import java.nio.file.Files
import java.nio.file.StandardOpenOption

class VideoPlekTest {
    private fun doos(soort: String, vararg delen: ByteArray): ByteArray {
        val inhoud = delen.fold(ByteArray(0)) { al, deel -> al + deel }
        return ByteBuffer.allocate(8).putInt(8 + inhoud.size).put(soort.toByteArray(Charsets.ISO_8859_1)).array() + inhoud
    }

    private fun tekst(s: String) = s.toByteArray(Charsets.ISO_8859_1)

    private fun loci(naam: ByteArray, lat: Double, lon: Double) = doos(
        "loci",
        ByteArray(4), byteArrayOf(0x15, 0x5c), naam, byteArrayOf(0),
        ByteBuffer.allocate(12).putInt((lon * 65536).toInt()).putInt((lat * 65536).toInt()).putInt(0).array(),
        tekst("earth"), byteArrayOf(0, 0),
    )

    private fun plek(vararg bestand: ByteArray): Pair<Double, Double>? {
        val pad = Files.createTempFile("video", ".mp4")
        try {
            Files.write(pad, bestand.fold(ByteArray(0)) { al, deel -> al + deel })
            return FileChannel.open(pad, StandardOpenOption.READ).use { leesVideoPlek(it) }
        } finally {
            Files.delete(pad)
        }
    }

    private fun klopt(lat: Double, lon: Double, uit: Pair<Double, Double>?) {
        assertEquals(lat, uit!!.first, 0.0001)
        assertEquals(lon, uit.second, 0.0001)
    }

    private val kop = doos("ftyp", tekst("isom")) + doos("mdat", ByteArray(5000))

    @Test
    fun snapchatLoci() = klopt(-8.65, 115.2166, plek(kop, doos("moov", doos("mvhd", ByteArray(100)), doos("udta", doos("meta", ByteArray(82)), loci(byteArrayOf(0), -8.65, 115.2166)))))

    @Test
    fun lociMetNaam() {
        klopt(35.0, 135.7, plek(kop, doos("moov", doos("udta", loci(tekst("Park") + 0, 35.0, 135.7)))))
        val utf16 = "Park".toByteArray(Charsets.UTF_16) + byteArrayOf(0, 0) // begint met FE FF
        klopt(35.0, 135.7, plek(kop, doos("moov", doos("udta", loci(utf16, 35.0, 135.7)))))
    }

    @Test
    fun sleutelsVanDeLaptop() {
        val meta = doos(
            "meta",
            doos("keys", ByteArray(8), doos("mdta", tekst("com.apple.quicktime.location.ISO6709"))),
            doos("ilst", doos("\u0000\u0000\u0000\u0001", doos("data", byteArrayOf(0, 0, 0, 1, 0, 0, 0, 0), tekst("+25.0330+121.5654+000.000/")))),
        )
        klopt(25.033, 121.5654, plek(kop, doos("moov", meta)))
    }

    @Test
    fun cameraXyz() = klopt(25.033, -121.5654, plek(kop, doos("moov", doos("udta", doos("\u00A9xyz", byteArrayOf(0, 18, 0x15, 0xc7.toByte()), tekst("+25.0330-121.5654/"))))))

    @Test
    fun zonderPlek() {
        assertNull(plek(kop, doos("moov", doos("mvhd", ByteArray(100)))))
        assertNull(plek(kop, doos("moov", doos("udta", loci(byteArrayOf(0), 0.0, 0.0)))))
    }

    @Test
    fun kapotOfAfgekapt() {
        assertNull(plek(ByteArray(0)))
        assertNull(plek(tekst("dit is geen video, gewoon wat tekst")))
        val heel = kop + doos("moov", doos("udta", loci(byteArrayOf(0), 35.0, 135.7)))
        for (n in kop.size until heel.size step 3) assertNull(plek(heel.copyOf(n)))
        assertNull(plek(kop, doos("moov", doos("udta", doos("loci", ByteArray(5))))))
    }
}
