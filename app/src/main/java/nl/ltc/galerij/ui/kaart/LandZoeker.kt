package nl.ltc.galerij.ui.kaart

import android.content.Context
import nl.ltc.galerij.index.KaartPunt
import java.util.Locale
import kotlin.math.cos
import kotlin.math.floor

/**
 * Zoekt zonder internet het land bij een plek. Leest `assets/landen.bin`: landsgrenzen van Natural Earth
 * (publiek domein, 1:10m) in duizendsten van een graad.
 */
class LandZoeker(bytes: ByteArray) {
    private class Ring(val x: IntArray, val y: IntArray) {
        val west = x.min()
        val oost = x.max()
        val zuid = y.min()
        val noord = y.max()

        fun kruistOneven(px: Double, py: Double): Boolean {
            if (px < west || px > oost || py < zuid || py > noord) return false
            var binnen = false
            var j = x.size - 1
            for (i in x.indices) {
                if ((y[i] > py) != (y[j] > py) &&
                    px < (x[j] - x[i]).toDouble() * (py - y[i]) / (y[j] - y[i]) + x[i]
                ) {
                    binnen = !binnen
                }
                j = i
            }
            return binnen
        }
    }

    private class Land(val code: String, val ringen: List<Ring>)

    private val landen: List<Land>
    private val cache = HashMap<Long, String>()

    init {
        var plek = 0
        fun getal(): Int {
            var waarde = 0
            var schuif = 0
            while (true) {
                val b = bytes[plek++].toInt()
                waarde = waarde or ((b and 0x7F) shl schuif)
                if (b and 0x80 == 0) break
                schuif += 7
            }
            return (waarde ushr 1) xor -(waarde and 1)
        }
        val gelezen = ArrayList<Land>(240)
        while (plek < bytes.size) {
            val code = String(bytes, plek, 2, Charsets.US_ASCII)
            plek += 2
            val ringen = List(getal()) {
                val aantal = getal()
                val x = IntArray(aantal)
                val y = IntArray(aantal)
                var vx = 0
                var vy = 0
                for (i in 0 until aantal) {
                    vx += getal()
                    vy += getal()
                    x[i] = vx
                    y[i] = vy
                }
                Ring(x, y)
            }
            gelezen += Land(code, ringen)
        }
        landen = gelezen
    }

    /** Tweeletterige landcode, of null op open zee. Vlak voor de kust telt het dichtstbijzijnde land. */
    @Synchronized
    fun zoek(lat: Double, lon: Double): String? {
        // foto's staan in groepjes: op ongeveer 200 m nauwkeurig onthouden
        val sleutel = (floor(lat * 500).toLong() shl 32) xor (floor(lon * 500).toLong() and 0xFFFF_FFFFL)
        return cache.getOrPut(sleutel) { bereken(lon * 1000, lat * 1000) ?: "" }.ifEmpty { null }
    }

    private fun bereken(px: Double, py: Double): String? {
        for (land in landen) {
            // een gat in een land kruist twee keer en valt zo vanzelf weg
            if (land.ringen.count { it.kruistOneven(px, py) } % 2 == 1) return land.code
        }
        val krimp = cos(Math.toRadians(py / 1000))
        var beste = KUST * KUST
        var code: String? = null
        for (land in landen) {
            for (ring in land.ringen) {
                val marge = KUST / krimp.coerceAtLeast(0.1)
                if (px < ring.west - marge || px > ring.oost + marge || py < ring.zuid - KUST || py > ring.noord + KUST) continue
                for (i in ring.x.indices) {
                    val dx = (ring.x[i] - px) * krimp
                    val dy = ring.y[i] - py
                    val afstand = dx * dx + dy * dy
                    if (afstand < beste) {
                        beste = afstand
                        code = land.code
                    }
                }
            }
        }
        return code
    }

    companion object {
        /** ongeveer 30 km, in duizendsten van een graad */
        private const val KUST = 270.0

        @Volatile private var instantie: LandZoeker? = null

        /** Niet op de hoofdthread: leest ongeveer 1 MB. */
        fun van(context: Context): LandZoeker = instantie ?: synchronized(this) {
            instantie ?: LandZoeker(context.applicationContext.assets.open("landen.bin").use { it.readBytes() })
                .also { instantie = it }
        }
    }
}

/** Een land met foto's, met de grenzen waarbinnen die foto's liggen. */
data class LandGroep(
    val code: String,
    val naam: String,
    val aantal: Int,
    val noord: Double,
    val oost: Double,
    val zuid: Double,
    val west: Double,
)

fun landNaam(code: String): String =
    Locale.Builder().setRegion(code).build().getDisplayCountry(Locale.forLanguageTag("nl-NL"))

/** Landen met foto's, het land met de meeste foto's eerst. */
fun groepeerLanden(punten: List<KaartPunt>, zoek: (Double, Double) -> String?): List<LandGroep> =
    punten.filter { it.lat.isFinite() && it.lon.isFinite() }
        .groupBy { zoek(it.lat, it.lon) }
        .mapNotNull { (code, groep) ->
            if (code == null) return@mapNotNull null
            LandGroep(
                code = code,
                naam = landNaam(code),
                aantal = groep.size,
                noord = groep.maxOf { it.lat },
                oost = groep.maxOf { it.lon },
                zuid = groep.minOf { it.lat },
                west = groep.minOf { it.lon },
            )
        }
        .sortedWith(compareByDescending<LandGroep> { it.aantal }.thenBy { it.naam })
