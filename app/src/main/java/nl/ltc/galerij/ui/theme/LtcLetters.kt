package nl.ltc.galerij.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import nl.ltc.galerij.R

@OptIn(ExperimentalTextApi::class)
private fun figtree(gewicht: FontWeight) = Font(
    resId = R.font.figtree,
    weight = gewicht,
    variationSettings = FontVariation.Settings(FontVariation.weight(gewicht.weight)),
)

/** Figtree (SIL Open Font License, zie assets/OFL-Figtree.txt). */
private val Figtree = FontFamily(
    figtree(FontWeight.Normal),
    figtree(FontWeight.Medium),
    figtree(FontWeight.SemiBold),
)

private fun TextStyle.ltc(gewicht: FontWeight? = null) =
    copy(fontFamily = Figtree, fontWeight = gewicht ?: fontWeight, letterSpacing = 0.sp)

internal val ltcLetters = Typography().run {
    Typography(
        displayLarge = displayLarge.ltc(),
        displayMedium = displayMedium.ltc(),
        displaySmall = displaySmall.ltc(),
        headlineLarge = headlineLarge.ltc(FontWeight.SemiBold),
        // schermtitel
        headlineMedium = headlineMedium.ltc(FontWeight.SemiBold).copy(fontSize = 30.sp, letterSpacing = (-0.4).sp),
        headlineSmall = headlineSmall.ltc(FontWeight.SemiBold),
        // maandkop
        titleLarge = titleLarge.ltc(FontWeight.SemiBold).copy(fontSize = 18.sp, lineHeight = 24.sp),
        titleMedium = titleMedium.ltc(FontWeight.SemiBold),
        titleSmall = titleSmall.ltc(FontWeight.SemiBold),
        bodyLarge = bodyLarge.ltc(),
        bodyMedium = bodyMedium.ltc(),
        bodySmall = bodySmall.ltc(),
        labelLarge = labelLarge.ltc(FontWeight.SemiBold),
        labelMedium = labelMedium.ltc(FontWeight.Medium).copy(fontSize = 13.sp),
        labelSmall = labelSmall.ltc(FontWeight.Medium),
    )
}
