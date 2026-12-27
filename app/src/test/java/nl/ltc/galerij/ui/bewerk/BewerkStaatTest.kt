package nl.ltc.galerij.ui.bewerk

import nl.ltc.galerij.bewerk.AutoWaarden
import nl.ltc.galerij.bewerk.Bewerking
import nl.ltc.galerij.bewerk.Uitsnede
import nl.ltc.galerij.bewerk.draaiRechts
import nl.ltc.galerij.bewerk.spiegel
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

    @Test
    fun draaienSpiegelenHoekEnUitsnedeGevenElkEenStap() {
        var staat = BewerkStaat()
        staat = staat.pasLiveAan { it.draaiRechts() }.legVast()
        assertEquals(1, staat.geschiedenis.vorige.size)
        assertEquals(1, staat.live.kwartslagen)

        staat = staat.pasLiveAan { it.spiegel() }.legVast()
        assertEquals(2, staat.geschiedenis.vorige.size)
        assertTrue(staat.live.gespiegeld)

        staat = staat
            .pasLiveAan { it.copy(hoek = 5f) }
            .pasLiveAan { it.copy(hoek = 12.5f) }
            .legVast()
        assertEquals(3, staat.geschiedenis.vorige.size)
        assertEquals(12.5f, staat.live.hoek, 0f)

        val nieuwKader = Uitsnede(0.1f, 0.1f, 0.9f, 0.8f)
        staat = staat.pasLiveAan { it.copy(uitsnede = nieuwKader) }.legVast()
        assertEquals(4, staat.geschiedenis.vorige.size)
        assertEquals(nieuwKader, staat.live.uitsnede)

        staat = staat.ongedaan()
        assertEquals(Uitsnede(), staat.live.uitsnede)
        assertEquals(12.5f, staat.live.hoek, 0f)

        staat = staat.ongedaan()
        assertEquals(0f, staat.live.hoek, 0f)
        assertTrue(staat.live.gespiegeld)

        staat = staat.ongedaan()
        assertFalse(staat.live.gespiegeld)
        assertEquals(1, staat.live.kwartslagen)

        staat = staat.ongedaan()
        assertEquals(Bewerking(), staat.live)
        assertFalse(staat.kanOngedaan)
    }

    @Test
    fun autoOpEenGoedeFotoVerandertNiets() {
        val staat = BewerkStaat().pasLiveAan { it.copy(licht = 0.3f, kleur = 0.2f) }.legVast()

        val na = staat.autoAan(AutoWaarden()).autoAan(AutoWaarden())

        assertEquals(staat, na)
        assertEquals(0f, na.live.auto, 0f)
        assertEquals(1, na.geschiedenis.vorige.size)
    }

    @Test
    fun autoAanEnUitLaatEigenKleurStaanEnGeeftElkEenStap() {
        val staat = BewerkStaat().pasLiveAan { it.copy(kleur = 0.35f) }.legVast()

        val aan = staat.autoAan(AutoWaarden(licht = 0.5f, contrast = -0.2f))
        assertEquals(1f, aan.live.auto, 0f)
        assertEquals(0.5f, aan.live.licht, 0f)
        assertEquals(0.35f, aan.live.kleur, 0f)
        assertEquals(2, aan.geschiedenis.vorige.size)

        val uit = aan.autoUit()
        assertEquals(staat.live, uit.live)
        assertEquals(3, uit.geschiedenis.vorige.size)
    }
}
