package nl.ltc.galerij.zoek

import nl.ltc.galerij.index.KaartPunt
import kotlin.math.cos

/** Een stad of dorp uit GeoNames (CC BY 4.0). */
data class Plaats(val naam: String, val lat: Double, val lon: Double, val straalKm: Int) {
    fun dichtbij(lat: Double, lon: Double): Boolean {
        val noord = (lat - this.lat) * KM_PER_GRAAD
        val oost = (lon - this.lon) * KM_PER_GRAAD * cos(Math.toRadians(this.lat))
        return noord * noord + oost * oost <= straalKm.toDouble() * straalKm
    }

    private companion object {
        const val KM_PER_GRAAD = 111.2
    }
}

/** Zo staan namen in de lijst: kleine letters, zonder accenten en streepjes. */
fun plaatsSleutel(naam: String): String = normaliseer(naam.replace('-', ' '))

/**
 * Alleen plaatsen waar foto's van zijn, op elke naam die ze hebben ("taipei", "台北市"). De lijst staat op
 * grootte, dus bij gelijke namen wint de grootste plaats met foto's.
 */
fun leesPlaatsen(regels: Sequence<String>, punten: List<KaartPunt>): Map<String, Plaats> {
    // foto's staan in groepjes: per vakje van ongeveer 1 km is één punt genoeg
    val plekken = punten.filter { it.lat.isFinite() && it.lon.isFinite() }
        .distinctBy { Math.round(it.lat * 100) to Math.round(it.lon * 100) }
    if (plekken.isEmpty()) return emptyMap()
    val graden = plekken.mapTo(HashSet()) { Math.round(it.lat) to Math.round(it.lon) }
    val uit = HashMap<String, Plaats>()
    for (regel in regels) {
        val (lat, lon, straal, naam, namen) = regel.split('\t').takeIf { it.size >= 5 } ?: continue
        val plaats = Plaats(naam, lat.toInt() / 1000.0, lon.toInt() / 1000.0, straal.toInt())
        // snel afvallen: geen foto in de buurt van deze graad
        val y = Math.round(plaats.lat)
        val x = Math.round(plaats.lon)
        if ((-1..1).none { dy -> (-1..1).any { dx -> (y + dy) to (x + dx) in graden } }) continue
        if (plekken.none { plaats.dichtbij(it.lat, it.lon) }) continue
        namen.split('|').forEach { uit.putIfAbsent(it, plaats) }
    }
    return uit
}
