package nl.ltc.galerij.bewerk

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FotoTekenaarTest {

    @Test
    fun bewerkbaarMimeLaatAlleenToegestaneSoortenDoor() {
        assertTrue(isBewerkbaarMime("image/jpeg"))
        assertTrue(isBewerkbaarMime("image/png"))
        assertTrue(isBewerkbaarMime("image/webp"))
        assertTrue(isBewerkbaarMime("image/heic"))
        assertTrue(isBewerkbaarMime("image/heif"))
        assertTrue(isBewerkbaarMime(" IMAGE/JPEG "))
    }

    @Test
    fun bewerkbaarMimeWeigertOverigeSoorten() {
        assertFalse(isBewerkbaarMime("image/gif"))
        assertFalse(isBewerkbaarMime("image/svg+xml"))
        assertFalse(isBewerkbaarMime("image/x-adobe-dng"))
        assertFalse(isBewerkbaarMime("video/mp4"))
        assertFalse(isBewerkbaarMime(""))
    }

    @Test
    fun zonderKleurZetAlleenKleurveldenOpNul() {
        val bewerking = Bewerking(
            kwartslagen = 3,
            gespiegeld = true,
            hoek = 12.5f,
            uitsnede = Uitsnede(links = 0.1f, boven = 0.2f, rechts = 0.8f, onder = 0.9f),
            licht = 0.4f,
            contrast = -0.3f,
            kleur = 0.6f,
            warmte = -0.5f,
            schaduw = 0.2f,
            hooglicht = -0.4f,
            auto = 1f,
        )

        val resultaat = bewerking.zonderKleur()

        assertEquals(
            Bewerking(
                kwartslagen = 3,
                gespiegeld = true,
                hoek = 12.5f,
                uitsnede = Uitsnede(links = 0.1f, boven = 0.2f, rechts = 0.8f, onder = 0.9f),
                licht = 0f,
                contrast = 0f,
                kleur = 0f,
                warmte = 0f,
            ),
            resultaat,
        )
    }
}
