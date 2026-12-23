package nl.ltc.galerij.zoek

import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max

data class Punt(val x: Float, val y: Float)

/** Een regel tekst op de foto, mogelijk scheef. Hoeken: linksboven, rechtsboven, rechtsonder, linksonder. */
data class TekstVak(val hoeken: List<Punt>) {
    val breedte: Float get() = hypot(hoeken[1].x - hoeken[0].x, hoeken[1].y - hoeken[0].y)
    val hoogte: Float get() = hypot(hoeken[3].x - hoeken[0].x, hoeken[3].y - hoeken[0].y)
}

// Instellingen van PP-OCRv5 (PaddleOCR, Apache-2.0)
private const val KANS_PIXEL = 0.3f
private const val KANS_VAK = 0.6f
private const val RUIMER = 1.5f
private const val KLEINSTE = 3f
private const val MEESTE_VAKKEN = 300

/**
 * Maakt van de kansenkaart van de tekstzoeker losse vakken: aaneengesloten vlekken, het kleinste schuine
 * rechthoekje eromheen, en dat iets ruimer (zoals DBPostProcess in PaddleOCR).
 */
fun vindTekstVakken(kans: FloatArray, breedte: Int, hoogte: Int): List<TekstVak> {
    val gezien = BooleanArray(kans.size)
    val stapel = IntArray(kans.size)
    val vakken = ArrayList<TekstVak>()
    for (begin in kans.indices) {
        if (gezien[begin] || kans[begin] <= KANS_PIXEL) continue
        var top = 0
        stapel[top++] = begin
        gezien[begin] = true
        var som = 0.0
        var aantal = 0
        // per rij alleen het eerste en laatste punt: genoeg voor de omtrek
        val randen = HashMap<Int, IntArray>()
        while (top > 0) {
            val p = stapel[--top]
            val x = p % breedte
            val y = p / breedte
            som += kans[p]
            aantal++
            val rand = randen.getOrPut(y) { intArrayOf(x, x) }
            if (x < rand[0]) rand[0] = x
            if (x > rand[1]) rand[1] = x
            for (dy in -1..1) for (dx in -1..1) {
                val nx = x + dx
                val ny = y + dy
                if (nx < 0 || ny < 0 || nx >= breedte || ny >= hoogte) continue
                val n = ny * breedte + nx
                if (!gezien[n] && kans[n] > KANS_PIXEL) {
                    gezien[n] = true
                    stapel[top++] = n
                }
            }
        }
        if (som / aantal < KANS_VAK) continue
        val punten = randen.flatMap { (y, r) ->
            listOf(
                Punt(r[0].toFloat(), y.toFloat()), Punt(r[1] + 1f, y.toFloat()),
                Punt(r[0].toFloat(), y + 1f), Punt(r[1] + 1f, y + 1f),
            )
        }
        kleinsteRechthoek(omtrek(punten))?.let { vakken += it }
        if (vakken.size >= MEESTE_VAKKEN) break
    }
    // leesvolgorde: van boven naar beneden
    return vakken.sortedWith(compareBy({ it.hoeken[0].y }, { it.hoeken[0].x }))
}

/** Bolle omtrek (Andrew's monotone chain). */
internal fun omtrek(punten: List<Punt>): List<Punt> {
    val p = punten.distinct().sortedWith(compareBy({ it.x }, { it.y }))
    if (p.size < 3) return p
    fun kruis(o: Punt, a: Punt, b: Punt) = (a.x - o.x) * (b.y - o.y) - (a.y - o.y) * (b.x - o.x)
    fun helft(rij: List<Punt>): List<Punt> {
        val uit = ArrayList<Punt>()
        for (q in rij) {
            while (uit.size >= 2 && kruis(uit[uit.size - 2], uit.last(), q) <= 0) uit.removeAt(uit.lastIndex)
            uit += q
        }
        return uit.dropLast(1)
    }
    return helft(p) + helft(p.reversed())
}

private fun kleinsteRechthoek(omtrek: List<Punt>): TekstVak? {
    if (omtrek.size < 3) return null
    var besteOppervlak = Float.MAX_VALUE
    var ux = 1f
    var uy = 0f
    var grenzen = floatArrayOf(0f, 0f, 0f, 0f)
    for (i in omtrek.indices) {
        val a = omtrek[i]
        val b = omtrek[(i + 1) % omtrek.size]
        val lengte = hypot(b.x - a.x, b.y - a.y)
        if (lengte == 0f) continue
        val rx = (b.x - a.x) / lengte
        val ry = (b.y - a.y) / lengte
        var u0 = Float.MAX_VALUE
        var u1 = -Float.MAX_VALUE
        var v0 = Float.MAX_VALUE
        var v1 = -Float.MAX_VALUE
        for (q in omtrek) {
            val u = q.x * rx + q.y * ry
            val v = -q.x * ry + q.y * rx
            if (u < u0) u0 = u
            if (u > u1) u1 = u
            if (v < v0) v0 = v
            if (v > v1) v1 = v
        }
        val oppervlak = (u1 - u0) * (v1 - v0)
        if (oppervlak < besteOppervlak) {
            besteOppervlak = oppervlak
            ux = rx
            uy = ry
            grenzen = floatArrayOf(u0, u1, v0, v1)
        }
    }
    var (u0, u1, v0, v1) = grenzen
    // de leesrichting is de kant die het meest horizontaal ligt
    if (abs(ux) < abs(uy)) {
        val nx = -uy
        val ny = ux
        val (a0, a1) = u0 to u1
        u0 = v0
        u1 = v1
        v0 = -a1
        v1 = -a0
        ux = nx
        uy = ny
    }
    if (ux < 0) {
        ux = -ux
        uy = -uy
        val (a0, a1) = u0 to u1
        u0 = -a1
        u1 = -a0
        val (b0, b1) = v0 to v1
        v0 = -b1
        v1 = -b0
    }
    val b = u1 - u0
    val h = v1 - v0
    if (minOf(b, h) < KLEINSTE) return null
    val rand = b * h * RUIMER / (2 * (b + h))
    fun hoek(u: Float, v: Float) = Punt(u * ux - v * uy, u * uy + v * ux)
    return TekstVak(
        listOf(
            hoek(u0 - rand, v0 - rand), hoek(u1 + rand, v0 - rand),
            hoek(u1 + rand, v1 + rand), hoek(u0 - rand, v1 + rand),
        ),
    )
}

/** De gelezen tekst met hoe zeker de lezer is. */
data class Gelezen(val tekst: String, val zeker: Float)

/**
 * Uitvoer van de lezer naar tekst: per stap het waarschijnlijkste teken, herhalingen en lege stappen eruit (CTC).
 * Teken 0 is leeg, daarna [tekens], en als laatste de spatie.
 */
fun ontcijfer(kansen: Array<FloatArray>, tekens: List<String>): Gelezen {
    val uit = StringBuilder()
    var som = 0f
    var aantal = 0
    var vorige = 0
    for (stap in kansen) {
        var beste = 0
        for (i in stap.indices) if (stap[i] > stap[beste]) beste = i
        if (beste != 0 && beste != vorige) {
            uit.append(tekens.getOrElse(beste - 1) { " " })
            som += stap[beste]
            aantal++
        }
        vorige = beste
    }
    return Gelezen(uit.toString(), if (aantal == 0) 0f else som / max(1, aantal))
}

private val ARABISCH = Regex("[\\u0600-\\u06ff\\u0750-\\u077f\\ufb50-\\ufdff\\ufe70-\\ufeff]")
private val LINKS_NAAR_RECHTS = Regex("[a-zA-Z0-9:*./%+-]+|.", RegexOption.DOT_MATCHES_ALL)

fun heeftArabisch(tekst: String): Boolean = ARABISCH.containsMatchIn(tekst)

/**
 * De Arabische lezer geeft de letters van links naar rechts zoals ze op de foto staan. Omdraaien geeft de
 * volgorde waarin je het typt; getallen en Latijnse woorden blijven heel (zoals pred_reverse in PaddleOCR).
 */
fun inLeesvolgorde(tekst: String): String =
    if (!heeftArabisch(tekst)) tekst else LINKS_NAAR_RECHTS.findAll(tekst).map { it.value }.toList().reversed().joinToString("")

/** minder letters dan dit per regelhoogte is verdacht weinig: dan is er iets overgeslagen */
private const val LETTERS_PER_HOOGTE = 0.7f
private const val VEEL_ZEKERHEID = 0.8f

/** Moet de Arabische lezer er ook naar kijken? [verhouding] is breedte gedeeld door hoogte van de regel. */
fun isTwijfel(gelezen: Gelezen, verhouding: Float): Boolean =
    gelezen.zeker < VEEL_ZEKERHEID || gelezen.tekst.length < verhouding * LETTERS_PER_HOOGTE

fun kiesLezing(gewoon: Gelezen, arabisch: Gelezen): Gelezen {
    // zonder Arabische letters blijft de gewone lezer de baas, tenzij die er niets van maakte
    val beter = if (heeftArabisch(arabisch.tekst)) {
        arabisch.zeker >= VEEL_ZEKERHEID || arabisch.zeker > gewoon.zeker
    } else {
        arabisch.zeker > gewoon.zeker && gewoon.zeker < VEEL_ZEKERHEID
    }
    return if (beter) arabisch.copy(tekst = inLeesvolgorde(arabisch.tekst)) else gewoon
}
