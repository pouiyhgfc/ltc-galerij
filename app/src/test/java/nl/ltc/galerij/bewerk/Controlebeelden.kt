package nl.ltc.galerij.bewerk

import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.sin

/** Dezelfde beelden zonder toeval als waarmee het recept op de laptop is nagerekend. */
internal const val BEELD_BREEDTE = 160
internal const val BEELD_HOOGTE = 120

/** fijne structuur, zodat er randen zijn */
private fun golf(x: Int, y: Int): Double = 12 * sin(x * 0.9) * cos(y * 0.7)

private fun goed(x: Int, y: Int): Double = 18 + 215.0 * x / (BEELD_BREEDTE - 1) + golf(x, y)

private fun grijs(v: Double) = doubleArrayOf(v, v, v)

private fun metGolf(x: Int, y: Int, r: Double, g: Double, b: Double): DoubleArray {
    val half = golf(x, y) / 2
    return doubleArrayOf(r + half, g + half, b + half)
}

private fun pixel(naam: String, x: Int, y: Int): DoubleArray {
    val v = goed(x, y)
    return when (naam) {
        "goed" -> grijs(v)
        "te_donker" -> grijs(255 * ((max(v, 0.0) / 255).pow(2.2) * 2.0.pow(-1.5)).pow(1 / 2.2))
        "heiig" -> grijs(v * 0.7 + 204 * 0.3)
        "flets" -> grijs((v - 127.5) * 0.55 + 127.5)
        "blauwe_zweem" -> doubleArrayOf(v * 0.9, v, v * 1.12)
        "zonsondergang" ->
            if (y < 78) metGolf(x, y, 225 + y * 0.3, 110 + y * 0.8, 45 + y * 0.25) else metGolf(x, y, 45.0, 28.0, 22.0)
        "avond_met_lampen" ->
            if (x % 32 < 3 && y % 40 < 6) doubleArrayOf(255.0, 244.0, 214.0) else metGolf(x, y, 20.0, 24.0, 33.0)
        "tegenlicht" ->
            if (y < 54) metGolf(x, y, 222.0, 232.0, 244.0) else metGolf(x, y, 34.0, 38.0, 32.0)
        "egale_lucht" -> doubleArrayOf(165 + y / 6.0, 172 + y / 6.0, 180 + y / 6.0)
        else -> error("onbekend beeld $naam")
    }
}

internal fun controlebeeld(naam: String): IntArray = IntArray(BEELD_BREEDTE * BEELD_HOOGTE) { i ->
    val (r, g, b) = pixel(naam, i % BEELD_BREEDTE, i / BEELD_BREEDTE).map { floor(it.coerceIn(0.0, 255.0) + 0.5).toInt() }
    (0xFF shl 24) or (r shl 16) or (g shl 8) or b
}
