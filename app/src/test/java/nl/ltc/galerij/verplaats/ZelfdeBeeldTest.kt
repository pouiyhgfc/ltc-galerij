package nl.ltc.galerij.verplaats

import nl.ltc.galerij.index.MediaItem
import nl.ltc.galerij.regels.Verbergregel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.InputStream

class ZelfdeBeeldTest {
    private val bib = Verbergregel.BIBLIOTHEEK

    private fun item(
        id: Long,
        naam: String = "IMG_$id.jpg",
        map: String = "/storage/emulated/0/DCIM/Camera",
        mime: String = "image/jpeg",
        isVideo: Boolean = false,
        grootte: Long = 100_000L,
    ) = MediaItem(
        id = id,
        map = map,
        naam = naam,
        mime = mime,
        isVideo = isVideo,
        momentUtc = 1_700_000_000_000L,
        grootte = grootte,
        breedte = 1000,
        hoogte = 1000,
        duurMs = if (isVideo) 5_000L else null,
        generatie = 1L,
    )

    private fun bouwJpeg(
        exifPayload: ByteArray? = null,
        extraSegmenten: List<Pair<Int, ByteArray>> = emptyList(),
        sosKop: ByteArray = byteArrayOf(0x01, 0x01, 0x00, 0x00, 0x3F, 0x00),
        beeldData: ByteArray = byteArrayOf(0x11, 0x22, 0x33, 0x44, 0x55),
        metEoi: Boolean = true,
    ): ByteArray {
        val out = ByteArrayOutputStream()
        // SOI
        out.write(0xFF)
        out.write(0xD8)
        if (exifPayload != null) {
            val len = exifPayload.size + 2
            out.write(0xFF)
            out.write(0xE1)
            out.write((len shr 8) and 0xFF)
            out.write(len and 0xFF)
            out.write(exifPayload)
        }
        for ((marker, data) in extraSegmenten) {
            val len = data.size + 2
            out.write(0xFF)
            out.write(marker)
            out.write((len shr 8) and 0xFF)
            out.write(len and 0xFF)
            out.write(data)
        }
        // SOS
        val sosLen = sosKop.size + 2
        out.write(0xFF)
        out.write(0xDA)
        out.write((sosLen shr 8) and 0xFF)
        out.write(sosLen and 0xFF)
        out.write(sosKop)
        out.write(beeldData)
        if (metEoi) {
            out.write(0xFF)
            out.write(0xD9)
        }
        return out.toByteArray()
    }

    /** EXIF-blok met een embedded JPEG-voorbeeld inclusief een valse FF DA-reeks. */
    private fun exifMetVoorbeeld(): ByteArray = byteArrayOf(
        'E'.code.toByte(), 'x'.code.toByte(), 'i'.code.toByte(), 'f'.code.toByte(), 0x00, 0x00,
        0xFF.toByte(), 0xD8.toByte(),
        0xFF.toByte(), 0xDA.toByte(), 0x00, 0x04, 0xAA.toByte(), 0xBB.toByte(),
        0x01, 0x02, 0x03, 0xFF.toByte(), 0xD9.toByte(),
    )

    @Test
    fun jpegMetExifVoorbeeldZonderEnMetExtraGegevensVooraanIsGelijk() {
        val basis = bouwJpeg(exifPayload = exifMetVoorbeeld())
        val extraExif = exifMetVoorbeeld() + ByteArray(64) { 0x42 }
        val metExtra = bouwJpeg(
            exifPayload = extraExif,
            extraSegmenten = listOf(
                0xE2 to ByteArray(32) { 0x10 },
                0xED to byteArrayOf(0xFF.toByte(), 0xDA.toByte(), 0x00, 0x02),
            ),
        )

        val hash1 = jpegBeeldHash(ByteArrayInputStream(basis))
        val hash2 = jpegBeeldHash(ByteArrayInputStream(metExtra))

        assertNotNull(hash1)
        assertEquals(hash1, hash2)
    }

    @Test
    fun jpegZonderExifEnMetExifVoorbeeldZijnGelijk() {
        val zonderExif = bouwJpeg(exifPayload = null)
        val metExif = bouwJpeg(exifPayload = exifMetVoorbeeld())

        val hash1 = jpegBeeldHash(ByteArrayInputStream(zonderExif))
        val hash2 = jpegBeeldHash(ByteArrayInputStream(metExif))

        assertNotNull(hash1)
        assertEquals(hash1, hash2)
    }

    @Test
    fun jpegMetEenByteAndersInBeeldIsNietGelijk() {
        val beeld1 = byteArrayOf(0x11, 0x22, 0x33, 0x44, 0x55)
        val beeld2 = byteArrayOf(0x11, 0x22, 0x34, 0x44, 0x55)
        val hash1 = jpegBeeldHash(ByteArrayInputStream(bouwJpeg(beeldData = beeld1)))
        val hash2 = jpegBeeldHash(ByteArrayInputStream(bouwJpeg(beeldData = beeld2)))

        assertNotNull(hash1)
        assertNotNull(hash2)
        assertNotEquals(hash1, hash2)
    }

    @Test
    fun jpegAfgekaptOfGeenJpegGeeftNull() {
        val volledig = bouwJpeg(exifPayload = exifMetVoorbeeld())
        val voorSos = volledig.copyOfRange(0, 12)
        val inSosKop = bouwJpeg(sosKop = byteArrayOf(0x01, 0x02), beeldData = byteArrayOf(), metEoi = false)
            .let { bytes ->
                // Zet SOS-lengte op 10 terwijl er maar 2 bytes volgen
                bytes[bytes.size - 4] = 0x00
                bytes[bytes.size - 3] = 0x0A
                bytes
            }
        val zonderEoi = bouwJpeg(exifPayload = exifMetVoorbeeld(), metEoi = false)
        val geenJpeg = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A)

        assertNull(jpegBeeldHash(ByteArrayInputStream(voorSos)))
        assertNull(jpegBeeldHash(ByteArrayInputStream(inSosKop)))
        assertNull(jpegBeeldHash(ByteArrayInputStream(zonderEoi)))
        assertNull(jpegBeeldHash(ByteArrayInputStream(geenJpeg)))
        assertNull(jpegBeeldHash(ByteArrayInputStream(ByteArray(0))))
    }

    @Test
    fun jpegMetEoiOverBlokgrensIsGeldig() {
        val blokGrensData = ByteArray(64 * 1024 - 11) { 0x55 }
        val data = bouwJpeg(beeldData = blokGrensData)
        // Verifieer met een InputStream die in losse bytes leest
        val losseBytes = object : InputStream() {
            private var pos = 0
            override fun read(): Int = if (pos < data.size) data[pos++].toInt() and 0xFF else -1
            override fun read(b: ByteArray, off: Int, len: Int): Int {
                if (pos >= data.size) return -1
                b[off] = data[pos++]
                return 1
            }
        }
        assertEquals(jpegBeeldHash(ByteArrayInputStream(data)), jpegBeeldHash(losseBytes))
    }

    @Test
    fun bestandHashVoorAndereSoortenEnVideo() {
        val inhoud = byteArrayOf(1, 2, 3, 4, 5)
        val anders = byteArrayOf(1, 2, 3, 4, 6)
        assertNotNull(bestandHash(ByteArrayInputStream(inhoud)))
        assertEquals(bestandHash(ByteArrayInputStream(inhoud)), bestandHash(ByteArrayInputStream(inhoud)))
        assertNotEquals(bestandHash(ByteArrayInputStream(inhoud)), bestandHash(ByteArrayInputStream(anders)))
        assertNull(bestandHash(ByteArrayInputStream(ByteArray(0))))
    }

    @Test
    fun genormaliseerdeNaamEnZeefKandidaten() {
        assertEquals("img_001.jpg", genormaliseerdeNaam("IMG_001 (1).JPG"))
        assertEquals("img_001.jpg", genormaliseerdeNaam("IMG_001 (1) (2).jpg"))
        assertEquals("foto.png", genormaliseerdeNaam("Foto.PNG"))
        assertEquals("zonderext", genormaliseerdeNaam("ZonderExt (1)"))

        val bron = item(1, naam = "IMG_001.jpg", grootte = 100_000L)
        val preciesOpGrens = item(2, naam = "img_001 (1).JPG", map = "$bib/2026", grootte = 170_000L)
        val teGroot = item(3, naam = "IMG_001.jpg", map = "$bib/2026", grootte = 170_001L)
        val andereNaam = item(4, naam = "IMG_002.jpg", map = "$bib/2026", grootte = 100_000L)
        val zelfdeId = item(1, naam = "IMG_001.jpg", map = "$bib/2026", grootte = 100_000L)
        val videoZelfdeNaam = item(5, naam = "IMG_001.jpg", map = "$bib/2026", mime = "video/mp4", isVideo = true, grootte = 100_000L)

        val gezeefd = zeefKandidaten(
            bron,
            listOf(preciesOpGrens, teGroot, andereNaam, zelfdeId, videoZelfdeNaam),
        )
        assertEquals(listOf(2L), gezeefd.map { it.id })

        val pngBron = item(20, naam = "foto.png", mime = "image/png", grootte = 200_000L)
        val pngGelijk = item(21, naam = "FOTO (1).PNG", map = "$bib/2026", mime = "image/png", grootte = 200_000L)
        val pngAnders = item(22, naam = "foto.png", map = "$bib/2026", mime = "image/png", grootte = 200_001L)
        assertEquals(listOf(21L), zeefKandidaten(pngBron, listOf(pngGelijk, pngAnders)).map { it.id })

        val videoBron = item(10, naam = "VID_1.mp4", mime = "video/mp4", isVideo = true, grootte = 500_000L)
        val videoGelijk = item(11, naam = "vid_1 (1).MP4", map = "$bib/2026", mime = "video/mp4", isVideo = true, grootte = 500_000L)
        val videoIetsAnders = item(12, naam = "VID_1.mp4", map = "$bib/2026", mime = "video/mp4", isVideo = true, grootte = 500_001L)
        assertEquals(listOf(11L), zeefKandidaten(videoBron, listOf(videoGelijk, videoIetsAnders)).map { it.id })
    }

    @Test
    fun kiesExemplaarBijNulEenEnTweeTreffersEnBijTwijfel() {
        val bron = item(1)
        val k1 = item(2, map = "$bib/2026")
        val k2 = item(3, map = "$bib/2025")

        // 0 treffers
        val nul = kiesExemplaar(bron, listOf(k1, k2)) { if (it.id == 1L) "aaa" else "bbb" }
        assertNull(nul)

        // 1 treffer
        val een = kiesExemplaar(bron, listOf(k1, k2)) {
            when (it.id) {
                1L, 2L -> "aaa"
                else -> "bbb"
            }
        }
        assertEquals(2L, een?.id)

        // 2 treffers
        val twee = kiesExemplaar(bron, listOf(k1, k2)) { "aaa" }
        assertNull(twee)

        // Leesfout bij bron
        val bronFout = kiesExemplaar(bron, listOf(k1)) { if (it.id == 1L) null else "aaa" }
        assertNull(bronFout)

        // Leesfout bij een andere kandidaat (twijfel)
        val kandidaatFout = kiesExemplaar(bron, listOf(k1, k2)) {
            when (it.id) {
                1L, 2L -> "aaa"
                else -> null
            }
        }
        assertNull(kandidaatFout)
    }

    @Test
    fun maakVerplaatsPlanMetVervangingen() {
        val doel = "$bib/2026/Vakantie"
        val xVerplaats = item(1, naam = "IMG_1.jpg")
        val rVerplaats = item(101, naam = "IMG_1.jpg", map = "$bib/2026")

        val xAlInDoel = item(2, naam = "IMG_2.jpg")
        val rAlInDoel = item(102, naam = "IMG_2.jpg", map = doel)

        val xNaamConflict = item(3, naam = "IMG_3.jpg")
        val rNaamConflict = item(103, naam = "IMG_3.jpg", map = "$bib/2025")

        val xGeenTreffer = item(4, naam = "IMG_4.jpg")

        val xAndroidMedia = item(5, naam = "IMG_5.jpg", map = "/storage/emulated/0/Android/media/com.whatsapp/WhatsApp Images")
        val rAndroidMedia = item(105, naam = "IMG_5.jpg", map = "$bib/2026")

        val plan = maakVerplaatsPlan(
            items = listOf(xVerplaats, xAlInDoel, xNaamConflict, xGeenTreffer, xAndroidMedia),
            doelMap = doel,
            bestaandeNamenInDoel = listOf("IMG_2.jpg", "IMG_3.jpg"),
            vervangingen = mapOf(
                1L to rVerplaats,
                2L to rAlInDoel,
                3L to rNaamConflict,
                5L to rAndroidMedia,
            ),
        )

        assertEquals(listOf(101L, 4L), plan.teVerplaatsen.map { it.id })
        assertEquals(
            mapOf(
                1L to (101L to true),
                2L to (102L to false),
            ),
            plan.koppelingen.associate { it.origineel.id to (it.bibliotheek.id to it.moetVerplaatsen) },
        )
        assertEquals(
            mapOf(
                3L to SlaOverReden.NAAM_BESTAAT_AL,
                5L to SlaOverReden.ANDROID_MEDIA,
            ),
            plan.overgeslagen.associate { it.item.id to it.reden },
        )

        val melding = meldingOvergeslagen(listOf(Overgeslagen(xVerplaats, SlaOverReden.BIBLIOTHEEK_MISLUKT)))
        assertTrue(melding!!.contains("kopie in Fotobibliotheek niet verplaatst"))
    }
}
