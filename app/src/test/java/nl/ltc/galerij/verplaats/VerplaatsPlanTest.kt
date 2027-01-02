package nl.ltc.galerij.verplaats

import nl.ltc.galerij.index.MapInfo
import nl.ltc.galerij.index.MediaItem
import nl.ltc.galerij.regels.Verbergregel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.ZoneId

class VerplaatsPlanTest {
    private val bib = Verbergregel.BIBLIOTHEEK

    private fun item(
        id: Long,
        naam: String = "foto_$id.jpg",
        map: String = "/storage/emulated/0/DCIM/Camera",
        momentUtc: Long = 1_700_000_000_000L,
        opnameMomentUtc: Long? = null,
        tijdzoneId: String? = null,
    ) = MediaItem(
        id = id,
        map = map,
        naam = naam,
        mime = "image/jpeg",
        isVideo = false,
        momentUtc = momentUtc,
        grootte = 100L,
        breedte = 100,
        hoogte = 100,
        duurMs = null,
        generatie = 1L,
        opnameMomentUtc = opnameMomentUtc,
        tijdzoneId = tijdzoneId,
    )

    private fun mapInfo(pad: String, nieuwsteUtc: Long) = MapInfo(
        pad = pad,
        naam = pad.substringAfterLast('/'),
        aantal = 1,
        nieuwsteUtc = nieuwsteUtc,
        omslagId = 1L,
        omslagIsVideo = false,
        omslagGeneratie = 1L,
    )

    @Test
    fun keurMapnaamTrimtEnStaatSpecialeTekensToe() {
        assertEquals(NaamKeuring.Geldig("Barbecue"), keurMapnaam("  Barbecue  "))
        assertEquals(NaamKeuring.Geldig("Piet & Co"), keurMapnaam("Piet & Co"))
        assertEquals(NaamKeuring.Geldig("Café"), keurMapnaam("Café"))
        assertEquals(NaamKeuring.Geldig("Opa's tuin"), keurMapnaam("Opa's tuin"))
        assertEquals(NaamKeuring.Geldig("D'r bij & café"), keurMapnaam("  D'r bij & café "))
        assertEquals(NaamKeuring.Geldig("v1.2 update"), keurMapnaam("v1.2 update"))
    }

    @Test
    fun keurMapnaamLengteEnLeeg() {
        assertEquals(NaamKeuring.Ongeldig(NaamFout.LEEG), keurMapnaam(""))
        assertEquals(NaamKeuring.Ongeldig(NaamFout.LEEG), keurMapnaam("   "))
        val precies60 = "a".repeat(60)
        assertEquals(NaamKeuring.Geldig(precies60), keurMapnaam(precies60))
        assertEquals(NaamKeuring.Geldig(precies60), keurMapnaam("  $precies60  "))
        assertEquals(NaamKeuring.Ongeldig(NaamFout.TE_LANG), keurMapnaam("a".repeat(61)))
    }

    @Test
    fun keurMapnaamWeigertVerbodenTekensEnPunten() {
        val verboden = listOf('\\', '/', ':', '*', '?', '"', '<', '>', '|')
        for (teken in verboden) {
            assertEquals(
                "Teken $teken moet geweigerd worden",
                NaamKeuring.Ongeldig(NaamFout.ONGELDIG_TEKEN),
                keurMapnaam("Map${teken}test"),
            )
        }
        assertEquals(NaamKeuring.Ongeldig(NaamFout.ONGELDIG_TEKEN), keurMapnaam("Map\ntest"))
        assertEquals(NaamKeuring.Ongeldig(NaamFout.PUNT), keurMapnaam(".verborgen"))
        assertEquals(NaamKeuring.Ongeldig(NaamFout.PUNT), keurMapnaam("map."))
        assertEquals(NaamKeuring.Ongeldig(NaamFout.PUNT), keurMapnaam("."))
    }

    @Test
    fun keurMapnaamWeigertJaarMaandAanBegin() {
        assertEquals(NaamKeuring.Ongeldig(NaamFout.JAAR_MAAND), keurMapnaam("2026-12"))
        assertEquals(NaamKeuring.Ongeldig(NaamFout.JAAR_MAAND), keurMapnaam("2026-12 Kerst"))
        assertEquals(NaamKeuring.Ongeldig(NaamFout.JAAR_MAAND), keurMapnaam("2026-01"))
        assertEquals(NaamKeuring.Ongeldig(NaamFout.JAAR_MAAND), keurMapnaam("2026-12-25"))
        assertEquals(NaamKeuring.Geldig("2026"), keurMapnaam("2026"))
        assertEquals(NaamKeuring.Geldig("2026 vakantie"), keurMapnaam("2026 vakantie"))
        assertEquals(NaamKeuring.Geldig("Zomer 2026-07"), keurMapnaam("Zomer 2026-07"))
    }

    @Test
    fun kiesJaarGebruiktNieuwsteOpnameEnTijdzone() {
        val oud = item(1, momentUtc = Instant.parse("2024-06-01T12:00:00Z").toEpochMilli())
        val nieuwUtc = Instant.parse("2025-12-31T23:30:00Z").toEpochMilli()
        val nieuw = item(2, momentUtc = Instant.parse("2023-01-01T00:00:00Z").toEpochMilli(), opnameMomentUtc = nieuwUtc, tijdzoneId = "Europe/Amsterdam")

        assertEquals(2026, kiesJaar(listOf(oud, nieuw), terugvalZone = ZoneId.of("UTC"), terugvalJaar = 2020))
        assertEquals(2025, kiesJaar(listOf(nieuw.copy(tijdzoneId = "UTC")), terugvalZone = ZoneId.of("UTC"), terugvalJaar = 2020))
        assertEquals(2020, kiesJaar(emptyList(), terugvalZone = ZoneId.of("UTC"), terugvalJaar = 2020))
    }

    @Test
    fun bepaalNieuweMapDoelHergebruiktBestaandeOngeachtHoofdletters() {
        val bestaand = listOf("$bib/2026/Barbecue", "$bib/2026/D'r bij & Café")
        assertEquals("$bib/2026/Barbecue", bepaalNieuweMapDoel(2026, "barbecue", bestaand, bib))
        assertEquals("$bib/2026/D'r bij & Café", bepaalNieuweMapDoel(2026, "d'r bij & café", bestaand, bib))
        assertEquals("$bib/2025/Barbecue", bepaalNieuweMapDoel(2025, "Barbecue", bestaand, bib))
        assertEquals("$bib/2026/Opa's tuin", bepaalNieuweMapDoel(2026, "Opa's tuin", bestaand, bib))
    }

    @Test
    fun bibliotheekMappenFiltertEnSorteertNieuwsteEerst() {
        val lijst = listOf(
            mapInfo("/storage/emulated/0/DCIM/Camera", 999L),
            mapInfo("$bib/2024/Oud", 100L),
            mapInfo(bib, 500L),
            mapInfo("$bib/2026/Café & co", 300L),
            mapInfo("$bib/2025/Opa's tuin", 200L),
        )
        assertEquals(
            listOf("$bib/2026/Café & co", "$bib/2025/Opa's tuin", "$bib/2024/Oud"),
            bibliotheekMappen(lijst, bib).map { it.pad },
        )
        assertEquals("Fotobibliotheek/2026/Café & co", kortBibliotheekPad("$bib/2026/Café & co"))
    }

    @Test
    fun magVerplaatsenGrenswaarden() {
        assertFalse(magVerplaatsen(0))
        assertTrue(magVerplaatsen(1))
        assertTrue(magVerplaatsen(500))
        assertFalse(magVerplaatsen(501))
    }

    @Test
    fun maakVerplaatsPlanVerdeeltJuist() {
        val doel = "$bib/2026/Piet & Co's café"
        val goed = item(1, naam = "IMG_001.jpg")
        val bestaatInDoel = item(2, naam = "bestaat.JPG")
        val alInDoel = item(3, naam = "ook.jpg", map = doel)
        val androidMedia = item(4, naam = "dubbel.jpg", map = "/storage/emulated/0/Android/media/com.whatsapp/WhatsApp Images")
        val nietDubbelDoorAndroidMedia = item(5, naam = "DUBBEL.jpg")
        val keuzeDubbel1 = item(6, naam = "same.jpg")
        val keuzeDubbel2 = item(7, naam = "SAME.JPG")

        val plan = maakVerplaatsPlan(
            items = listOf(goed, bestaatInDoel, alInDoel, androidMedia, nietDubbelDoorAndroidMedia, keuzeDubbel1, keuzeDubbel2),
            doelMap = doel,
            bestaandeNamenInDoel = listOf("Bestaat.jpg", "ook.jpg"),
        )

        assertEquals(listOf(1L, 5L), plan.teVerplaatsen.map { it.id })
        assertEquals(
            mapOf(
                2L to SlaOverReden.NAAM_BESTAAT_AL,
                3L to SlaOverReden.AL_IN_DOELMAP,
                4L to SlaOverReden.ANDROID_MEDIA,
                6L to SlaOverReden.DUBBEL_IN_KEUZE,
                7L to SlaOverReden.DUBBEL_IN_KEUZE,
            ),
            plan.overgeslagen.associate { it.item.id to it.reden },
        )
    }

    @Test
    fun meldingOvergeslagenFormaat() {
        assertNull(meldingOvergeslagen(emptyList()))
        assertEquals("1 niet verplaatst", meldingOvergeslagen(emptyList(), mislukt = 1))

        val tweeBestaatAl = listOf(
            Overgeslagen(item(1), SlaOverReden.NAAM_BESTAAT_AL),
            Overgeslagen(item(2), SlaOverReden.NAAM_BESTAAT_AL),
        )
        assertEquals("2 overgeslagen: naam bestaat al", meldingOvergeslagen(tweeBestaatAl))
        assertEquals("2 overgeslagen: naam bestaat al; 1 niet gelukt", meldingOvergeslagen(tweeBestaatAl, mislukt = 1))

        val gemengd = listOf(
            Overgeslagen(item(1), SlaOverReden.ANDROID_MEDIA),
            Overgeslagen(item(2), SlaOverReden.AL_IN_DOELMAP),
            Overgeslagen(item(3), SlaOverReden.NAAM_BESTAAT_AL),
        )
        assertEquals(
            "3 overgeslagen: 1 naam bestaat al, 1 staat er al, 1 staat in Android/media",
            meldingOvergeslagen(gemengd),
        )
    }
}
