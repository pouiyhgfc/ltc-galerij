package nl.ltc.galerij.ui.bewerk

import nl.ltc.galerij.bewerk.Bewerking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BewerkStaatTest {

    @Test
    fun slepenGeeftGeenTussenstappenEnLoslatenGeeftEenStap() {
        var staat = BewerkStaat()
        staat = staat.pasLiveAan { it.copy(licht = 0.1f) }
        staat = staat.pasLiveAan { it.copy(licht = 0.25f) }
        staat = staat.pasLiveAan { it.copy(licht = 0.4f) }

        assertEquals(0, staat.geschiedenis.vorige.size)
        assertEquals(0.4f, staat.live.licht, 0f)
        assertTrue(staat.heeftWijzigingen)

        staat = staat.legVast()

        assertEquals(1, staat.geschiedenis.vorige.size)
        assertEquals(Bewerking(), staat.geschiedenis.vorige.first())
        assertEquals(0.4f, staat.geschiedenis.huidig.licht, 0f)
        assertEquals(0.4f, staat.live.licht, 0f)
        assertTrue(staat.kanOngedaan)
    }

    @Test
    fun legVastZonderWijzigingVoegtGeenStapToe() {
        val staat = BewerkStaat().legVast()

        assertEquals(0, staat.geschiedenis.vorige.size)
        assertFalse(staat.kanOngedaan)
        assertFalse(staat.heeftWijzigingen)
    }

    @Test
    fun tienStappenOngedaanBrengtBeginTerug() {
        var staat = BewerkStaat()
        for (i in 1..10) {
            staat = staat
                .pasLiveAan { it.copy(licht = i * 0.05f) }
                .legVast()
        }
        assertEquals(10, staat.geschiedenis.vorige.size)
        assertEquals(0.5f, staat.live.licht, 1e-5f)

        repeat(10) {
            staat = staat.ongedaan()
        }

        assertEquals(Bewerking(), staat.live)
        assertEquals(Bewerking(), staat.geschiedenis.huidig)
        assertFalse(staat.kanOngedaan)
        assertFalse(staat.heeftWijzigingen)
    }

    @Test
    fun probeerTerugZonderWijzigingenSluitDirect() {
        val (nieuw, magSluiten) = BewerkStaat().probeerTerug()

        assertTrue(magSluiten)
        assertFalse(nieuw.bevestigSluiten)
    }

    @Test
    fun probeerTerugMetWijzigingenVraagtEenKeerOmBevestigingEnResetBijBewerking() {
        var staat = BewerkStaat().pasLiveAan { it.copy(contrast = 0.3f) }

        val (eerste, magSluiten1) = staat.probeerTerug()
        assertFalse(magSluiten1)
        assertTrue(eerste.bevestigSluiten)

        // Nieuwe aanpassing zet bevestigSluiten terug op false
        staat = eerste.pasLiveAan { it.copy(kleur = 0.2f) }
        assertFalse(staat.bevestigSluiten)

        // Opnieuw terug: weer eerst bevestiging vragen
        val (tweede, magSluiten2) = staat.probeerTerug()
        assertFalse(magSluiten2)
        assertTrue(tweede.bevestigSluiten)

        // Ongedaan maken zet bevestigSluiten ook terug op false
        staat = tweede.ongedaan()
        assertFalse(staat.bevestigSluiten)

        // Nogmaals live wijzigen, dan 2x terug -> tweede keer sluit
        staat = staat.pasLiveAan { it.copy(warmte = -0.2f) }
        val (naEerste, sluitEerste) = staat.probeerTerug()
        assertFalse(sluitEerste)
        assertTrue(naEerste.bevestigSluiten)

        val (naTweede, sluitTweede) = naEerste.probeerTerug()
        assertTrue(sluitTweede)
        assertFalse(naTweede.bevestigSluiten)
    }
}
