package nl.ltc.galerij.ui.bewerk

import android.graphics.Bitmap
import androidx.annotation.DrawableRes
import androidx.annotation.OptIn
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import nl.ltc.galerij.R
import nl.ltc.galerij.bewerk.Knip
import nl.ltc.galerij.bewerk.eind
import nl.ltc.galerij.bewerk.knipTijd
import nl.ltc.galerij.bewerk.zetBegin
import nl.ltc.galerij.bewerk.zetEind
import nl.ltc.galerij.ui.theme.LtcKleuren
import kotlin.math.abs
import kotlin.math.min

private const val STAPJE_MS = 100L
/** ruim van de schermrand: daar is slepen "terug" */
private val RAND = 48.dp
private val GREEP = 16.dp

/** Begin en eind kiezen: slepen aan de strook, en fijn bijstellen met de pijltjes. */
@OptIn(UnstableApi::class)
@Composable
internal fun KnipPaneel(
    speler: ExoPlayer?,
    beelden: List<Bitmap?>,
    duurMs: Long,
    knip: Knip,
    actief: Boolean,
    onKnip: (Knip) -> Unit,
    onKlaar: () -> Unit,
    onGeluid: () -> Unit,
    onAlsFoto: () -> Unit,
    knoppenHoogte: Dp,
) {
    fun stap(nieuw: Knip, toon: Long) {
        speler?.pause()
        speler?.seekTo(toon)
        onKnip(nieuw)
        onKlaar()
    }

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp),
        ) {
            val eind = knip.eind(duurMs)
            Bijstellen("Begin", knip.beginMs, actief) { verschil ->
                val nieuw = knip.zetBegin(knip.beginMs + verschil, duurMs)
                stap(nieuw, nieuw.beginMs)
            }
            Spacer(modifier = Modifier.weight(1f))
            Bijstellen("Eind", eind, actief) { verschil ->
                val nieuw = knip.zetEind(eind + verschil, duurMs)
                stap(nieuw, nieuw.eind(duurMs))
            }
        }
        FilmStrook(
            speler = speler,
            beelden = beelden,
            duurMs = duurMs,
            knip = knip,
            actief = actief,
            onKnip = onKnip,
            onKlaar = onKlaar,
        )
        Row(
            horizontalArrangement = Arrangement.spacedBy(24.dp, Alignment.CenterHorizontally),
            modifier = Modifier
                .fillMaxWidth()
                .height(knoppenHoogte),
        ) {
            RondeKnop(
                label = if (knip.geluid) "Geluid aan" else "Geluid uit",
                icoon = if (knip.geluid) R.drawable.ic_geluid else R.drawable.ic_geluid_uit,
                isGewijzigd = !knip.geluid,
                actief = actief,
                onClick = onGeluid,
            )
            RondeKnop("Als foto", R.drawable.ic_foto, isGewijzigd = false, actief = actief) {
                speler?.pause()
                onAlsFoto()
            }
        }
    }
}

@Composable
private fun Bijstellen(naam: String, ms: Long, actief: Boolean, onStap: (Long) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Pijltje("‹", "$naam eerder", actief) { onStap(-STAPJE_MS) }
        Text(
            text = knipTijd(ms),
            style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
            color = LtcKleuren.tekst,
            textAlign = TextAlign.Center,
            modifier = Modifier.widthIn(min = 60.dp),
        )
        Pijltje("›", "$naam later", actief) { onStap(STAPJE_MS) }
    }
}

@Composable
private fun Pijltje(teken: String, uitleg: String, actief: Boolean, onClick: () -> Unit) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(48.dp)
            .clip(CircleShape)
            .clickable(enabled = actief, role = Role.Button, onClick = onClick)
            .semantics { contentDescription = uitleg },
    ) {
        Text(text = teken, style = MaterialTheme.typography.headlineSmall, color = LtcKleuren.neutraal)
    }
}

@Composable
private fun RondeKnop(label: String, @DrawableRes icoon: Int, isGewijzigd: Boolean, actief: Boolean, onClick: () -> Unit) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterVertically),
        modifier = Modifier
            .width(86.dp)
            .fillMaxHeight()
            .clip(RoundedCornerShape(16.dp))
            .clickable(enabled = actief, role = Role.Button, onClick = onClick),
    ) {
        val kleur = if (isGewijzigd) LtcKleuren.accent else LtcKleuren.tekst
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(48.dp)
                .background(LtcKleuren.vlak3, CircleShape),
        ) {
            Icon(painter = painterResource(icoon), contentDescription = null, tint = kleur, modifier = Modifier.size(24.dp))
        }
        Text(text = label, style = MaterialTheme.typography.labelMedium, color = kleur)
    }
}

private enum class Sleept { BEGIN, EIND, PLEK }

@OptIn(UnstableApi::class)
@Composable
private fun FilmStrook(
    speler: ExoPlayer?,
    beelden: List<Bitmap?>,
    duurMs: Long,
    knip: Knip,
    actief: Boolean,
    onKnip: (Knip) -> Unit,
    onKlaar: () -> Unit,
) {
    val huidig by rememberUpdatedState(knip)
    val zet by rememberUpdatedState(onKnip)
    val klaar by rememberUpdatedState(onKlaar)
    var positie by remember { mutableLongStateOf(0L) }

    LaunchedEffect(speler) {
        while (speler != null) withFrameMillis { positie = speler.currentPosition }
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(60.dp)
            // op telefoons die ernaar luisteren mag je ook vlak bij de rand slepen
            .systemGestureExclusion()
            .semantics { contentDescription = "Filmstrook" }
            .pointerInput(speler, duurMs, actief) {
                if (!actief || speler == null || duurMs <= 0L) return@pointerInput
                val rand = RAND.toPx()
                val breed = size.width - 2 * rand
                fun x(ms: Long) = rand + breed * ms / duurMs
                fun ms(x: Float) = ((x - rand) / breed * duurMs).toLong().coerceIn(0L, duurMs)
                awaitEachGesture {
                    val neer = awaitFirstDown()
                    neer.consume()
                    val begin = x(huidig.beginMs)
                    val eind = x(huidig.eind(duurMs))
                    val naarBegin = abs(neer.position.x - (begin - GREEP.toPx() / 2))
                    val naarEind = abs(neer.position.x - (eind + GREEP.toPx() / 2))
                    val sleept = when {
                        min(naarBegin, naarEind) > 26.dp.toPx() -> Sleept.PLEK
                        naarBegin <= naarEind -> Sleept.BEGIN
                        else -> Sleept.EIND
                    }
                    // het greepje springt niet naar de vinger toe
                    val verschil = when (sleept) {
                        Sleept.BEGIN -> neer.position.x - begin
                        Sleept.EIND -> neer.position.x - eind
                        Sleept.PLEK -> 0f
                    }

                    fun naar(vinger: Float) {
                        val doel = ms(vinger - verschil)
                        val toon = when (sleept) {
                            Sleept.BEGIN -> huidig.zetBegin(doel, duurMs).also { zet(it) }.beginMs
                            Sleept.EIND -> huidig.zetEind(doel, duurMs).also { zet(it) }.eind(duurMs)
                            Sleept.PLEK -> doel
                        }
                        speler.seekTo(toon)
                    }

                    speler.pause()
                    speler.setScrubbingModeEnabled(true)
                    try {
                        if (sleept == Sleept.PLEK) naar(neer.position.x)
                        drag(neer.id) { vinger ->
                            vinger.consume()
                            naar(vinger.position.x)
                        }
                    } finally {
                        speler.setScrubbingModeEnabled(false)
                        if (sleept != Sleept.PLEK) klaar()
                    }
                }
            },
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = RAND)
                .background(LtcKleuren.vlak3),
        ) {
            beelden.forEach { beeld ->
                val vak = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                if (beeld == null) {
                    Box(modifier = vak)
                } else {
                    Image(
                        bitmap = remember(beeld) { beeld.asImageBitmap() },
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = vak,
                    )
                }
            }
        }
        Canvas(modifier = Modifier.fillMaxSize()) {
            if (duurMs <= 0L) return@Canvas
            val rand = RAND.toPx()
            val breed = size.width - 2 * rand
            val greep = GREEP.toPx()
            val lijn = 3.dp.toPx()
            val begin = rand + breed * knip.beginMs / duurMs
            val eind = rand + breed * knip.eind(duurMs) / duurMs
            val weg = LtcKleuren.vlak0.copy(alpha = 0.7f)
            drawRect(weg, Offset(rand, 0f), Size(begin - rand, size.height))
            drawRect(weg, Offset(eind, 0f), Size(rand + breed - eind, size.height))
            drawRect(LtcKleuren.accent, Offset(begin, 0f), Size(eind - begin, lijn))
            drawRect(LtcKleuren.accent, Offset(begin, size.height - lijn), Size(eind - begin, lijn))
            for (links in listOf(begin - greep, eind)) {
                drawRoundRect(LtcKleuren.accent, Offset(links, 0f), Size(greep, size.height), CornerRadius(4.dp.toPx()))
                drawRoundRect(
                    LtcKleuren.vlak0,
                    Offset(links + greep / 2 - lijn / 2, size.height * 0.32f),
                    Size(lijn, size.height * 0.36f),
                    CornerRadius(lijn),
                )
            }
            val nu = (rand + breed * positie / duurMs).coerceIn(rand, rand + breed)
            drawRoundRect(LtcKleuren.tekst, Offset(nu - lijn / 2, -4.dp.toPx()), Size(lijn, size.height + 8.dp.toPx()), CornerRadius(lijn))
        }
    }
}
