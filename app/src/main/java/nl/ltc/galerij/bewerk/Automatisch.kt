package nl.ltc.galerij.bewerk

import kotlin.math.abs
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sign

/** zo groot hoeft het voorbeeld te zijn om een foto te beoordelen */
const val AUTO_ZIJDE = 256

/** De schuiven die de automatische verbetering voor een foto kiest. */
data class AutoWaarden(
    val licht: Float = 0f,
    val contrast: Float = 0f,
    val schaduw: Float = 0f,
    val hooglicht: Float = 0f,
    val kleur: Float = 0f,
    val warmte: Float = 0f,
)

/** Zet de kleurschuiven op [waarden] keer [sterkte] (0..1). Draaien en bijsnijden blijven staan. */
fun Bewerking.metAuto(waarden: AutoWaarden, sterkte: Float): Bewerking = copy(
    licht = rond(waarden.licht * sterkte),
    contrast = rond(waarden.contrast * sterkte),
    schaduw = rond(waarden.schaduw * sterkte),
    hooglicht = rond(waarden.hooglicht * sterkte),
    kleur = rond(waarden.kleur * sterkte),
    warmte = rond(waarden.warmte * sterkte),
    auto = sterkte,
)

/** De schuiven lopen in hele procenten. */
private fun rond(waarde: Float): Float = Math.round(waarde * 100f) / 100f

/**
 * Bekijkt een (verkleinde) foto en kiest de schuiven:
 * - licht en contrast zo dat donkerste en lichtste deel het hele bereik gebruiken;
 * - schaduw omhoog als de foto dan nog donker is, bij een nachtfoto maar een beetje;
 * - hooglicht omlaag als er veel bijna wit is;
 * - warmte tegen een kleurzweem, alleen gemeten aan bijna grijze delen, zodat een zonsondergang warm blijft.
 * Schermafbeeldingen en documenten blijven vrijwel gelijk.
 */
fun bepaalAuto(pixels: IntArray): AutoWaarden {
    if (pixels.isEmpty()) return AutoWaarden()
    val telling = IntArray(256)
    var zadSom = 0.0
    var zadAantal = 0
    var grijsRood = 0.0
    var grijsBlauw = 0.0
    var grijsAantal = 0
    for (p in pixels) {
        val r = (p shr 16 and 0xFF) / 255f
        val g = (p shr 8 and 0xFF) / 255f
        val b = (p and 0xFF) / 255f
        val y = 0.213f * r + 0.715f * g + 0.072f * b
        telling[(y * 255f + 0.5f).toInt().coerceIn(0, 255)]++
        val hoogste = max(r, max(g, b))
        val verzadiging = if (hoogste <= 0.001f) 0f else (hoogste - min(r, min(g, b))) / hoogste
        if (y > 0.08f) {
            zadSom += verzadiging
            zadAantal++
        }
        if (verzadiging < 0.28f && y > 0.3f && y < 0.96f) {
            grijsRood += r
            grijsBlauw += b
            grijsAantal++
        }
    }

    val laag = kwantiel(telling, pixels.size, 0.005f)
    val midden = kwantiel(telling, pixels.size, 0.5f)
    val hoog = kwantiel(telling, pixels.size, 0.995f)

    // wat al bijna zwart of puur wit is, blijft dat
    val doelLaag = min(0.02f, laag)
    val doelHoog = max(0.97f, hoog)
    val versterking = ((doelHoog - doelLaag) / max(hoog - laag, 0.05f)).coerceIn(1f, 1.9f)
    val c = (2f * (laag * versterking + 0.5f - doelLaag)).coerceIn(0.9f, 1.28f)
    var l = (versterking / c).coerceIn(0.85f, 1.5f)
    if (midden > 0.45f) l = min(l, 1.08f)
    fun na(y: Float) = ((y * l - 0.5f) * c + 0.5f).coerceIn(0f, 1f)

    val nieuwMidden = na(midden)
    val nacht = ((midden - 0.04f) / 0.14f).coerceIn(0.25f, 1f)
    var schaduw = ((0.44f - nieuwMidden) * 2.4f).coerceIn(0f, 0.65f) * nacht
    val bijnaWit = deelBoven(telling, pixels.size) { na(it) > 0.93f }
    var hooglicht = -(bijnaWit * 2.5f + ((nieuwMidden - 0.6f) * 1.2f).coerceIn(0f, 0.4f)).coerceIn(0f, 0.55f)
    if (deelBoven(telling, pixels.size) { it > 0.985f || na(it) > 0.985f } > 0.35f) {
        // veel puur wit: schermafbeelding of document
        hooglicht = 0f
        schaduw = min(schaduw, 0.1f)
    }

    val verzadiging = if (zadAantal == 0) 0f else (zadSom / zadAantal).toFloat()
    val kleur = if (verzadiging < 0.05f) 0f else ((0.42f - verzadiging) * 0.55f).coerceIn(0f, 0.18f)

    var warmte = 0f
    if (grijsAantal > pixels.size * 0.06f && grijsBlauw > 0.0 && grijsRood > 0.0) {
        val zweem = ln(grijsRood / grijsBlauw).toFloat()
        if (abs(zweem) > 0.05f) warmte = (-(zweem - sign(zweem) * 0.05f) * 1.1f).coerceIn(-0.3f, 0.3f)
    }
    return AutoWaarden(
        licht = (l - 1f) * 2f,
        contrast = (c - 1f) * 2f,
        schaduw = schaduw,
        hooglicht = hooglicht,
        kleur = kleur,
        warmte = warmte,
    )
}

private fun kwantiel(telling: IntArray, totaal: Int, deel: Float): Float {
    val doel = totaal * deel
    var som = 0
    for (i in telling.indices) {
        som += telling[i]
        if (som >= doel) return i / 255f
    }
    return 1f
}

private inline fun deelBoven(telling: IntArray, totaal: Int, telt: (Float) -> Boolean): Float {
    var som = 0
    for (i in telling.indices) if (telt(i / 255f)) som += telling[i]
    return som.toFloat() / totaal
}
