package nl.ltc.galerij.ui.bewerk

import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.delay
import nl.ltc.galerij.R
import nl.ltc.galerij.bewerk.Bewerking
import nl.ltc.galerij.bewerk.kleurMatrix
import nl.ltc.galerij.ui.theme.LtcKleuren
import kotlin.math.roundToInt

@Composable
fun BewerkScherm(
    onTerug: () -> Unit,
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
    val isBewaren = bewaarStatus == BewaarStatus.BEZIG || bewaarStatus == BewaarStatus.KLAAR

    var verhouding by remember { mutableStateOf(Verhouding.VRIJ) }
    var isRechtzettenBezig by remember { mutableStateOf(false) }

    LaunchedEffect(staat.live.uitsnede, bijsnijdVoorbeeld) {
        val b = bijsnijdVoorbeeld ?: return@LaunchedEffect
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

    LaunchedEffect(bewaarStatus) {
        if (bewaarStatus == BewaarStatus.KLAAR) {
            delay(1200)
            onTerug()
        }
    }

    // Na loslaten van Rechtzetten het draaiende voorbeeld laten staan tot de nieuwe foto getekend is
    val wachtOpRechtzetten = getekendBijsnijden?.let {
        it.hoek != staat.live.hoek &&
            it.kwartslagen == staat.live.kwartslagen &&
            it.gespiegeld == staat.live.gespiegeld
    } ?: false

    BackHandler(enabled = staat.heeftWijzigingen || isBewaren) {
        verwerkTerug()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(LtcKleuren.vlak0),
    ) {
        Row(
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .background(LtcKleuren.vlak0)
                .statusBarsPadding()
                .padding(horizontal = 4.dp, vertical = 4.dp),
        ) {
            IconButton(onClick = verwerkTerug) {
                Icon(
                    painter = painterResource(R.drawable.ic_terug),
                    contentDescription = "Terug",
                    tint = LtcKleuren.tekst,
                )
            }
            Row(
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(
                    onClick = { viewModel.ongedaan() },
                    enabled = staat.kanOngedaan && !isBewaren,
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_ongedaan),
                        contentDescription = "Ongedaan maken",
                        tint = if (staat.kanOngedaan) {
                            LtcKleuren.tekst
                        } else {
                            LtcKleuren.neutraal.copy(alpha = 0.4f)
                        },
                    )
                }
                TextButton(
                    onClick = viewModel::bewaar,
                    enabled = staat.heeftWijzigingen && !bezig && fout == null && !isBewaren,
                    colors = ButtonDefaults.textButtonColors(
                        contentColor = LtcKleuren.accent,
                        disabledContentColor = LtcKleuren.neutraal.copy(alpha = 0.5f),
                    ),
                ) {
                    Text(text = if (bewaarStatus == BewaarStatus.BEZIG) "Bewaren…" else "Bewaren")
                }
            }
        }
        HorizontalDivider(color = LtcKleuren.lijn)

        val melding = when {
            bewaarStatus == BewaarStatus.KLAAR -> "Kopie bewaard in LTC Bewerkt"
            staat.bevestigSluiten -> "Niet bewaard. Tik nog eens op Terug om te sluiten."
            bewaarStatus == BewaarStatus.MISLUKT -> "Bewaren is mislukt. Je bewerking staat er nog."
            else -> null
        }
        if (melding != null) {
            Text(
                text = melding,
                style = MaterialTheme.typography.bodyMedium,
                color = LtcKleuren.accent,
                modifier = Modifier
                    .fillMaxWidth()
                    .background(LtcKleuren.vlak2)
                    .padding(horizontal = 16.dp, vertical = 8.dp),
            )
            HorizontalDivider(color = LtcKleuren.lijn)
        }

        val schuivenActief = !bezig && fout == null && !isBewaren
        val actieveBijsnijdBitmap = bijsnijdVoorbeeld ?: voorbeeld
        val isStaand = actieveBijsnijdBitmap != null && actieveBijsnijdBitmap.height > actieveBijsnijdBitmap.width
        BoxWithConstraints(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
        ) {
            val isLiggend = maxWidth > maxHeight
            if (isLiggend) {
                Row(modifier = Modifier.fillMaxSize()) {
                    if (modus == BewerkModus.LICHT_EN_KLEUR) {
                        FotoVlak(
                            bronVoorbeeld = bronVoorbeeld,
                            voorbeeld = voorbeeld,
                            bewerking = staat.live,
                            bezig = bezig,
                            fout = fout,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight(),
                        )
                        VerticalDivider(color = LtcKleuren.lijn)
                        SchuivenPaneel(
                            bewerking = staat.live,
                            actief = schuivenActief,
                            onLicht = viewModel::zetLicht,
                            onContrast = viewModel::zetContrast,
                            onKleur = viewModel::zetKleur,
                            onWarmte = viewModel::zetWarmte,
                            onKlaar = viewModel::legVast,
                            modifier = Modifier
                                .width(280.dp)
                                .fillMaxHeight()
                                .background(LtcKleuren.vlak1)
                                .verticalScroll(rememberScrollState()),
                        )
                    } else {
                        BijsnijdVlak(
                            bijsnijdVoorbeeld = bijsnijdVoorbeeld,
                            rechtzetBasis = rechtzetBasis,
                            bewerking = staat.live,
                            isRechtzettenBezig = isRechtzettenBezig || wachtOpRechtzetten,
                            verhouding = verhouding,
                            bezig = bezig,
                            fout = fout,
                            onUitsnede = viewModel::zetUitsnede,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight(),
                        )
                        VerticalDivider(color = LtcKleuren.lijn)
                        BijsnijdBediening(
                            hoek = staat.live.hoek,
                            isStaand = isStaand,
                            verhouding = verhouding,
                            actief = schuivenActief,
                            onHoek = {
                                isRechtzettenBezig = true
                                viewModel.zetHoek(it)
                            },
                            onRechtzettenKlaar = {
                                isRechtzettenBezig = false
                                viewModel.legVast()
                            },
                            onDraaiRechts = viewModel::draaiRechts,
                            onSpiegel = viewModel::spiegel,
                            onVerhouding = kiesVerhouding,
                            modifier = Modifier
                                .width(280.dp)
                                .fillMaxHeight()
                                .background(LtcKleuren.vlak1)
                                .verticalScroll(rememberScrollState()),
                        )
                    }
                }
            } else {
                Column(modifier = Modifier.fillMaxSize()) {
                    if (modus == BewerkModus.LICHT_EN_KLEUR) {
                        FotoVlak(
                            bronVoorbeeld = bronVoorbeeld,
                            voorbeeld = voorbeeld,
                            bewerking = staat.live,
                            bezig = bezig,
                            fout = fout,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth(),
                        )
                        HorizontalDivider(color = LtcKleuren.lijn)
                        SchuivenPaneel(
                            bewerking = staat.live,
                            actief = schuivenActief,
                            onLicht = viewModel::zetLicht,
                            onContrast = viewModel::zetContrast,
                            onKleur = viewModel::zetKleur,
                            onWarmte = viewModel::zetWarmte,
                            onKlaar = viewModel::legVast,
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(LtcKleuren.vlak1),
                        )
                    } else {
                        BijsnijdVlak(
                            bijsnijdVoorbeeld = bijsnijdVoorbeeld,
                            rechtzetBasis = rechtzetBasis,
                            bewerking = staat.live,
                            isRechtzettenBezig = isRechtzettenBezig || wachtOpRechtzetten,
                            verhouding = verhouding,
                            bezig = bezig,
                            fout = fout,
                            onUitsnede = viewModel::zetUitsnede,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth(),
                        )
                        HorizontalDivider(color = LtcKleuren.lijn)
                        BijsnijdBediening(
                            hoek = staat.live.hoek,
                            isStaand = isStaand,
                            verhouding = verhouding,
                            actief = schuivenActief,
                            onHoek = {
                                isRechtzettenBezig = true
                                viewModel.zetHoek(it)
                            },
                            onRechtzettenKlaar = {
                                isRechtzettenBezig = false
                                viewModel.legVast()
                            },
                            onDraaiRechts = viewModel::draaiRechts,
                            onSpiegel = viewModel::spiegel,
                            onVerhouding = kiesVerhouding,
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(LtcKleuren.vlak1),
                        )
                    }
                }
            }
        }

        HorizontalDivider(color = LtcKleuren.lijn)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(LtcKleuren.vlak1)
                .navigationBarsPadding()
                .padding(horizontal = 8.dp, vertical = 4.dp),
        ) {
            BewerkModus.entries.forEach { keuze ->
                val geselecteerd = keuze == modus
                TextButton(
                    onClick = {
                        isRechtzettenBezig = false
                        viewModel.zetModus(keuze)
                    },
                    colors = ButtonDefaults.textButtonColors(
                        contentColor = if (geselecteerd) LtcKleuren.accent else LtcKleuren.neutraal,
                    ),
                    modifier = Modifier.weight(1f),
                ) {
                    Text(text = keuze.label)
                }
            }
        }
    }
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
                Image(
                    bitmap = imageBitmap,
                    contentDescription = "Voorbeeld van foto",
                    contentScale = ContentScale.Fit,
                    colorFilter = kleurFilter,
                    modifier = Modifier
                        .fillMaxSize()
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
                    Text(
                        text = "Origineel",
                        style = MaterialTheme.typography.labelMedium,
                        color = LtcKleuren.tekst,
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .padding(top = 8.dp)
                            .background(LtcKleuren.vlak0.copy(alpha = 0.7f))
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun SchuivenPaneel(
    bewerking: Bewerking,
    actief: Boolean,
    onLicht: (Float) -> Unit,
    onContrast: (Float) -> Unit,
    onKleur: (Float) -> Unit,
    onWarmte: (Float) -> Unit,
    onKlaar: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(2.dp),
        modifier = modifier.padding(horizontal = 16.dp, vertical = 8.dp),
    ) {
        SchuifRij("Licht", bewerking.licht, actief, onLicht, onKlaar)
        SchuifRij("Contrast", bewerking.contrast, actief, onContrast, onKlaar)
        SchuifRij("Kleur", bewerking.kleur, actief, onKleur, onKlaar)
        SchuifRij("Warmte", bewerking.warmte, actief, onWarmte, onKlaar)
    }
}

@Composable
private fun SchuifRij(
    label: String,
    waarde: Float,
    actief: Boolean,
    onWaarde: (Float) -> Unit,
    onKlaar: () -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = LtcKleuren.tekst,
            modifier = Modifier.width(72.dp),
        )
        Slider(
            value = waarde,
            onValueChange = onWaarde,
            onValueChangeFinished = onKlaar,
            valueRange = -1f..1f,
            enabled = actief,
            colors = SliderDefaults.colors(
                thumbColor = LtcKleuren.accent,
                activeTrackColor = LtcKleuren.accent,
                inactiveTrackColor = LtcKleuren.lijn,
                disabledThumbColor = LtcKleuren.neutraal.copy(alpha = 0.4f),
                disabledActiveTrackColor = LtcKleuren.neutraal.copy(alpha = 0.4f),
                disabledInactiveTrackColor = LtcKleuren.lijn.copy(alpha = 0.5f),
            ),
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 4.dp),
        )
        val procent = (waarde * 100f).roundToInt()
        Text(
            text = if (procent > 0) "+$procent" else "$procent",
            style = MaterialTheme.typography.labelMedium,
            color = LtcKleuren.neutraal,
            textAlign = TextAlign.End,
            modifier = Modifier.width(38.dp),
        )
    }
}
