package nl.ltc.galerij.bewerk

import java.math.BigDecimal
import java.math.RoundingMode
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.ln
import kotlin.math.log2
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

/** zo groot hoeft het voorbeeld te zijn om een foto te beoordelen */
const val AUTO_ZIJDE = 256

/** De schuiven die de automatische verbetering voor een foto kiest. De schuif Kleur is altijd van de gebruiker. */
data class AutoWaarden(
    val licht: Float = 0f,
    val contrast: Float = 0f,
    val schaduw: Float = 0f,
    val hooglicht: Float = 0f,
    val warmte: Float = 0f,
) {
    /** Het recept vindt dat er niets te verbeteren valt. */
    val alGoed: Boolean
        get() = licht == 0f && contrast == 0f && schaduw == 0f && hooglicht == 0f && warmte == 0f
}

/** Zet de schuiven op [waarden] keer [sterkte] (0..1). Kleur, draaien en bijsnijden blijven staan. */
fun Bewerking.metAuto(waarden: AutoWaarden, sterkte: Float): Bewerking = copy(
    licht = rond(waarden.licht * sterkte),
    contrast = rond(waarden.contrast * sterkte),
    schaduw = rond(waarden.schaduw * sterkte),
    hooglicht = rond(waarden.hooglicht * sterkte),
    warmte = rond(waarden.warmte * sterkte),
    auto = sterkte,
)

/** De schuiven lopen in hele procenten. */
private fun rond(waarde: Float): Float = Math.round(waarde * 100f) / 100f

/**
 * Bekijkt een (verkleinde) foto en kiest de schuiven, met hetzelfde recept als LTC Foto's op de laptop.
 * Een foto die volgens dat recept al goed is, wordt licht opgefrist: wie op Auto tikt, wil iets zien gebeuren.
 * [pixels] is rij voor rij, [breedte] x [hoogte], langste zijde [AUTO_ZIJDE].
 */
fun bepaalAuto(pixels: IntArray, breedte: Int, hoogte: Int): AutoWaarden {
    if (pixels.isEmpty()) return AutoWaarden()
    val recept = laptopRecept(pixels, breedte, hoogte)
    return if (recept.alGoed) frisOp(pixels) else recept
}

/** Precies wat de laptop zou doen; bij een goede foto is alles 0. */
internal fun laptopRecept(pixels: IntArray, breedte: Int, hoogte: Int): AutoWaarden =
    naarTelefoon(pixels, berekenAutoVanPixels(pixels, breedte, hoogte))

private val FRIS = AutoWaarden(licht = 0.04f, contrast = 0.16f, schaduw = 0.12f, hooglicht = -0.06f)

/** Iets meer contrast en licht, en minder als er anders tekening in het wit verloren gaat. */
internal fun frisOp(pixels: IntArray): AutoWaarden {
    val eerst = deelWit(pixels, Bewerking())
    for (sterkte in listOf(1f, 0.75f)) {
        val poging = Bewerking().metAuto(FRIS, sterkte)
        if (deelWit(pixels, poging) <= eerst + 0.03) return poging.alsAuto()
    }
    return Bewerking().metAuto(FRIS, 0.5f).alsAuto()
}

private fun Bewerking.alsAuto() = AutoWaarden(licht, contrast, schaduw, hooglicht, warmte)

/** Welk deel van de pixels na [b] in een kleur helemaal wit is. */
private fun deelWit(pixels: IntArray, b: Bewerking): Double {
    val licht = 1f + 0.5f * b.licht
    val contrast = 1f + 0.5f * b.contrast
    fun na(v: Float) = ((v * licht - 0.5f) * contrast + 0.5f).coerceIn(0f, 1f)
    val wit = pixels.count { p ->
        val r = na(rood(p) / 255f)
        val g = na(groen(p) / 255f)
        val bl = na(blauw(p) / 255f)
        val y = 0.213f * r + 0.715f * g + 0.072f * bl
        y > 0f && max(r, max(g, bl)) * b.toon(y) / y >= 254.5f / 255f
    }
    return wit.toDouble() / pixels.size
}

/** Wat het recept kiest, in de schuiven van de laptop. Die rekenen anders dan de schuiven hier: zie [naarTelefoon]. */
internal class LaptopWaarden(
    val belichting: Double = 0.0,
    val contrast: Double = 0.0,
    val schaduwen: Double = 0.0,
    val lichteDelen: Double = 0.0,
    val warmte: Double = 0.0,
)

private fun rood(p: Int): Int = p shr 16 and 0xFF
private fun groen(p: Int): Int = p shr 8 and 0xFF
private fun blauw(p: Int): Int = p and 0xFF

/** 0 bij [a], 1 bij [b], daartussen geleidelijk. */
private fun glij(a: Double, b: Double, v: Double): Double {
    val t = ((v - a) / (b - a)).coerceIn(0.0, 1.0)
    return t * t * (3 - 2 * t)
}

private fun FloatArray.punt(q: Double): Double =
    if (isEmpty()) 0.0 else this[floor(q * (size - 1) + 0.5).toInt()].toDouble()

/**
 * Het recept, regel voor regel gelijk aan berekenAutoVanPixels in static/bewerken.js van de LTC-app.
 * Iets aanpassen? Doe het dan daar ook. Alles loopt geleidelijk over, zodat twee bijna gelijke foto's
 * bijna hetzelfde krijgen. Bij twijfel: niets doen.
 */
internal fun berekenAutoVanPixels(data: IntArray, w: Int, h: Int): LaptopWaarden {
    val n = w * h
    if (n == 0) return LaptopWaarden()
    val lum = FloatArray(n)
    val kleuren = FloatArray(n)
    var licht = 0
    var nk = 0
    for (i in 0 until n) {
        val r = rood(data[i]) / 255.0
        val g = groen(data[i]) / 255.0
        val b = blauw(data[i]) / 255.0
        val x = 0.2126 * r + 0.7152 * g + 0.0722 * b
        lum[i] = x.toFloat()
        if (x > 0.65) licht++
        if (x > 0.12 && x < 0.92) kleuren[nk++] = ln((r + 0.01) / (b + 0.01)).toFloat() // boven 0 = geel, onder 0 = blauw
    }
    lum.sort()
    val kleur = kleuren.copyOf(nk).apply { sort() }
    val p50 = lum.punt(0.5)
    val p95 = lum.punt(0.95)
    val p98 = lum.punt(0.98)

    // Donker met een paar felle punten = avond. Een te donkere dagfoto mist die punten, tegenlicht heeft een groot licht vlak.
    val avond = glij(0.34, 0.22, p50) * glij(0.32, 0.50, lum.punt(0.99)) * glij(0.20, 0.08, licht.toDouble() / n)

    // Belichting: het midden is donker, of het lichtste deel haalt lang geen wit. Nooit verder dan het lichtste deel toelaat.
    val ruimte = log2(0.92 / max(p98, 0.1))
    val donker = glij(0.36, 0.24, p50) * max(0.0, log2(0.42 / max(p50, 0.04)))
    val dof = glij(0.82, 0.62, p98) * max(0.0, min(ruimte, log2(0.50 / max(p50, 0.04))))
    var belichting = (min(max(donker, dof), ruimte) * (1 - 0.8 * avond)).coerceIn(0.0, 0.9)

    // Schaduwen: wat daarna nog te donker is (tegenlicht). Lichte delen gaan dan iets terug.
    val m = p50 * 2.0.pow(belichting)
    // Samen hooguit 1,3: verder komen ruis en JPEG-blokjes boven.
    val rest = min(1.3 - belichting, glij(0.36, 0.20, m) * max(0.0, log2(0.40 / max(m, 0.05))))
    // is de helft puur wit (document, schermafbeelding), dan is m = 1 en zou hier 0 / 0 staan
    val schaduwen = if (rest <= 0) 0.0 else (rest / (1.4 * (1 - m).pow(2))).coerceIn(0.0, 0.8) * (1 - 0.75 * avond)
    val lichteDelen = -0.5 * glij(0.70, 0.92, p95 * 2.0.pow(belichting)) * glij(0.15, 0.5, schaduwen)

    // Warmte: alleen als bijna het hele beeld naar dezelfde kant trekt, en dan zoveel als de minst gekleurde delen.
    // Is zelfs dat sterk gekleurd, dan is het geen zweem maar het onderwerp (zonsondergang, zee). Warm licht is vaak sfeer: half.
    val laag = kleur.punt(0.1)
    val hoog = kleur.punt(0.9)
    val zweem = if (laag > 0.05) laag - 0.05 else if (hoog < -0.05) hoog + 0.05 else 0.0
    val warmte = -zweem / 0.36 * (if (zweem > 0) 0.5 else 1.0) * glij(0.42, 0.22, abs(zweem)) * (1 - avond)

    // Niet meer uitgebeten pixels dan er al waren (hooguit 0,3 procentpunt erbij)
    fun vol(bel: Double, con: Double = 0.0): Double {
        val f = 2.0.pow(bel)
        val mr = (1 + 0.18 * warmte) * f
        val mb = (1 - 0.18 * warmte) * f
        var c = 0
        for (p in data) {
            val r = rood(p) / 255.0 * mr
            val g = groen(p) / 255.0 * f
            val b = blauw(p) / 255.0 * mb
            val x = (0.2126 * r + 0.7152 * g + 0.0722 * b).coerceIn(0.0, 1.0)
            val macht = 2.0.pow(1.4 * schaduwen * (1 - x).pow(2) + 0.65 * lichteDelen * x * x)
            if ((max(r, max(g, b)) * macht - 0.5) * (1 + con) + 0.5 >= 254.5 / 255) c++
        }
        return c.toDouble() / n
    }
    val al = data.count { max(rood(it), max(groen(it), blauw(it))) >= 255 }
    val magVol = al.toDouble() / n + 0.003
    while (belichting > 0 && vol(belichting) > magVol) belichting = max(0.0, belichting - 0.05)

    // Vlak of heiig: het donkerste 1% is grijs en alles ligt dicht bij elkaar. Zwart omlaag, wit blijft staan. Contrast alleen
    // maakt een heiige foto nog lichter (het draait om 0,5), dus belichting gaat mee. Egale lucht of dichte mist heeft geen
    // randen: afblijven.
    var contrast = 0.0
    val y1 = FloatArray(n)
    val f0 = 2.0.pow(belichting)
    val fr = (1 + 0.18 * warmte) * f0
    val fb = (1 - 0.18 * warmte) * f0
    for (i in 0 until n) {
        val p = data[i]
        val x = ((0.2126 * rood(p) * fr + 0.7152 * groen(p) * f0 + 0.0722 * blauw(p) * fb) / 255).coerceIn(0.0, 1.0)
        y1[i] = min(1.0, x * 2.0.pow(1.4 * schaduwen * (1 - x).pow(2) + 0.65 * lichteDelen * x * x)).toFloat()
    }
    val randen = telRanden(y1, w, h)
    y1.sort()
    val zwart = y1.punt(0.01)
    val wit = y1.punt(0.99)
    var mate = 0.6 * glij(0.14, 0.28, zwart) * glij(0.80, 0.62, wit - zwart) * glij(0.06, 0.14, randen.toDouble() / n)
    while (mate > 0.02) {
        val z2 = zwart - mate * (zwart - 0.05)
        val w2 = wit + mate * max(0.0, 0.95 - wit)
        val c = (2 * ((w2 - z2) / max(wit - zwart, 0.1) * zwart - z2)).coerceIn(0.0, 0.5)
        if (c < 0.05) break
        val b = (belichting + log2(((w2 - 0.5) / (1 + c) + 0.5) / wit)).coerceIn(-0.6, 0.9)
        if (vol(b, c) <= magVol) {
            belichting = b
            contrast = c
            break
        }
        mate *= 0.8 // te veel uitgebeten: iets minder
    }
    return LaptopWaarden(
        belichting = rondLaptop(belichting),
        contrast = rondLaptop(contrast),
        schaduwen = rondLaptop(schaduwen),
        lichteDelen = rondLaptop(lichteDelen),
        warmte = rondLaptop(warmte),
    )
}

/** Hoeveel pixels op een rand liggen (Sobel); de buitenste rij telt niet mee. */
private fun telRanden(beeld: FloatArray, w: Int, h: Int): Int {
    fun op(i: Int): Double = beeld[i].toDouble()
    var randen = 0
    for (y in 1 until h - 1) {
        for (x in 1 until w - 1) {
            val i = y * w + x
            val a = op(i - w - 1)
            val b = op(i - w + 1)
            val c = op(i + w - 1)
            val d = op(i + w + 1)
            val dx = b + 2 * op(i + 1) + d - a - 2 * op(i - 1) - c
            val dy = c + 2 * op(i + w) + d - a - 2 * op(i - w) - b
            if (hypot(dx, dy) > 0.04) randen++
        }
    }
    return randen
}

/** Onder 0,04 is het niet de moeite; verder op twee cijfers, net als toFixed(2) in JavaScript. */
private fun rondLaptop(v: Double): Double =
    if (abs(v) < 0.04) 0.0 else BigDecimal(v).setScale(2, RoundingMode.HALF_UP).toDouble()

/** kleine rem: liever gewone schuifstanden dan schaduw helemaal in de hoek */
private const val REM = 1e-5

/**
 * Vertaalt de laptop-waarden [p] naar de schuiven van deze app. Licht, contrast en schaduw hebben hier een andere formule,
 * daarom: maak de helderheidskromme van de laptop en zoek de vier schuiven die daar met [kleurMatrix] en [toon] het dichtst
 * bij komen, het zwaarst op de helderheden die in deze foto echt voorkomen.
 */
internal fun naarTelefoon(data: IntArray, p: LaptopWaarden): AutoWaarden {
    if (p.belichting == 0.0 && p.contrast == 0.0 && p.schaduwen == 0.0 && p.lichteDelen == 0.0 && p.warmte == 0.0) {
        return AutoWaarden()
    }
    val gewicht = DoubleArray(256) { 0.1 / 256 }
    for (pixel in data) {
        val y = 0.213 * rood(pixel) + 0.715 * groen(pixel) + 0.072 * blauw(pixel)
        gewicht[floor(y + 0.5).toInt().coerceIn(0, 255)] += 1.0 / data.size
    }
    // zo maakt de laptop een grijze pixel
    val doel = DoubleArray(256) { i ->
        val x = i / 255.0 * 2.0.pow(p.belichting)
        val z = min(x, 1.0)
        val macht = 2.0.pow(1.4 * p.schaduwen * (1 - z).pow(2) + 0.65 * p.lichteDelen * z * z)
        ((x * macht - 0.5) * (1 + p.contrast) + 0.5).coerceIn(0.0, 1.0)
    }

    // zo maakt de telefoon hem: kleurMatrix(), dan toon()
    fun telefoon(x: Double, v: DoubleArray): Double {
        val y = ((x * (1 + 0.5 * v[0]) - 0.5) * (1 + 0.5 * v[1]) + 0.5).coerceIn(0.0, 1.0)
        val d = 1 - y
        return y + v[2] * (if (v[2] > 0) 1.6 else 0.9) * y * d * d * d + v[3] * (if (v[3] < 0) 1.6 else 0.9) * d * y * y * y
    }

    fun fout(v: DoubleArray): Double {
        var s = 0.0
        for (i in 0 until 256) s += gewicht[i] * (telefoon(i / 255.0, v) - doel[i]).pow(2)
        return s + REM * v.sumOf { it * it }
    }

    var v = DoubleArray(4)
    var beste = fout(v)
    var stap = 0.32
    while (stap >= 0.005) {
        var beter = false
        for (k in 0 until 4) {
            for (richting in intArrayOf(1, -1)) {
                val u = v.copyOf()
                u[k] = (u[k] + richting * stap).coerceIn(-1.0, 1.0)
                val f = fout(u)
                if (f < beste - 1e-9) {
                    v = u
                    beste = f
                    beter = true
                }
            }
        }
        if (!beter) stap /= 2
    }
    return AutoWaarden(
        licht = rondSchuif(v[0]),
        contrast = rondSchuif(v[1]),
        schaduw = rondSchuif(v[2]),
        hooglicht = rondSchuif(v[3]),
        warmte = rondSchuif((p.warmte * 0.9).coerceIn(-1.0, 1.0)),
    )
}

private fun rondSchuif(v: Double): Float = (Math.round(v * 100) / 100.0).toFloat()
