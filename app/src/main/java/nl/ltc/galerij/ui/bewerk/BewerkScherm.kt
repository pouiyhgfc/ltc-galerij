package nl.ltc.galerij.ui.bewerk

import android.graphics.Bitmap
import android.graphics.RuntimeShader
import androidx.activity.compose.BackHandler
import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import nl.ltc.galerij.R
import nl.ltc.galerij.bewerk.Bewerking
import nl.ltc.galerij.bewerk.TOON_SHADER
import nl.ltc.galerij.bewerk.heeftToon
import nl.ltc.galerij.bewerk.hooglichtKracht
import nl.ltc.galerij.bewerk.kleurMatrix
import nl.ltc.galerij.bewerk.schaduwKracht
import nl.ltc.galerij.ui.theme.LtcKleuren
import nl.ltc.galerij.ui.viewer.SchermAan

@Composable
fun BewerkScherm(
    onTerug: () -> Unit,
    onBewaard: (Long?) -> Unit,
) {
    val viewModel: BewerkViewModel = viewModel()
    val staat by viewModel.staat.collectAsState()
    val modus by viewModel.modus.collectAsState()
    val bronVoorbeeld by viewModel.bronVoorbeeld.collectAsState()
    val voorbeeld by viewModel.voorbeeld.collectAsState()
    val bijsnijdVoorbeeld by viewModel.bijsnijdVoorbeeld.collectAsState()
    val rechtzetBasis by viewModel.rechtzetBasis.collectAsState()
    val bezig by viewModel.bezig.collectAsState()
    val fout by viewModel.fout.collectAsState()
    val bewaarStatus by viewModel.bewaarStatus.collectAsState()
    val getekendBijsnijden by viewModel.getekendBijsnijden.collectAsState()
    val bewaarFout by viewModel.bewaarFout.collectAsState()
    val video by viewModel.video.collectAsState()
    val voortgang by viewModel.voortgang.collectAsState()
    val fotoMelding by viewModel.fotoMelding.collectAsState()
    val autoMelding by viewModel.autoMelding.collectAsState()
    val speler = rememberVideoSpeler(video)
    val isBewaren = bewaarStatus == BewaarStatus.BEZIG || bewaarStatus == BewaarStatus.KLAAR

    var verhouding by remember { mutableStateOf(Verhouding.VRIJ) }
    var isRechtzettenBezig by remember { mutableStateOf(false) }
    var knop by rememberSaveable { mutableStateOf(KleurKnop.LICHT) }

    LaunchedEffect(staat.live.uitsnede, bijsnijdVoorbeeld) {
        val b = bijsnijdVoorbeeld ?: return@LaunchedEffect
        // net gedraaid: wachten tot de foto ook gedraaid getekend is, anders klopt de verhouding even niet
        if (getekendBijsnijden?.kwartslagen != staat.live.kwartslagen) return@LaunchedEffect
        val isStaand = b.height > b.width
        if (verhouding != Verhouding.VRIJ &&
            !pastBijVerhouding(staat.live.uitsnede, b.width, b.height, verhouding, isStaand)
        ) {
            verhouding = Verhouding.VRIJ
        }
    }

    val kiesVerhouding: (Verhouding) -> Unit = { keuze ->
        verhouding = keuze
        val b = bijsnijdVoorbeeld
        if (b != null) {
            val isStaand = b.height > b.width
            val paar = keuze.verhoudingVoor(isStaand)
            if (paar != null) {
                viewModel.zetUitsnede(
                    berekenUitsnedeVoorVerhouding(b.width, b.height, paar.first, paar.second),
                )
            }
        }
    }

    val verwerkTerug: () -> Unit = {
        if (!isBewaren && viewModel.probeerTerug()) {
            onTerug()
        }
    }

    LaunchedEffect(bewaarStatus, modus) {
        if (bewaarStatus == BewaarStatus.BEZIG || modus == BewerkModus.BIJSNIJDEN) speler?.pause()
    }

    LaunchedEffect(bewaarStatus) {
        if (bewaarStatus == BewaarStatus.KLAAR) {
            // ondertussen de melding laten lezen
            val gelezen = launch { delay(900) }
            val kopie = viewModel.kopieInIndex()
            gelezen.join()
            onBewaard(kopie)
        }
    }

    // Na loslaten van Rechtzetten het draaiende voorbeeld laten staan tot de nieuwe foto getekend is
    val wachtOpRechtzetten = getekendBijsnijden?.let {
        it.hoek != staat.live.hoek &&
            it.kwartslagen == staat.live.kwartslagen &&
            it.gespiegeld == staat.live.gespiegeld
    } ?: false

    SchermAan(bewaarStatus == BewaarStatus.BEZIG)

    BackHandler(enabled = staat.heeftWijzigingen || isBewaren) {
        if (staat.bevestigSluiten) viewModel.blijfBewerken() else verwerkTerug()
    }

    val actief = !bezig && fout == null && !isBewaren
    val bijsnijdBitmap = bijsnijdVoorbeeld ?: voorbeeld
    val isStaand = bijsnijdBitmap != null && bijsnijdBitmap.height > bijsnijdBitmap.width
    val melding = when (bewaarStatus) {
        BewaarStatus.KLAAR -> "Kopie bewaard in LTC Bewerkt"
        BewaarStatus.MISLUKT -> autoMelding ?: bewaarFout
        BewaarStatus.BEZIG -> if (video != null) "Bewaren $voortgang%, houd de app open" else null
        BewaarStatus.NIET -> autoMelding ?: fotoMelding
    }

    val beeld: @Composable (Modifier) -> Unit = { modifier ->
        Box(modifier = modifier) {
            // de speler blijft onder het bijsnijden staan, anders moet hij steeds opnieuw beginnen
            if (video != null) {
                VideoVlak(
                    speler = speler,
                    stilBeeld = bronVoorbeeld,
                    bewerking = staat.live,
                    duurMs = video?.duurMs ?: 0L,
                    actief = actief && modus != BewerkModus.BIJSNIJDEN,
                    bezig = bezig,
                    fout = fout,
                    onPositie = { viewModel.positieMs = it },
                    modifier = Modifier.fillMaxSize(),
                )
            }
            if (modus == BewerkModus.LICHT_EN_KLEUR && video == null) {
                FotoVlak(
                    bronVoorbeeld = bronVoorbeeld,
                    voorbeeld = voorbeeld,
                    bewerking = staat.live,
                    bezig = bezig,
                    fout = fout,
                    modifier = Modifier.fillMaxSize(),
                )
            } else if (modus == BewerkModus.BIJSNIJDEN) {
                BijsnijdVlak(
                    bijsnijdVoorbeeld = bijsnijdVoorbeeld,
                    rechtzetBasis = rechtzetBasis,
                    bewerking = staat.live,
                    isRechtzettenBezig = isRechtzettenBezig || wachtOpRechtzetten,
                    verhouding = verhouding,
                    bezig = bezig,
                    fout = fout,
                    onUitsnede = viewModel::zetUitsnede,
                    modifier = Modifier.fillMaxSize(),
                )
            }
            if (melding != null) Melding(melding, Modifier.align(Alignment.TopCenter))
        }
    }

    val bediening: @Composable (Modifier) -> Unit = { modifier ->
        Column(modifier = modifier) {
            if (modus == BewerkModus.INKORTEN) {
                val filmBeelden by viewModel.filmBeelden.collectAsState()
                KnipPaneel(
                    speler = speler,
                    beelden = filmBeelden,
                    duurMs = video?.duurMs ?: 0L,
                    knip = staat.live.knip,
                    actief = actief,
                    onKnip = viewModel::zetKnip,
                    onKlaar = viewModel::legVast,
                    onGeluid = viewModel::wisselGeluid,
                    onAlsFoto = viewModel::bewaarBeeld,
                    knoppenHoogte = KNOPPEN_HOOGTE,
                )
            } else if (modus == BewerkModus.LICHT_EN_KLEUR) {
                val waarde = (staat.live.waardeVan(knop) * 100f).roundToInt().toFloat()
                Liniaal(
                    naam = knop.label,
                    waarde = waarde,
                    tekst = metTeken(waarde.roundToInt()),
                    schaal = Schaal.KLEUR,
                    actief = actief,
                    onWaarde = { nieuw ->
                        val fractie = nieuw / 100f
                        when (knop) {
                            KleurKnop.AUTO -> viewModel.zetAuto(fractie)
                            KleurKnop.LICHT -> viewModel.zetLicht(fractie)
                            KleurKnop.CONTRAST -> viewModel.zetContrast(fractie)
                            KleurKnop.SCHADUW -> viewModel.zetSchaduw(fractie)
                            KleurKnop.HOOGLICHT -> viewModel.zetHooglicht(fractie)
                            KleurKnop.KLEUR -> viewModel.zetKleur(fractie)
                            KleurKnop.WARMTE -> viewModel.zetWarmte(fractie)
                        }
                    },
                    onKlaar = viewModel::legVast,
                )
                KleurKnoppen(
                    gekozen = knop,
                    bewerking = staat.live,
                    onKies = {
                        // Auto werkt meteen; nog een keer tikken zet hem uit
                        if (it == KleurKnop.AUTO && actief && (knop == it || staat.live.auto == 0f)) viewModel.wisselAuto()
                        knop = it
                    },
                    modifier = Modifier.height(KNOPPEN_HOOGTE),
                )
            } else {
                Liniaal(
                    naam = "Rechtzetten",
                    waarde = staat.live.hoek,
                    tekst = formatteerHoek(staat.live.hoek),
                    schaal = Schaal.HOEK,
                    actief = actief,
                    onWaarde = {
                        isRechtzettenBezig = true
                        viewModel.zetHoek(it)
                    },
                    onKlaar = {
                        isRechtzettenBezig = false
                        viewModel.legVast()
                    },
                )
                BijsnijdKnoppen(
                    isStaand = isStaand,
                    verhouding = verhouding,
                    actief = actief,
                    onDraaiRechts = viewModel::draaiRechts,
                    onSpiegel = viewModel::spiegel,
                    onVerhouding = kiesVerhouding,
                    modifier = Modifier.height(KNOPPEN_HOOGTE),
                )
            }
            ModusKeuze(
                gekozen = modus,
                keuzes = if (video != null) BewerkModus.entries else BewerkModus.entries - BewerkModus.INKORTEN,
                onKies = {
                    isRechtzettenBezig = false
                    viewModel.zetModus(it)
                },
            )
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(LtcKleuren.vlak0),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding(),
        ) {
            BewerkBalk(
                kanOngedaan = staat.kanOngedaan && !isBewaren,
                kanBewaren = staat.heeftWijzigingen && actief,
                isBezigMetBewaren = bewaarStatus == BewaarStatus.BEZIG,
                onSluit = verwerkTerug,
                onOngedaan = viewModel::ongedaan,
                onBewaar = viewModel::bewaar,
                onStop = if (video != null) viewModel::stopBewaren else null,
            )
            BoxWithConstraints(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
            ) {
                if (maxWidth > maxHeight) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxSize()) {
                        beeld(
                            Modifier
                                .weight(1f)
                                .fillMaxHeight(),
                        )
                        bediening(Modifier.width(360.dp))
                    }
                } else {
                    Column(modifier = Modifier.fillMaxSize()) {
                        beeld(
                            Modifier
                                .weight(1f)
                                .fillMaxWidth(),
                        )
                        bediening(Modifier.fillMaxWidth())
                    }
                }
            }
        }

        if (staat.bevestigSluiten) {
            SluitVraag(onWeggooien = onTerug, onVerder = viewModel::blijfBewerken)
        }
    }
}

private val KNOPPEN_HOOGTE = 88.dp

enum class KleurKnop(val label: String, @param:DrawableRes val icoon: Int) {
    AUTO("Auto", R.drawable.ic_auto),
    LICHT("Licht", R.drawable.ic_licht),
    CONTRAST("Contrast", R.drawable.ic_contrast),
    SCHADUW("Schaduw", R.drawable.ic_schaduw),
    HOOGLICHT("Hooglicht", R.drawable.ic_hooglicht),
    KLEUR("Kleur", R.drawable.ic_kleur),
    WARMTE("Warmte", R.drawable.ic_warmte),
}

private fun Bewerking.waardeVan(knop: KleurKnop): Float = when (knop) {
    KleurKnop.AUTO -> auto
    KleurKnop.LICHT -> licht
    KleurKnop.CONTRAST -> contrast
    KleurKnop.SCHADUW -> schaduw
    KleurKnop.HOOGLICHT -> hooglicht
    KleurKnop.KLEUR -> kleur
    KleurKnop.WARMTE -> warmte
}

private fun metTeken(waarde: Int): String = if (waarde > 0) "+$waarde" else "$waarde"

@Composable
private fun BewerkBalk(
    kanOngedaan: Boolean,
    kanBewaren: Boolean,
    isBezigMetBewaren: Boolean,
    onSluit: () -> Unit,
    onOngedaan: () -> Unit,
    onBewaar: () -> Unit,
    onStop: (() -> Unit)?,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .height(56.dp)
            .padding(start = 6.dp, end = 12.dp),
    ) {
        IconButton(onClick = onSluit) {
            Icon(
                painter = painterResource(R.drawable.ic_sluiten),
                contentDescription = "Sluiten",
                tint = LtcKleuren.tekst,
            )
        }
        Spacer(modifier = Modifier.weight(1f))
        IconButton(onClick = onOngedaan, enabled = kanOngedaan) {
            Icon(
                painter = painterResource(R.drawable.ic_ongedaan),
                contentDescription = "Ongedaan maken",
                tint = if (kanOngedaan) LtcKleuren.tekst else LtcKleuren.neutraal.copy(alpha = 0.5f),
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        if (isBezigMetBewaren && onStop != null) {
            LtcKnop(tekst = "Stoppen", onClick = onStop, hoofd = false, modifier = Modifier.height(44.dp))
        } else {
            LtcKnop(
                tekst = if (isBezigMetBewaren) "Bewaren…" else "Bewaren",
                onClick = onBewaar,
                enabled = kanBewaren,
                modifier = Modifier.height(44.dp),
            )
        }
    }
}

/** Volle knop; oranje als [hoofd], anders grijs. */
@Composable
private fun LtcKnop(
    tekst: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    hoofd: Boolean = true,
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        shape = CircleShape,
        contentPadding = PaddingValues(horizontal = 20.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = if (hoofd) LtcKleuren.accent else LtcKleuren.lijn,
            contentColor = if (hoofd) LtcKleuren.vlak0 else LtcKleuren.tekst,
            disabledContainerColor = LtcKleuren.vlak3,
            disabledContentColor = LtcKleuren.neutraal,
        ),
        modifier = modifier,
    ) {
        Text(text = tekst, style = MaterialTheme.typography.labelLarge)
    }
}

@Composable
private fun KleurKnoppen(
    gekozen: KleurKnop,
    bewerking: Bewerking,
    onKies: (KleurKnop) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 10.dp),
    ) {
        KleurKnop.entries.forEach { knop ->
            val isGekozen = knop == gekozen
            val isGewijzigd = bewerking.waardeVan(knop) != 0f
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterVertically),
                modifier = Modifier
                    .width(74.dp)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(16.dp))
                    .selectable(selected = isGekozen, role = Role.Tab, onClick = { onKies(knop) }),
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(48.dp)
                        .background(if (isGekozen) LtcKleuren.accent else LtcKleuren.vlak3, CircleShape),
                ) {
                    Icon(
                        painter = painterResource(knop.icoon),
                        contentDescription = null,
                        tint = when {
                            isGekozen -> LtcKleuren.vlak0
                            isGewijzigd -> LtcKleuren.accent
                            else -> LtcKleuren.tekst
                        },
                        modifier = Modifier.size(24.dp),
                    )
                }
                Text(
                    text = knop.label,
                    style = MaterialTheme.typography.labelMedium,
                    color = if (isGekozen || isGewijzigd) LtcKleuren.accent else LtcKleuren.tekst,
                )
            }
        }
    }
}

@Composable
private fun ModusKeuze(gekozen: BewerkModus, keuzes: List<BewerkModus>, onKies: (BewerkModus) -> Unit) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp, bottom = 8.dp),
    ) {
        keuzes.forEach { keuze ->
            TextButton(
                onClick = { onKies(keuze) },
                colors = ButtonDefaults.textButtonColors(
                    contentColor = if (keuze == gekozen) LtcKleuren.accent else LtcKleuren.neutraal,
                ),
                modifier = Modifier.height(48.dp),
            ) {
                Text(text = keuze.label, style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

@Composable
internal fun Melding(tekst: String, modifier: Modifier = Modifier) {
    Text(
        text = tekst,
        style = MaterialTheme.typography.bodyMedium,
        color = LtcKleuren.tekst,
        modifier = modifier
            .padding(top = 20.dp)
            .background(LtcKleuren.vlak0, CircleShape)
            .padding(horizontal = 16.dp, vertical = 9.dp),
    )
}

/** Onderin, in plaats van de bediening. Naast het vlak tikken is verder bewerken. */
@Composable
private fun SluitVraag(onWeggooien: () -> Unit, onVerder: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(LtcKleuren.vlak0.copy(alpha = 0.5f))
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onVerder),
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(20.dp),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .background(LtcKleuren.vlak3, RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp))
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}
                .navigationBarsPadding()
                .padding(20.dp),
        ) {
            Text(
                text = "Deze bewerking is nog niet bewaard",
                style = MaterialTheme.typography.titleMedium,
                color = LtcKleuren.tekst,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                val knopMaat = Modifier
                    .weight(1f)
                    .height(52.dp)
                LtcKnop("Niet bewaren", onWeggooien, knopMaat, hoofd = false)
                LtcKnop("Verder bewerken", onVerder, knopMaat)
            }
        }
    }
}

/** Schaduw en hooglicht voor het voorbeeld; de bewaarde kopie rekent hetzelfde uit in pasToonToe. */
internal fun maakToonEffect(bewerking: Bewerking): android.graphics.RenderEffect {
    val shader = RuntimeShader(TOON_SHADER)
    shader.setFloatUniform("schaduw", schaduwKracht(bewerking.schaduw))
    shader.setFloatUniform("hooglicht", hooglichtKracht(bewerking.hooglicht))
    return android.graphics.RenderEffect.createRuntimeShaderEffect(shader, "beeld")
}

@Composable
private fun FotoVlak(
    bronVoorbeeld: Bitmap?,
    voorbeeld: Bitmap?,
    bewerking: Bewerking,
    bezig: Boolean,
    fout: String?,
    modifier: Modifier = Modifier,
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .background(LtcKleuren.vlak0)
            .padding(8.dp),
    ) {
        when {
            bezig -> {
                CircularProgressIndicator(color = LtcKleuren.accent)
            }
            fout != null -> {
                Text(
                    text = fout,
                    style = MaterialTheme.typography.bodyMedium,
                    color = LtcKleuren.neutraal,
                    textAlign = TextAlign.Center,
                )
            }
            voorbeeld != null -> {
                var toonOrigineel by remember { mutableStateOf(false) }
                val getoondeBitmap = if (toonOrigineel) (bronVoorbeeld ?: voorbeeld) else voorbeeld
                val imageBitmap = remember(getoondeBitmap) { getoondeBitmap.asImageBitmap() }
                val kleurFilter = remember(toonOrigineel, bewerking) {
                    if (toonOrigineel) {
                        null
                    } else {
                        ColorFilter.colorMatrix(ColorMatrix(bewerking.kleurMatrix()))
                    }
                }
                val toonEffect = remember(toonOrigineel, bewerking.schaduw, bewerking.hooglicht) {
                    if (toonOrigineel || !bewerking.heeftToon) null else maakToonEffect(bewerking).asComposeRenderEffect()
                }
                Image(
                    bitmap = imageBitmap,
                    contentDescription = "Voorbeeld van foto",
                    contentScale = ContentScale.Fit,
                    colorFilter = kleurFilter,
                    modifier = Modifier
                        .fillMaxSize()
                        // het effect trekt anders de rand van de foto door tot buiten het vlak
                        .clipToBounds()
                        .graphicsLayer { renderEffect = toonEffect }
                        .pointerInput(Unit) {
                            detectTapGestures(
                                onPress = {
                                    toonOrigineel = true
                                    try {
                                        tryAwaitRelease()
                                    } finally {
                                        toonOrigineel = false
                                    }
                                },
                            )
                        },
                )
                if (toonOrigineel) {
                    Melding("Origineel", Modifier.align(Alignment.TopCenter))
                }
            }
        }
    }
}
