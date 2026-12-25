package nl.ltc.galerij.bewerk

import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sin

/** Fracties 0..1 van het gedraaide, gespiegelde en rechtgezette beeld. */
data class Uitsnede(val links: Float = 0f, val boven: Float = 0f, val rechts: Float = 1f, val onder: Float = 1f)

/** Volgorde: kwartslagen → spiegelen → rechtzetten (met zoom) → uitsnede → kleur → schaduw en hooglicht. */
data class Bewerking(
    val kwartslagen: Int = 0,        // 0..3, met de klok mee
    val gespiegeld: Boolean = false, // links-rechts
    val hoek: Float = 0f,            // -45..45 graden
    val uitsnede: Uitsnede = Uitsnede(),
    val licht: Float = 0f,
    val contrast: Float = 0f,
    val kleur: Float = 0f,
    val warmte: Float = 0f,          // -1..1
    val schaduw: Float = 0f,         // -1..1, boven 0 maakt donkere delen lichter
    val hooglicht: Float = 0f,       // -1..1, onder 0 haalt tekening terug in lichte delen
    /** hoe sterk de automatische verbetering is toegepast, 0..1 */
    val auto: Float = 0f,
    /** alleen bij video's */
    val knip: Knip = Knip(),
)

val Bewerking.heeftKleur: Boolean get() = licht != 0f || contrast != 0f || kleur != 0f || warmte != 0f

/** Breedte en hoogte na draaien en bijsnijden. */
fun Bewerking.vormMaat(breedte: Int, hoogte: Int): Pair<Float, Float> {
    val gekanteld = kwartslagen % 2 != 0
    val b = if (gekanteld) hoogte else breedte
    val h = if (gekanteld) breedte else hoogte
    return (uitsnede.rechts - uitsnede.links) * b to (uitsnede.onder - uitsnede.boven) * h
}

/** Een video heeft altijd een even aantal pixels nodig. */
fun evenMaat(maat: Float): Int = max(2, (maat / 2f).roundToInt() * 2)

fun Bewerking.draaiRechts(): Bewerking {
    val stap = if (gespiegeld) -1 else 1
    val nieuwKw = ((kwartslagen + stap) % 4 + 4) % 4
    val nieuwUit = Uitsnede(
        links = 1f - uitsnede.onder,
        boven = uitsnede.links,
        rechts = 1f - uitsnede.boven,
        onder = uitsnede.rechts,
    )
    return copy(kwartslagen = nieuwKw, uitsnede = nieuwUit)
}

fun Bewerking.spiegel(): Bewerking {
    val nieuweHoek = if (hoek == 0f) 0f else -hoek
    val nieuwUit = Uitsnede(
        links = 1f - uitsnede.rechts,
        boven = uitsnede.boven,
        rechts = 1f - uitsnede.links,
        onder = uitsnede.onder,
    )
    return copy(gespiegeld = !gespiegeld, hoek = nieuweHoek, uitsnede = nieuwUit)
}

fun zoomVoorHoek(breedte: Int, hoogte: Int, hoek: Float): Float {
    if (breedte <= 0 || hoogte <= 0 || hoek == 0f) return 1f
    val rad = Math.toRadians(abs(hoek).toDouble())
    val verhouding = max(breedte.toDouble() / hoogte.toDouble(), hoogte.toDouble() / breedte.toDouble())
    return (cos(rad) + verhouding * sin(rad)).toFloat()
}

fun Bewerking.kleurMatrix(): FloatArray {
    // 1. Verzadiging (1 + kleur)
    val s = 1f + kleur
    val invSat = 1f - s
    val rw = invSat * 0.213f
    val gw = invSat * 0.715f
    val bw = invSat * 0.072f
    val verzadigingM = floatArrayOf(
        rw + s, gw, bw, 0f, 0f,
        rw, gw + s, bw, 0f, 0f,
        rw, gw, bw + s, 0f, 0f,
        0f, 0f, 0f, 1f, 0f,
    )

    // 2. Warmte: rood x(1+0.2w), blauw x(1-0.2w)
    val warmteM = schaalMatrix(1f + 0.2f * warmte, 1f, 1f - 0.2f * warmte)

    // 3. Licht: RGB x(1+0.5*licht)
    val l = 1f + 0.5f * licht
    val lichtM = schaalMatrix(l, l, l)

    // 4. Contrast: RGB x(1+0.5*contrast) rond 127,5
    val c = 1f + 0.5f * contrast
    val t = 127.5f * (1f - c)
    val contrastM = schaalMatrix(c, c, c, t)

    val totaal = vermenigvuldig(contrastM, vermenigvuldig(lichtM, vermenigvuldig(warmteM, verzadigingM)))
    for (i in totaal.indices) {
        if (totaal[i] == 0f) totaal[i] = 0f // normaliseer -0.0f
    }
    return totaal
}

fun doelmaat(breedte: Int, hoogte: Int, maxZijde: Int): Pair<Int, Int> {
    if (breedte <= 0 || hoogte <= 0 || maxZijde <= 0) return breedte to hoogte
    val langste = max(breedte, hoogte)
    if (langste <= maxZijde) return breedte to hoogte
    val schaal = maxZijde.toDouble() / langste.toDouble()
    return max(1, (breedte * schaal).roundToInt()) to max(1, (hoogte * schaal).roundToInt())
}

private fun schaalMatrix(r: Float, g: Float, b: Float, offset: Float = 0f): FloatArray = floatArrayOf(
    r, 0f, 0f, 0f, offset,
    0f, g, 0f, 0f, offset,
    0f, 0f, b, 0f, offset,
    0f, 0f, 0f, 1f, 0f,
)

private fun vermenigvuldig(links: FloatArray, rechts: FloatArray): FloatArray {
    val uit = FloatArray(20)
    for (rij in 0 until 4) {
        val o = rij * 5
        for (kol in 0 until 4) {
            uit[o + kol] =
                links[o] * rechts[kol] +
                    links[o + 1] * rechts[5 + kol] +
                    links[o + 2] * rechts[10 + kol] +
                    links[o + 3] * rechts[15 + kol]
        }
        uit[o + 4] =
            links[o] * rechts[4] +
                links[o + 1] * rechts[9] +
                links[o + 2] * rechts[14] +
                links[o + 3] * rechts[19] +
                links[o + 4]
    }
    return uit
}
