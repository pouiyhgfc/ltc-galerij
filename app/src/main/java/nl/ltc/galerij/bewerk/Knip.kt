package nl.ltc.galerij.bewerk

import java.util.Locale
import kotlin.math.max
import kotlin.math.min

/** Eind van de video, wat de duur ook is. */
const val TOT_EIND = -1L

/** Korter knippen kan niet. */
const val KORTSTE_MS = 500L

/** Wat er van een video overblijft. */
data class Knip(val beginMs: Long = 0L, val eindMs: Long = TOT_EIND, val geluid: Boolean = true) {
    val isIngekort: Boolean get() = beginMs > 0 || eindMs != TOT_EIND
}

fun Knip.eind(duurMs: Long): Long = if (eindMs == TOT_EIND) duurMs else min(eindMs, duurMs)

fun Knip.zetBegin(ms: Long, duurMs: Long): Knip =
    copy(beginMs = ms.coerceIn(0L, max(0L, eind(duurMs) - KORTSTE_MS)))

fun Knip.zetEind(ms: Long, duurMs: Long): Knip {
    val nieuw = ms.coerceIn(min(beginMs + KORTSTE_MS, duurMs), duurMs)
    return copy(eindMs = if (nieuw >= duurMs) TOT_EIND else nieuw)
}

/** "0:03,2", met tienden omdat je daarop knipt. */
fun knipTijd(ms: Long): String {
    val tienden = max(0L, ms) / 100
    val uren = tienden / 36_000
    val minuten = tienden / 600 % 60
    val seconden = tienden / 10 % 60
    val rest = tienden % 10
    return if (uren > 0) {
        String.format(Locale.ROOT, "%d:%02d:%02d,%d", uren, minuten, seconden, rest)
    } else {
        String.format(Locale.ROOT, "%d:%02d,%d", minuten, seconden, rest)
    }
}
