package nl.ltc.galerij.ui.bewerk

import nl.ltc.galerij.bewerk.Uitsnede
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt

enum class BewerkModus(val label: String) {
    /** alleen bij video's */
    INKORTEN("Inkorten"),
    LICHT_EN_KLEUR("Licht en kleur"),
    BIJSNIJDEN("Bijsnijden"),
}

enum class Verhouding(val breed: Int, val hoog: Int) {
    VRIJ(0, 0),
    VIERKANT(1, 1),
    VIER_DRIE(4, 3),
    DRIE_TWEE(3, 2),
    ZESTIEN_NEGEN(16, 9),
}

fun Verhouding.verhoudingVoor(isStaand: Boolean): Pair<Int, Int>? = when (this) {
    Verhouding.VRIJ -> null
    Verhouding.VIERKANT -> 1 to 1
    else -> if (isStaand) hoog to breed else breed to hoog
}

fun Verhouding.label(isStaand: Boolean): String {
    val paar = verhoudingVoor(isStaand) ?: return "Vrij"
    return "${paar.first}:${paar.second}"
}

fun rondHoekAf(hoek: Float): Float {
    val geklemd = hoek.coerceIn(-45f, 45f)
    val afgerond = (geklemd * 2f).roundToInt() / 2f
    return if (afgerond == 0f) 0f else afgerond
}

fun formatteerHoek(hoek: Float): String {
    val afgerond = rondHoekAf(hoek)
    val tienden = (abs(afgerond) * 10f).roundToInt()
    val geheel = tienden / 10
    val decimaal = tienden % 10
    val teken = when {
        tienden == 0 -> ""
        afgerond > 0f -> "+"
        else -> "-"
    }
    return "$teken$geheel,$decimaal°"
}

fun normaliseerUitsnede(uitsnede: Uitsnede): Uitsnede {
    val links = uitsnede.links.coerceIn(0f, 1f)
    val boven = uitsnede.boven.coerceIn(0f, 1f)
    val rechts = uitsnede.rechts.coerceIn(links, 1f)
    val onder = uitsnede.onder.coerceIn(boven, 1f)
    if (rechts - links < 0.01f || onder - boven < 0.01f) {
        return Uitsnede()
    }
    return Uitsnede(links = links, boven = boven, rechts = rechts, onder = onder)
}

fun rectNaarUitsnede(
    linksPx: Int,
    bovenPx: Int,
    rechtsPx: Int,
    onderPx: Int,
    breedte: Int,
    hoogte: Int,
): Uitsnede {
    if (breedte <= 0 || hoogte <= 0) return Uitsnede()
    return normaliseerUitsnede(
        Uitsnede(
            links = linksPx.toFloat() / breedte.toFloat(),
            boven = bovenPx.toFloat() / hoogte.toFloat(),
            rechts = rechtsPx.toFloat() / breedte.toFloat(),
            onder = onderPx.toFloat() / hoogte.toFloat(),
        ),
    )
}

fun uitsnedeNaarRectWaarden(
    uitsnede: Uitsnede,
    breedte: Int,
    hoogte: Int,
): IntArray {
    if (breedte <= 0 || hoogte <= 0) return intArrayOf(0, 0, 1, 1)
    val norm = normaliseerUitsnede(uitsnede)
    val links = (norm.links * breedte).roundToInt().coerceIn(0, max(0, breedte - 1))
    val boven = (norm.boven * hoogte).roundToInt().coerceIn(0, max(0, hoogte - 1))
    val rechts = (norm.rechts * breedte).roundToInt().coerceIn(links + 1, breedte)
    val onder = (norm.onder * hoogte).roundToInt().coerceIn(boven + 1, hoogte)
    return intArrayOf(links, boven, rechts, onder)
}

fun uitsnedeGelijk(a: Uitsnede, b: Uitsnede, marge: Float = 0.002f): Boolean =
    abs(a.links - b.links) <= marge &&
        abs(a.boven - b.boven) <= marge &&
        abs(a.rechts - b.rechts) <= marge &&
        abs(a.onder - b.onder) <= marge

fun berekenUitsnedeVoorVerhouding(
    breedte: Int,
    hoogte: Int,
    verhoudingX: Int,
    verhoudingY: Int,
): Uitsnede {
    if (breedte <= 0 || hoogte <= 0 || verhoudingX <= 0 || verhoudingY <= 0) {
        return Uitsnede()
    }
    val beeldRatio = breedte.toFloat() / hoogte.toFloat()
    val doelRatio = verhoudingX.toFloat() / verhoudingY.toFloat()
    return if (beeldRatio > doelRatio) {
        val normB = (doelRatio / beeldRatio).coerceIn(0.01f, 1f)
        val margeX = (1f - normB) / 2f
        Uitsnede(links = margeX, boven = 0f, rechts = 1f - margeX, onder = 1f)
    } else {
        val normH = (beeldRatio / doelRatio).coerceIn(0.01f, 1f)
        val margeY = (1f - normH) / 2f
        Uitsnede(links = 0f, boven = margeY, rechts = 1f, onder = 1f - margeY)
    }
}

fun pastBijVerhouding(
    uitsnede: Uitsnede,
    breedte: Int,
    hoogte: Int,
    verhouding: Verhouding,
    isStaand: Boolean,
    marge: Float = 0.02f,
): Boolean {
    val paar = verhouding.verhoudingVoor(isStaand) ?: return true
    if (breedte <= 0 || hoogte <= 0) return true
    val pxB = (uitsnede.rechts - uitsnede.links) * breedte
    val pxH = (uitsnede.onder - uitsnede.boven) * hoogte
    if (pxB <= 0f || pxH <= 0f) return false
    val huidigRatio = pxB / pxH
    val doelRatio = paar.first.toFloat() / paar.second.toFloat()
    return abs(huidigRatio - doelRatio) / doelRatio <= marge
}
