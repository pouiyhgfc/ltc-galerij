package nl.ltc.galerij.ui.bewerk

import android.app.Application
import android.content.ContentUris
import android.graphics.Bitmap
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import nl.ltc.galerij.bewerk.AUTO_ZIJDE
import nl.ltc.galerij.bewerk.AutoWaarden
import nl.ltc.galerij.bewerk.Bewerking
import nl.ltc.galerij.bewerk.Geschiedenis
import nl.ltc.galerij.bewerk.Knip
import nl.ltc.galerij.bewerk.TeWeinigRuimte
import nl.ltc.galerij.bewerk.Uitsnede
import nl.ltc.galerij.bewerk.bewaarBeeldKopie
import nl.ltc.galerij.bewerk.bewaarKopie
import nl.ltc.galerij.bewerk.bewaarVideoKopie
import nl.ltc.galerij.bewerk.bepaalAuto
import nl.ltc.galerij.bewerk.doe
import nl.ltc.galerij.bewerk.doelmaat
import nl.ltc.galerij.bewerk.draaiRechts
import nl.ltc.galerij.bewerk.filmStrook
import nl.ltc.galerij.bewerk.isBewerkbaarMime
import nl.ltc.galerij.bewerk.laadFoto
import nl.ltc.galerij.bewerk.metAuto
import nl.ltc.galerij.bewerk.ongedaan
import nl.ltc.galerij.bewerk.spiegel
import nl.ltc.galerij.bewerk.teken
import nl.ltc.galerij.bewerk.videoBeeld
import nl.ltc.galerij.bewerk.zonderKleur
import nl.ltc.galerij.index.IndexDatabase
import nl.ltc.galerij.index.Indexeerder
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

    /** Eén tik op Auto: een stap, of helemaal niets als de foto al goed is. */
    fun autoAan(waarden: AutoWaarden): BewerkStaat =
        if (waarden.alGoed) this else pasLiveAan { it.metAuto(waarden, 1f) }.legVast()

    /** Bij sterkte 0 doen de waarden er niet toe; na Ongedaan kunnen ze ook weg zijn. */
    fun autoUit(): BewerkStaat = pasLiveAan { it.metAuto(AutoWaarden(), 0f) }.legVast()

    fun probeerTerug(): Pair<BewerkStaat, Boolean> =
        if (!heeftWijzigingen || bevestigSluiten) {
            copy(bevestigSluiten = false) to true
        } else {
            copy(bevestigSluiten = true) to false
        }
}

private const val INDEX_WACHT_MS = 4_000L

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

    private val _bewaarFout = MutableStateFlow("")
    val bewaarFout: StateFlow<String> = _bewaarFout.asStateFlow()

    /** de video die bewerkt wordt; null bij een foto */
    private val _video = MutableStateFlow<MediaItem?>(null)
    val video: StateFlow<MediaItem?> = _video.asStateFlow()

    private val _filmBeelden = MutableStateFlow<List<Bitmap?>>(List(FILM_BEELDEN) { null })
    val filmBeelden: StateFlow<List<Bitmap?>> = _filmBeelden.asStateFlow()

    /** hoe ver het bewaren van een video is, 0..100 */
    private val _voortgang = MutableStateFlow(0)
    val voortgang: StateFlow<Int> = _voortgang.asStateFlow()

    /** korte melding over een beeld dat als foto bewaard is */
    private val _fotoMelding = MutableStateFlow<String?>(null)
    val fotoMelding: StateFlow<String?> = _fotoMelding.asStateFlow()

    /** korte melding als Auto niets te verbeteren vindt */
    private val _autoMelding = MutableStateFlow<String?>(null)
    val autoMelding: StateFlow<String?> = _autoMelding.asStateFlow()

    /** waar de speler staat; het scherm houdt dit bij */
    var positieMs: Long = 0L

    private var beeldTaak: Job? = null
    private var bewaarTaak: Job? = null

    /** de bewerking die nu in [bijsnijdVoorbeeld] getekend is */
    private val _getekendBijsnijden = MutableStateFlow<Bewerking?>(null)
    val getekendBijsnijden: StateFlow<Bewerking?> = _getekendBijsnijden.asStateFlow()

    private var mediaItem: MediaItem? = null
    private var getekendeGeometrie: Bewerking? = null
    private var getekendeRechtzetBasis: Bewerking? = null
    private var tekenTaak: Job? = null
    private var autoMeldingTaak: Job? = null

    /** null zolang Auto niets gekozen heeft; dan doet de sterkteschuif ook niets */
    private var autoWaarden: AutoWaarden? = null

    init {
        viewModelScope.launch {
            val context = getApplication<Application>()
            val item = IndexDatabase.van(context).dao().item(mediaId)
            if (item == null || !(item.isVideo || isBewerkbaarMime(item.mime))) {
                _fout.value = "Foto kan niet worden geopend."
                _bezig.value = false
                return@launch
            }
            mediaItem = item
            if (item.isVideo) {
                _video.value = item
                _modus.value = BewerkModus.INKORTEN
            }
            try {
                val bron = if (item.isVideo) {
                    videoBeeld(context, item.uri, 0L, MAX_VIDEOBEELD_ZIJDE)
                } else {
                    laadFoto(context.contentResolver, item.uri, MAX_VOORBEELD_ZIJDE)
                }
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
                _fout.value = if (item.isVideo) "Deze video kan niet worden bewerkt." else "Foto kan niet worden geladen."
            } finally {
                _bezig.value = false
            }
            if (item.isVideo && _fout.value == null) laadFilmStrook(item)
        }
    }

    private suspend fun laadFilmStrook(item: MediaItem) {
        try {
            filmStrook(getApplication(), item.uri, item.duurMs ?: 0L, FILM_BEELDEN, FILM_ZIJDE) { plek, beeld ->
                _filmBeelden.update { al -> al.toMutableList().also { it[plek] = beeld } }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // zonder plaatjes werkt inkorten ook
        }
    }

    fun zetKnip(knip: Knip) {
        _staat.update { it.pasLiveAan { b -> b.copy(knip = knip) } }
    }

    fun wisselGeluid() {
        _staat.update { it.pasLiveAan { b -> b.copy(knip = b.knip.copy(geluid = !b.knip.geluid)) }.legVast() }
    }

    /** Bijsnijden gaat op het beeld waar de video nu staat. */
    private fun pakHuidigBeeld() {
        val item = _video.value ?: return
        beeldTaak?.cancel()
        beeldTaak = viewModelScope.launch {
            val beeld = try {
                videoBeeld(getApplication(), item.uri, positieMs, MAX_VIDEOBEELD_ZIJDE)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                return@launch
            }
            tekenTaak?.cancel()
            _bronVoorbeeld.value = beeld
            getekendeGeometrie = null
            getekendeRechtzetBasis = null
            _getekendBijsnijden.value = null
            hertekenAlsGeometrieVeranderde(_staat.value.live)
        }
    }

    /** Bewaart het getoonde beeld als foto; de video-bewerking gaat gewoon door. */
    fun bewaarBeeld() {
        val item = _video.value ?: return
        if (_fotoMelding.value != null) return
        val moment = positieMs
        viewModelScope.launch {
            _fotoMelding.value = "Foto bewaren…"
            _fotoMelding.value = try {
                bewaarBeeldKopie(getApplication(), item, _staat.value.live, moment)
                "Foto bewaard in LTC Bewerkt"
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                "Foto bewaren is mislukt"
            }
            delay(1_500)
            _fotoMelding.value = null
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

    /** Sterkte van de automatische verbetering; zet alle schuiven van Auto tegelijk. */
    fun zetAuto(sterkte: Float) {
        val waarden = autoWaarden ?: return
        val veilig = sterkte.coerceIn(0f, 1f)
        _staat.update { it.pasLiveAan { b -> b.metAuto(waarden, veilig) } }
    }

    /** Eén tik op Auto: aan, of weer uit. Is het beeld al goed, dan verandert er niets en komt er een melding. */
    fun wisselAuto() {
        val voorbeeld = _voorbeeld.value ?: return
        viewModelScope.launch {
            if (_staat.value.live.auto > 0f) {
                _staat.update { it.autoUit() }
            } else {
                // opnieuw kijken: na bijsnijden telt alleen wat er nog op staat
                val foto = _video.value?.let { huidigVideoBeeld(it) } ?: voorbeeld
                val waarden = withContext(Dispatchers.Default) { bekijk(foto) }
                autoWaarden = waarden.takeUnless { it.alGoed }
                _staat.update { it.autoAan(waarden) }
                if (waarden.alGoed) meldAlGoed()
            }
        }
    }

    private fun meldAlGoed() {
        autoMeldingTaak?.cancel()
        autoMeldingTaak = viewModelScope.launch {
            _autoMelding.value = if (_video.value != null) "Deze video is al goed" else "Deze foto is al goed"
            delay(1_500)
            _autoMelding.value = null
        }
    }

    private suspend fun huidigVideoBeeld(item: MediaItem): Bitmap? = try {
        val beeld = videoBeeld(getApplication(), item.uri, positieMs, MAX_VIDEOBEELD_ZIJDE)
        withContext(Dispatchers.Default) { teken(beeld, _staat.value.live.zonderKleur()) }
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        null
    }

    private fun bekijk(foto: Bitmap): AutoWaarden {
        val (breedte, hoogte) = doelmaat(foto.width, foto.height, AUTO_ZIJDE)
        val klein = Bitmap.createScaledBitmap(foto, breedte, hoogte, true)
        val pixels = IntArray(breedte * hoogte)
        klein.getPixels(pixels, 0, breedte, 0, 0, breedte, hoogte)
        if (klein !== foto) klein.recycle()
        return bepaalAuto(pixels, breedte, hoogte)
    }

    fun zetModus(nieuw: BewerkModus) {
        _modus.value = nieuw
        if (nieuw == BewerkModus.BIJSNIJDEN) {
            pakHuidigBeeld()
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
        _voortgang.value = 0
        bewaarTaak = viewModelScope.launch {
            _bewaarStatus.value = try {
                kopieId = ContentUris.parseId(
                    if (item.isVideo) {
                        bewaarVideoKopie(getApplication(), item, huidig.live) { _voortgang.value = it }
                    } else {
                        bewaarKopie(getApplication(), item, huidig.live)
                    },
                )
                BewaarStatus.KLAAR
            } catch (e: CancellationException) {
                throw e
            } catch (fout: Exception) {
                _bewaarFout.value = if (fout is TeWeinigRuimte) {
                    "Te weinig ruimte op je telefoon"
                } else {
                    "Bewaren is mislukt, je bewerking staat er nog"
                }
                BewaarStatus.MISLUKT
            } catch (_: OutOfMemoryError) {
                _bewaarFout.value = "Te weinig geheugen om dit te bewaren"
                BewaarStatus.MISLUKT
            }
        }
    }

    private var kopieId: Long? = null

    /** Wacht tot de bewaarde kopie in de index staat, zodat de viewer hem kan tonen; null als dat te lang duurt. */
    suspend fun kopieInIndex(): Long? {
        val id = kopieId ?: return null
        withTimeoutOrNull(INDEX_WACHT_MS) { Indexeerder.van(getApplication()).bijwerken() }
        return id.takeIf { IndexDatabase.van(getApplication()).dao().item(id) != null }
    }

    /** Alleen bij een video; het halve bestand wordt opgeruimd en de bewerking blijft staan. */
    fun stopBewaren() {
        if (_bewaarStatus.value != BewaarStatus.BEZIG) return
        bewaarTaak?.cancel()
        _bewaarStatus.value = BewaarStatus.NIET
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
        val bijsnijdBewerking = bewerking.copy(uitsnede = Uitsnede(), knip = Knip())
        val basisBewerking = bijsnijdBewerking.copy(hoek = 0f)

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
        const val MAX_VIDEOBEELD_ZIJDE = 1280
        const val FILM_BEELDEN = 10
        const val FILM_ZIJDE = 240
    }
}
