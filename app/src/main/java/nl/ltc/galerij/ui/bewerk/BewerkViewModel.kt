package nl.ltc.galerij.ui.bewerk

import android.app.Application
import android.graphics.Bitmap
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import nl.ltc.galerij.bewerk.AUTO_ZIJDE
import nl.ltc.galerij.bewerk.AutoWaarden
import nl.ltc.galerij.bewerk.Bewerking
import nl.ltc.galerij.bewerk.Geschiedenis
import nl.ltc.galerij.bewerk.Uitsnede
import nl.ltc.galerij.bewerk.bewaarKopie
import nl.ltc.galerij.bewerk.bepaalAuto
import nl.ltc.galerij.bewerk.doe
import nl.ltc.galerij.bewerk.doelmaat
import nl.ltc.galerij.bewerk.draaiRechts
import nl.ltc.galerij.bewerk.isBewerkbaarMime
import nl.ltc.galerij.bewerk.laadFoto
import nl.ltc.galerij.bewerk.metAuto
import nl.ltc.galerij.bewerk.ongedaan
import nl.ltc.galerij.bewerk.spiegel
import nl.ltc.galerij.bewerk.teken
import nl.ltc.galerij.bewerk.zonderKleur
import nl.ltc.galerij.index.IndexDatabase
import nl.ltc.galerij.index.MediaItem
import nl.ltc.galerij.index.uri

data class BewerkStaat(
    val geschiedenis: Geschiedenis = Geschiedenis(),
    val live: Bewerking = Bewerking(),
    val bevestigSluiten: Boolean = false,
) {
    val kanOngedaan: Boolean get() = geschiedenis.vorige.isNotEmpty()

    val heeftWijzigingen: Boolean
        get() = live != Bewerking() || geschiedenis.huidig != Bewerking()

    fun pasLiveAan(aanpassing: (Bewerking) -> Bewerking): BewerkStaat =
        copy(live = aanpassing(live), bevestigSluiten = false)

    fun legVast(): BewerkStaat {
        val nieuw = geschiedenis.doe(live)
        return copy(geschiedenis = nieuw, live = nieuw.huidig, bevestigSluiten = false)
    }

    fun ongedaan(): BewerkStaat {
        val nieuw = geschiedenis.ongedaan()
        return copy(geschiedenis = nieuw, live = nieuw.huidig, bevestigSluiten = false)
    }

    fun probeerTerug(): Pair<BewerkStaat, Boolean> =
        if (!heeftWijzigingen || bevestigSluiten) {
            copy(bevestigSluiten = false) to true
        } else {
            copy(bevestigSluiten = true) to false
        }
}

enum class BewaarStatus { NIET, BEZIG, KLAAR, MISLUKT }

class BewerkViewModel(
    app: Application,
    savedStateHandle: SavedStateHandle,
) : AndroidViewModel(app) {

    private val mediaId: Long = savedStateHandle.get<Long>("id") ?: -1L

    private val _staat = MutableStateFlow(BewerkStaat())
    val staat: StateFlow<BewerkStaat> = _staat.asStateFlow()

    private val _modus = MutableStateFlow(BewerkModus.LICHT_EN_KLEUR)
    val modus: StateFlow<BewerkModus> = _modus.asStateFlow()

    private val _bronVoorbeeld = MutableStateFlow<Bitmap?>(null)
    val bronVoorbeeld: StateFlow<Bitmap?> = _bronVoorbeeld.asStateFlow()

    private val _voorbeeld = MutableStateFlow<Bitmap?>(null)
    val voorbeeld: StateFlow<Bitmap?> = _voorbeeld.asStateFlow()

    private val _bijsnijdVoorbeeld = MutableStateFlow<Bitmap?>(null)
    val bijsnijdVoorbeeld: StateFlow<Bitmap?> = _bijsnijdVoorbeeld.asStateFlow()

    private val _rechtzetBasis = MutableStateFlow<Bitmap?>(null)
    val rechtzetBasis: StateFlow<Bitmap?> = _rechtzetBasis.asStateFlow()

    private val _bezig = MutableStateFlow(true)
    val bezig: StateFlow<Boolean> = _bezig.asStateFlow()

    private val _fout = MutableStateFlow<String?>(null)
    val fout: StateFlow<String?> = _fout.asStateFlow()

    private val _bewaarStatus = MutableStateFlow(BewaarStatus.NIET)
    val bewaarStatus: StateFlow<BewaarStatus> = _bewaarStatus.asStateFlow()

    /** de bewerking die nu in [bijsnijdVoorbeeld] getekend is */
    private val _getekendBijsnijden = MutableStateFlow<Bewerking?>(null)
    val getekendBijsnijden: StateFlow<Bewerking?> = _getekendBijsnijden.asStateFlow()

    private var mediaItem: MediaItem? = null
    private var getekendeGeometrie: Bewerking? = null
    private var getekendeRechtzetBasis: Bewerking? = null
    private var tekenTaak: Job? = null
    private var autoWaarden: AutoWaarden? = null

    init {
        viewModelScope.launch {
            val context = getApplication<Application>()
            val item = IndexDatabase.van(context).dao().item(mediaId)
            if (item == null || item.isVideo || !isBewerkbaarMime(item.mime)) {
                _fout.value = "Foto kan niet worden geopend."
                _bezig.value = false
                return@launch
            }
            mediaItem = item
            try {
                val bron = laadFoto(context.contentResolver, item.uri, MAX_VOORBEELD_ZIJDE)
                _bronVoorbeeld.value = bron
                val geometrie = _staat.value.live.zonderKleur()
                val getekend = withContext(Dispatchers.Default) { teken(bron, geometrie) }
                getekendeGeometrie = geometrie
                _voorbeeld.value = getekend
                // Bijsnijden kan al gekozen zijn terwijl de foto nog laadde
                hertekenAlsGeometrieVeranderde(_staat.value.live)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                _fout.value = "Foto kan niet worden geladen."
            } finally {
                _bezig.value = false
            }
        }
    }

    fun zetLicht(waarde: Float) {
        val veilig = waarde.coerceIn(-1f, 1f)
        _staat.update { it.pasLiveAan { b -> b.copy(licht = veilig) } }
    }

    fun zetContrast(waarde: Float) {
        val veilig = waarde.coerceIn(-1f, 1f)
        _staat.update { it.pasLiveAan { b -> b.copy(contrast = veilig) } }
    }

    fun zetKleur(waarde: Float) {
        val veilig = waarde.coerceIn(-1f, 1f)
        _staat.update { it.pasLiveAan { b -> b.copy(kleur = veilig) } }
    }

    fun zetWarmte(waarde: Float) {
        val veilig = waarde.coerceIn(-1f, 1f)
        _staat.update { it.pasLiveAan { b -> b.copy(warmte = veilig) } }
    }

    fun zetSchaduw(waarde: Float) {
        val veilig = waarde.coerceIn(-1f, 1f)
        _staat.update { it.pasLiveAan { b -> b.copy(schaduw = veilig) } }
    }

    fun zetHooglicht(waarde: Float) {
        val veilig = waarde.coerceIn(-1f, 1f)
        _staat.update { it.pasLiveAan { b -> b.copy(hooglicht = veilig) } }
    }

    /** Sterkte van de automatische verbetering; zet alle kleurschuiven tegelijk. */
    fun zetAuto(sterkte: Float) {
        val waarden = autoWaarden ?: return
        val veilig = sterkte.coerceIn(0f, 1f)
        _staat.update { it.pasLiveAan { b -> b.metAuto(waarden, veilig) } }
    }

    /** Eén tik op Auto: aan, of weer uit. */
    fun wisselAuto() {
        val foto = _voorbeeld.value ?: return
        viewModelScope.launch {
            if (_staat.value.live.auto > 0f) {
                zetAuto(0f)
            } else {
                // opnieuw kijken: na bijsnijden telt alleen wat er nog op staat
                autoWaarden = withContext(Dispatchers.Default) { bekijk(foto) }
                zetAuto(1f)
            }
            _staat.update { it.legVast() }
        }
    }

    private fun bekijk(foto: Bitmap): AutoWaarden {
        val (breedte, hoogte) = doelmaat(foto.width, foto.height, AUTO_ZIJDE)
        val klein = Bitmap.createScaledBitmap(foto, breedte, hoogte, true)
        val pixels = IntArray(breedte * hoogte)
        klein.getPixels(pixels, 0, breedte, 0, 0, breedte, hoogte)
        if (klein !== foto) klein.recycle()
        return bepaalAuto(pixels)
    }

    fun zetModus(nieuw: BewerkModus) {
        _modus.value = nieuw
        if (nieuw == BewerkModus.BIJSNIJDEN) {
            hertekenAlsGeometrieVeranderde(_staat.value.live)
        }
    }

    fun draaiRechts() {
        _staat.update { it.pasLiveAan { b -> b.draaiRechts() }.legVast() }
        hertekenAlsGeometrieVeranderde(_staat.value.live)
    }

    fun spiegel() {
        _staat.update { it.pasLiveAan { b -> b.spiegel() }.legVast() }
        hertekenAlsGeometrieVeranderde(_staat.value.live)
    }

    fun zetHoek(waarde: Float) {
        val afgerond = rondHoekAf(waarde)
        _staat.update { it.pasLiveAan { b -> b.copy(hoek = afgerond) } }
    }

    fun zetUitsnede(uitsnede: Uitsnede) {
        val genormaliseerd = normaliseerUitsnede(uitsnede)
        if (uitsnedeGelijk(_staat.value.live.uitsnede, genormaliseerd)) return
        _staat.update { it.pasLiveAan { b -> b.copy(uitsnede = genormaliseerd) }.legVast() }
        hertekenAlsGeometrieVeranderde(_staat.value.live)
    }

    fun legVast() {
        _staat.update { it.legVast() }
        hertekenAlsGeometrieVeranderde(_staat.value.live)
    }

    fun ongedaan() {
        _staat.update { it.ongedaan() }
        hertekenAlsGeometrieVeranderde(_staat.value.live)
    }

    fun bewaar() {
        val item = mediaItem ?: return
        val huidig = _staat.value
        if (!huidig.heeftWijzigingen || _bewaarStatus.value == BewaarStatus.BEZIG || _bewaarStatus.value == BewaarStatus.KLAAR) return
        _staat.update { it.copy(bevestigSluiten = false) }
        _bewaarStatus.value = BewaarStatus.BEZIG
        viewModelScope.launch {
            _bewaarStatus.value = try {
                bewaarKopie(getApplication(), item, huidig.live)
                BewaarStatus.KLAAR
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                BewaarStatus.MISLUKT
            } catch (_: OutOfMemoryError) {
                BewaarStatus.MISLUKT
            }
        }
    }

    fun blijfBewerken() {
        _staat.update { it.copy(bevestigSluiten = false) }
    }

    fun probeerTerug(): Boolean {
        var magSluiten = false
        _staat.update { huidig ->
            val (nieuw, sluiten) = huidig.probeerTerug()
            magSluiten = sluiten
            nieuw
        }
        return magSluiten
    }

    private fun hertekenAlsGeometrieVeranderde(bewerking: Bewerking) {
        val bron = _bronVoorbeeld.value ?: return
        val geometrie = bewerking.zonderKleur()
        val wilBijsnijd = _modus.value == BewerkModus.BIJSNIJDEN || _bijsnijdVoorbeeld.value != null
        val bijsnijdBewerking = bewerking.copy(uitsnede = Uitsnede())
        val basisBewerking = bewerking.copy(hoek = 0f, uitsnede = Uitsnede())

        val tekenVoorbeeld = geometrie != getekendeGeometrie
        val tekenBijsnijd = wilBijsnijd && bijsnijdBewerking != _getekendBijsnijden.value
        val tekenBasis = wilBijsnijd &&
            basisBewerking != bijsnijdBewerking &&
            basisBewerking != getekendeRechtzetBasis
        val hergebruikBasis = wilBijsnijd &&
            basisBewerking == bijsnijdBewerking &&
            (tekenBijsnijd || basisBewerking != getekendeRechtzetBasis)

        if (!tekenVoorbeeld && !tekenBijsnijd && !tekenBasis && !hergebruikBasis) return

        tekenTaak?.cancel()
        tekenTaak = viewModelScope.launch {
            if (tekenVoorbeeld) {
                val nieuw = withContext(Dispatchers.Default) { teken(bron, geometrie) }
                getekendeGeometrie = geometrie
                _voorbeeld.value = nieuw
            }
            if (tekenBijsnijd) {
                val nieuwBijsnijd = withContext(Dispatchers.Default) { teken(bron, bijsnijdBewerking) }
                _getekendBijsnijden.value = bijsnijdBewerking
                _bijsnijdVoorbeeld.value = nieuwBijsnijd
                if (basisBewerking == bijsnijdBewerking) {
                    getekendeRechtzetBasis = basisBewerking
                    _rechtzetBasis.value = nieuwBijsnijd
                }
            } else if (hergebruikBasis) {
                getekendeRechtzetBasis = basisBewerking
                _rechtzetBasis.value = _bijsnijdVoorbeeld.value
            }
            if (tekenBasis) {
                val nieuweBasis = withContext(Dispatchers.Default) { teken(bron, basisBewerking) }
                getekendeRechtzetBasis = basisBewerking
                _rechtzetBasis.value = nieuweBasis
            }
        }
    }

    private companion object {
        const val MAX_VOORBEELD_ZIJDE = 2048
    }
}
