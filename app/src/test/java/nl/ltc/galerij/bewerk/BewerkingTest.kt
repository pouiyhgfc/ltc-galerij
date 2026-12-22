package nl.ltc.galerij.bewerk

import org.junit.Assert.assertEquals
import org.junit.Test

class BewerkingTest {
    private fun assertUitsnedeGelijk(verwacht: Uitsnede, werkelijk: Uitsnede, marge: Float = 1e-5f) {
        assertEquals("links", verwacht.links, werkelijk.links, marge)
        assertEquals("boven", verwacht.boven, werkelijk.boven, marge)
        assertEquals("rechts", verwacht.rechts, werkelijk.rechts, marge)
        assertEquals("onder", verwacht.onder, werkelijk.onder, marge)
    }

    private fun pasMatrixToe(matrix: FloatArray, r: Float, g: Float, b: Float): FloatArray {
        val nr = matrix[0] * r + matrix[1] * g + matrix[2] * b + matrix[4]
        val ng = matrix[5] * r + matrix[6] * g + matrix[7] * b + matrix[9]
        val nb = matrix[10] * r + matrix[11] * g + matrix[12] * b + matrix[14]
        return floatArrayOf(nr, ng, nb)
    }

    @Test
    fun vierKeerDraaiRechtsGeeftBeginTerug() {
        val begin = Bewerking(
            kwartslagen = 0,
            gespiegeld = false,
            hoek = 12f,
            uitsnede = Uitsnede(links = 0.1f, boven = 0.2f, rechts = 0.7f, onder = 0.9f),
        )
        val naEen = begin.draaiRechts()
        assertEquals(1, naEen.kwartslagen)
        assertEquals(12f, naEen.hoek, 1e-6f)
        assertUitsnedeGelijk(Uitsnede(links = 0.1f, boven = 0.1f, rechts = 0.8f, onder = 0.7f), naEen.uitsnede)

        val naTwee = naEen.draaiRechts()
        assertEquals(2, naTwee.kwartslagen)
        val naDrie = naTwee.draaiRechts()
        assertEquals(3, naDrie.kwartslagen)
        val naVier = naDrie.draaiRechts()
        assertEquals(0, naVier.kwartslagen)
        assertEquals(false, naVier.gespiegeld)
        assertEquals(12f, naVier.hoek, 1e-6f)
        assertUitsnedeGelijk(begin.uitsnede, naVier.uitsnede)

        val beginGespiegeld = begin.copy(gespiegeld = true)
        val g1 = beginGespiegeld.draaiRechts()
        assertEquals(3, g1.kwartslagen)
        val g2 = g1.draaiRechts()
        assertEquals(2, g2.kwartslagen)
        val g3 = g2.draaiRechts()
        assertEquals(1, g3.kwartslagen)
        val g4 = g3.draaiRechts()
        assertEquals(0, g4.kwartslagen)
        assertEquals(true, g4.gespiegeld)
        assertEquals(12f, g4.hoek, 1e-6f)
        assertUitsnedeGelijk(beginGespiegeld.uitsnede, g4.uitsnede)
    }

    @Test
    fun tweeKeerSpiegelGeeftBeginTerug() {
        val begin = Bewerking(
            kwartslagen = 1,
            gespiegeld = false,
            hoek = 12f,
            uitsnede = Uitsnede(links = 0.1f, boven = 0.2f, rechts = 0.7f, onder = 0.9f),
        )
        val eenKeer = begin.spiegel()
        assertEquals(true, eenKeer.gespiegeld)
        assertEquals(-12f, eenKeer.hoek, 1e-6f)
        assertUitsnedeGelijk(Uitsnede(links = 0.3f, boven = 0.2f, rechts = 0.9f, onder = 0.9f), eenKeer.uitsnede)

        val tweeKeer = eenKeer.spiegel()
        assertEquals(false, tweeKeer.gespiegeld)
        assertEquals(12f, tweeKeer.hoek, 1e-6f)
        assertEquals(1, tweeKeer.kwartslagen)
        assertUitsnedeGelijk(begin.uitsnede, tweeKeer.uitsnede)

        val nulHoek = Bewerking(hoek = 0f).spiegel()
        assertEquals(0f, nulHoek.hoek, 0f)
        assertEquals(true, nulHoek.hoek.equals(0f))
    }

    @Test
    fun zoomVoorHoekStaandEnLiggendEnNulEnNegatief() {
        assertEquals(1.216f, zoomVoorHoek(3000, 4000, 10f), 0.001f)
        assertEquals(1.216f, zoomVoorHoek(4000, 3000, 10f), 0.001f)
        assertEquals(1f, zoomVoorHoek(3000, 4000, 0f), 1e-6f)
        assertEquals(zoomVoorHoek(3000, 4000, 10f), zoomVoorHoek(3000, 4000, -10f), 1e-6f)
    }

    @Test
    fun kleurMatrixAllesNulIsEenheidsmatrix() {
        val verwacht = floatArrayOf(
            1f, 0f, 0f, 0f, 0f,
            0f, 1f, 0f, 0f, 0f,
            0f, 0f, 1f, 0f, 0f,
            0f, 0f, 0f, 1f, 0f,
        )
        val werkelijk = Bewerking().kleurMatrix()
        assertEquals(20, werkelijk.size)
        for (i in verwacht.indices) {
            assertEquals("index $i", verwacht[i], werkelijk[i], 1e-6f)
        }
    }

    @Test
    fun kleurMatrixGrijsHeeftGelijkeRijen() {
        val m = Bewerking(kleur = -1f).kleurMatrix()
        for (k in 0..4) {
            assertEquals("R vs G kolom $k", m[k], m[5 + k], 1e-6f)
            assertEquals("R vs B kolom $k", m[k], m[10 + k], 1e-6f)
        }
        assertEquals(1f, m[0] + m[1] + m[2], 1e-6f)
    }

    @Test
    fun kleurMatrixAlleenContrastHoudtMiddengrijsGelijk() {
        val mHoog = Bewerking(contrast = 0.6f).kleurMatrix()
        val pHoog = pasMatrixToe(mHoog, 127.5f, 127.5f, 127.5f)
        assertEquals(127.5f, pHoog[0], 1e-4f)
        assertEquals(127.5f, pHoog[1], 1e-4f)
        assertEquals(127.5f, pHoog[2], 1e-4f)

        val mLaag = Bewerking(contrast = -0.5f).kleurMatrix()
        val pLaag = pasMatrixToe(mLaag, 127.5f, 127.5f, 127.5f)
        assertEquals(127.5f, pLaag[0], 1e-4f)
        assertEquals(127.5f, pLaag[1], 1e-4f)
        assertEquals(127.5f, pLaag[2], 1e-4f)
    }

    @Test
    fun kleurMatrixWarmteEnLichtVolgorde() {
        val mWarm = Bewerking(warmte = 1f).kleurMatrix()
        assertEquals(1.2f, mWarm[0], 1e-6f)
        assertEquals(1.0f, mWarm[6], 1e-6f)
        assertEquals(0.8f, mWarm[12], 1e-6f)

        val mLicht = Bewerking(licht = 1f).kleurMatrix()
        assertEquals(1.5f, mLicht[0], 1e-6f)
        assertEquals(1.5f, mLicht[6], 1e-6f)
        assertEquals(1.5f, mLicht[12], 1e-6f)
    }

    @Test
    fun doelmaatVerkleintMaarVergrootNooit() {
        assertEquals(6000 to 4500, doelmaat(16320, 12240, 6000))
        assertEquals(800 to 600, doelmaat(800, 600, 2048))
        assertEquals(1500 to 2000, doelmaat(3000, 4000, 2000))
    }
}
