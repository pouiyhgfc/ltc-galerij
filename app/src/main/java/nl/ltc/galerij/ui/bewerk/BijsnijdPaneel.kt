package nl.ltc.galerij.ui.bewerk

import android.graphics.Bitmap
import android.graphics.Rect
import androidx.annotation.DrawableRes
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.canhub.cropper.CropImageOptions
import com.canhub.cropper.CropImageView
import nl.ltc.galerij.R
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
                    val kaderKleur = LtcKleuren.tekst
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
                        val dichtheid = context.resources.displayMetrics.density
                        CropImageView(context).apply {
                            setImageCropOptions(
                                CropImageOptions(
                                    guidelines = CropImageView.Guidelines.ON,
                                    autoZoomEnabled = false,
                                    showProgressBar = false,
                                    initialCropWindowPaddingRatio = 0f,
                                    borderLineThickness = 1f * dichtheid,
                                    borderCornerThickness = 4f * dichtheid,
                                    borderCornerOffset = 0f,
                                    borderCornerLength = 22f * dichtheid,
                                    guidelinesThickness = 1f * dichtheid,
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

/** Verhoudingen links, draaien en spiegelen rechts. */
@Composable
internal fun BijsnijdKnoppen(
    isStaand: Boolean,
    verhouding: Verhouding,
    actief: Boolean,
    onDraaiRechts: () -> Unit,
    onSpiegel: () -> Unit,
    onVerhouding: (Verhouding) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp),
    ) {
        Verhouding.entries.forEach { keuze ->
            val geselecteerd = keuze == verhouding
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .weight(1f)
                    .height(44.dp)
                    .clip(CircleShape)
                    .background(if (geselecteerd) LtcKleuren.lijn else LtcKleuren.vlak0)
                    .selectable(
                        selected = geselecteerd,
                        enabled = actief,
                        role = Role.RadioButton,
                        onClick = { onVerhouding(keuze) },
                    ),
            ) {
                Text(
                    text = keuze.label(isStaand),
                    style = MaterialTheme.typography.labelLarge,
                    color = if (geselecteerd) LtcKleuren.accent else LtcKleuren.tekst,
                    maxLines = 1,
                )
            }
        }
        Spacer(modifier = Modifier.width(8.dp))
        RondeKnop("Kwartslag draaien", R.drawable.ic_draaien, actief, onDraaiRechts)
        Spacer(modifier = Modifier.width(6.dp))
        RondeKnop("Spiegelen", R.drawable.ic_spiegelen, actief, onSpiegel)
    }
}

@Composable
private fun RondeKnop(naam: String, @DrawableRes icoon: Int, actief: Boolean, onClick: () -> Unit) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(48.dp)
            .clip(CircleShape)
            .background(LtcKleuren.vlak3)
            .clickable(enabled = actief, role = Role.Button, onClick = onClick),
    ) {
        Icon(
            painter = painterResource(icoon),
            contentDescription = naam,
            tint = LtcKleuren.tekst,
            modifier = Modifier.size(24.dp),
        )
    }
}
