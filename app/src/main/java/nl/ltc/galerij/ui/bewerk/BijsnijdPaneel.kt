package nl.ltc.galerij.ui.bewerk

import android.graphics.Bitmap
import android.graphics.Rect
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.canhub.cropper.CropImageOptions
import com.canhub.cropper.CropImageView
import nl.ltc.galerij.bewerk.Bewerking
import nl.ltc.galerij.bewerk.Uitsnede
import nl.ltc.galerij.bewerk.zoomVoorHoek
import nl.ltc.galerij.ui.theme.LtcKleuren

private class CropperStaatHouder {
    var negeerKaderMelding: Boolean = false
    var laatsteBitmap: Bitmap? = null
    var laatsteUitsnede: Uitsnede? = null
    var laatsteVerhouding: Pair<Int, Int>? = null
    var verhoudingGezet: Boolean = false
}

@Composable
internal fun BijsnijdVlak(
    bijsnijdVoorbeeld: Bitmap?,
    rechtzetBasis: Bitmap?,
    bewerking: Bewerking,
    isRechtzettenBezig: Boolean,
    verhouding: Verhouding,
    bezig: Boolean,
    fout: String?,
    onUitsnede: (Uitsnede) -> Unit,
    modifier: Modifier = Modifier,
) {
    val actueleOnUitsnede by rememberUpdatedState(onUitsnede)

    val randKleur = LtcKleuren.tekst.copy(alpha = 0.85f).toArgb()
    val hoekKleur = LtcKleuren.accent.toArgb()
    val lijnKleur = LtcKleuren.tekst.copy(alpha = 0.35f).toArgb()
    val schaduwKleur = LtcKleuren.vlak0.copy(alpha = 0.65f).toArgb()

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
            isRechtzettenBezig -> {
                val basis = rechtzetBasis ?: bijsnijdVoorbeeld
                if (basis == null) {
                    CircularProgressIndicator(color = LtcKleuren.accent)
                } else {
                    val imageBitmap = remember(basis) { basis.asImageBitmap() }
                    val zoom = zoomVoorHoek(basis.width, basis.height, bewerking.hoek)
                    val kaderNorm = normaliseerUitsnede(bewerking.uitsnede)
                    val dimKleur = LtcKleuren.vlak0.copy(alpha = 0.55f)
                    val kaderKleur = LtcKleuren.accent
                    Box(
                        modifier = Modifier
                            .aspectRatio(basis.width.toFloat() / basis.height.toFloat())
                            .clipToBounds(),
                    ) {
                        Image(
                            bitmap = imageBitmap,
                            contentDescription = "Voorbeeld bij rechtzetten",
                            contentScale = ContentScale.FillBounds,
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer {
                                    rotationZ = bewerking.hoek
                                    scaleX = zoom
                                    scaleY = zoom
                                },
                        )
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val l = kaderNorm.links * size.width
                            val t = kaderNorm.boven * size.height
                            val r = kaderNorm.rechts * size.width
                            val b = kaderNorm.onder * size.height
                            if (t > 0f) drawRect(dimKleur, Offset.Zero, Size(size.width, t))
                            if (b < size.height) drawRect(dimKleur, Offset(0f, b), Size(size.width, size.height - b))
                            if (l > 0f && b > t) drawRect(dimKleur, Offset(0f, t), Size(l, b - t))
                            if (r < size.width && b > t) drawRect(dimKleur, Offset(r, t), Size(size.width - r, b - t))
                            drawRect(
                                color = kaderKleur,
                                topLeft = Offset(l, t),
                                size = Size(r - l, b - t),
                                style = Stroke(width = 2.dp.toPx()),
                            )
                        }
                    }
                }
            }
            bijsnijdVoorbeeld == null -> {
                CircularProgressIndicator(color = LtcKleuren.accent)
            }
            else -> {
                val staatHouder = remember { CropperStaatHouder() }
                AndroidView(
                    modifier = Modifier.fillMaxSize(),
                    factory = { context ->
                        CropImageView(context).apply {
                            setImageCropOptions(
                                CropImageOptions(
                                    guidelines = CropImageView.Guidelines.ON,
                                    autoZoomEnabled = false,
                                    showProgressBar = false,
                                    initialCropWindowPaddingRatio = 0f,
                                    borderLineColor = randKleur,
                                    borderCornerColor = hoekKleur,
                                    guidelinesColor = lijnKleur,
                                    backgroundColor = schaduwKleur,
                                ),
                            )
                            setOnSetCropOverlayReleasedListener { rect ->
                                if (staatHouder.negeerKaderMelding || rect == null) return@setOnSetCropOverlayReleasedListener
                                val bitmap = staatHouder.laatsteBitmap ?: return@setOnSetCropOverlayReleasedListener
                                val nieuw = rectNaarUitsnede(
                                    linksPx = rect.left,
                                    bovenPx = rect.top,
                                    rechtsPx = rect.right,
                                    onderPx = rect.bottom,
                                    breedte = bitmap.width,
                                    hoogte = bitmap.height,
                                )
                                staatHouder.laatsteUitsnede = nieuw
                                actueleOnUitsnede(nieuw)
                            }
                        }
                    },
                    update = { view ->
                        val isStaand = bijsnijdVoorbeeld.height > bijsnijdVoorbeeld.width
                        val verhoudingPaar = verhouding.verhoudingVoor(isStaand)
                        val normUitsnede = normaliseerUitsnede(bewerking.uitsnede)
                        val bitmapGewijzigd = bijsnijdVoorbeeld !== staatHouder.laatsteBitmap
                        val verhoudingGewijzigd = !staatHouder.verhoudingGezet || verhoudingPaar != staatHouder.laatsteVerhouding
                        val uitsnedeGewijzigd = staatHouder.laatsteUitsnede == null ||
                            !uitsnedeGelijk(normUitsnede, staatHouder.laatsteUitsnede!!)

                        if (!bitmapGewijzigd && !verhoudingGewijzigd && !uitsnedeGewijzigd) {
                            return@AndroidView
                        }

                        staatHouder.negeerKaderMelding = true
                        try {
                            if (bitmapGewijzigd) {
                                staatHouder.laatsteBitmap = bijsnijdVoorbeeld
                                view.setImageBitmap(bijsnijdVoorbeeld)
                            }
                            if (bitmapGewijzigd || verhoudingGewijzigd) {
                                if (verhoudingPaar == null) {
                                    view.clearAspectRatio()
                                } else {
                                    view.setAspectRatio(verhoudingPaar.first, verhoudingPaar.second)
                                }
                                staatHouder.laatsteVerhouding = verhoudingPaar
                                staatHouder.verhoudingGezet = true
                            }
                            if (bitmapGewijzigd || uitsnedeGewijzigd || verhoudingGewijzigd) {
                                val waarden = uitsnedeNaarRectWaarden(
                                    uitsnede = normUitsnede,
                                    breedte = bijsnijdVoorbeeld.width,
                                    hoogte = bijsnijdVoorbeeld.height,
                                )
                                view.cropRect = Rect(waarden[0], waarden[1], waarden[2], waarden[3])
                                staatHouder.laatsteUitsnede = normUitsnede
                            }
                        } finally {
                            staatHouder.negeerKaderMelding = false
                        }
                    },
                )
            }
        }
    }
}

@Composable
internal fun BijsnijdBediening(
    hoek: Float,
    isStaand: Boolean,
    verhouding: Verhouding,
    actief: Boolean,
    onHoek: (Float) -> Unit,
    onRechtzettenKlaar: () -> Unit,
    onDraaiRechts: () -> Unit,
    onSpiegel: () -> Unit,
    onVerhouding: (Verhouding) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier.padding(horizontal = 16.dp, vertical = 10.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                text = "Rechtzetten",
                style = MaterialTheme.typography.bodyMedium,
                color = LtcKleuren.tekst,
                modifier = Modifier.width(88.dp),
            )
            Slider(
                value = hoek,
                onValueChange = onHoek,
                onValueChangeFinished = onRechtzettenKlaar,
                valueRange = -45f..45f,
                steps = 179,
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
            Text(
                text = formatteerHoek(hoek),
                style = MaterialTheme.typography.labelMedium,
                color = LtcKleuren.neutraal,
                textAlign = TextAlign.End,
                modifier = Modifier.width(46.dp),
            )
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            OutlinedButton(
                onClick = onDraaiRechts,
                enabled = actief,
                border = BorderStroke(1.dp, LtcKleuren.lijn),
                colors = ButtonDefaults.outlinedButtonColors(
                    contentColor = LtcKleuren.tekst,
                    disabledContentColor = LtcKleuren.neutraal.copy(alpha = 0.4f),
                ),
                modifier = Modifier.weight(1f),
            ) {
                Text("Draaien")
            }
            OutlinedButton(
                onClick = onSpiegel,
                enabled = actief,
                border = BorderStroke(1.dp, LtcKleuren.lijn),
                colors = ButtonDefaults.outlinedButtonColors(
                    contentColor = LtcKleuren.tekst,
                    disabledContentColor = LtcKleuren.neutraal.copy(alpha = 0.4f),
                ),
                modifier = Modifier.weight(1f),
            ) {
                Text("Spiegelen")
            }
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
        ) {
            Verhouding.entries.forEach { keuze ->
                val geselecteerd = keuze == verhouding
                OutlinedButton(
                    onClick = { onVerhouding(keuze) },
                    enabled = actief,
                    border = BorderStroke(1.dp, if (geselecteerd) LtcKleuren.accent else LtcKleuren.lijn),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = if (geselecteerd) LtcKleuren.vlak3 else LtcKleuren.vlak1,
                        contentColor = if (geselecteerd) LtcKleuren.accent else LtcKleuren.neutraal,
                        disabledContentColor = LtcKleuren.neutraal.copy(alpha = 0.4f),
                    ),
                ) {
                    Text(keuze.label(isStaand))
                }
            }
        }
    }
}
