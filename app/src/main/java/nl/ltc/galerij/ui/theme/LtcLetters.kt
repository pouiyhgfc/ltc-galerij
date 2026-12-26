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

/** Licht op zwart oogt dunner dan het is: daarom begint gewone tekst bij Medium. Figtree (SIL Open Font License, zie assets/OFL-Figtree.txt). */
private val Figtree = FontFamily(
    figtree(FontWeight.Medium),
    figtree(FontWeight.SemiBold),
    figtree(FontWeight.Bold),
)

private fun TextStyle.ltc(gewicht: FontWeight = FontWeight.Medium) =
    copy(fontFamily = Figtree, fontWeight = gewicht, letterSpacing = 0.sp)

internal val ltcLetters = Typography().run {
    Typography(
        displayLarge = displayLarge.ltc(),
        displayMedium = displayMedium.ltc(),
        displaySmall = displaySmall.ltc(),
        headlineLarge = headlineLarge.ltc(FontWeight.Bold),
        // schermtitel
        headlineMedium = headlineMedium.ltc(FontWeight.Bold).copy(fontSize = 30.sp, letterSpacing = (-0.4).sp),
        headlineSmall = headlineSmall.ltc(FontWeight.Bold),
        // maandkop
        titleLarge = titleLarge.ltc(FontWeight.Bold).copy(fontSize = 18.sp, lineHeight = 24.sp),
        titleMedium = titleMedium.ltc(FontWeight.Bold),
        titleSmall = titleSmall.ltc(FontWeight.Bold),
        bodyLarge = bodyLarge.ltc(),
        bodyMedium = bodyMedium.ltc().copy(fontSize = 15.sp, lineHeight = 21.sp),
        bodySmall = bodySmall.ltc(),
        labelLarge = labelLarge.ltc(FontWeight.Bold),
        labelMedium = labelMedium.ltc(FontWeight.SemiBold).copy(fontSize = 13.sp),
        labelSmall = labelSmall.ltc(FontWeight.SemiBold),
    )
}
