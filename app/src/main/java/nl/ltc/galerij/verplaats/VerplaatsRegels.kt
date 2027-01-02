package nl.ltc.galerij.verplaats

import java.util.Locale
import nl.ltc.galerij.index.HOOFDVOLUME
import nl.ltc.galerij.index.MapInfo
import nl.ltc.galerij.index.MediaItem
import nl.ltc.galerij.regels.Verbergregel

enum class MapNaamFout(val melding: String) {
    LEEG("Vul een naam in"),
    PUNT("Mag niet met een punt beginnen of eindigen"),
    TEKENS("Mag geen \\ / : * ? \" < > | bevatten"),
    REIS("Geen naam met JJJJ-MM; die gebruikt de laptop voor reizen"),
}

private val VERBODEN_TEKENS = setOf('\\', '/', ':', '*', '?', '"', '<', '>', '|')
private val REIS_NAAM = Regex("""^\d{4}-\d{2}(\s.*|$)""")
private val JAAR_MAP = Regex("""^\d{4}$""")

/** Controleert een naam voor een nieuwe map in de Fotobibliotheek. */
fun valideerMapNaam(invoer: String): MapNaamFout? {
    val naam = invoer.trim()
    if (naam.isEmpty()) return MapNaamFout.LEEG
    if (naam.startsWith('.') || naam.endsWith('.')) return MapNaamFout.PUNT
    if (naam.any { it in VERBODEN_TEKENS || it.code < 32 || it.code == 127 }) return MapNaamFout.TEKENS
    if (REIS_NAAM.matches(naam)) return MapNaamFout.REIS
    return null
}

/** Alleen mappen in de Fotobibliotheek zijn geldige doelen om naartoe te verplaatsen. */
fun isInBibliotheek(pad: String): Boolean {
    val schoon = pad.trimEnd('/')
    return schoon == Verbergregel.BIBLIOTHEEK || schoon.startsWith("${Verbergregel.BIBLIOTHEEK}/")
}

/** Bouwt het absolute pad voor een nieuwe map onder een jaar in de Fotobibliotheek. */
fun nieuweMapPad(jaar: Int, naam: String): String? {
    if (jaar !in 1900..2100) return null
    if (valideerMapNaam(naam) != null) return null
    return "${Verbergregel.BIBLIOTHEEK}/$jaar/${naam.trim()}"
}

/** Zet een absoluut pad om naar MediaStore RELATIVE_PATH (met trailing slash, of leeg voor de wortel). */
fun relatiefPad(mapPad: String, volume: String = HOOFDVOLUME): String? {
    val schoon = mapPad.trimEnd('/')
    if (schoon == volume) return ""
    if (schoon.startsWith("$volume/")) return "${schoon.removePrefix("$volume/")}/"
    return null
}

/** Alle bestaande mappen in de Fotobibliotheek (inclusief bestaande JJJJ-MM mappen). */
fun bibliotheekMappen(mappen: List<MapInfo>): List<MapInfo> =
    mappen
        .filter { isInBibliotheek(it.pad) }
        .sortedWith(compareByDescending<MapInfo> { it.nieuwsteUtc }.thenBy { it.pad })

/** De oudermap binnen de Fotobibliotheek, als korte onderregel in de lijst. */
fun relatiefInBibliotheek(pad: String): String {
    val schoon = pad.trimEnd('/')
    val wortel = Verbergregel.BIBLIOTHEEK
    if (schoon == wortel) return ""
    val ouder = schoon.substringBeforeLast('/')
    return if (ouder == wortel) "Fotobibliotheek" else ouder.removePrefix("$wortel/")
}

/** Jaren om uit te kiezen bij "Nieuwe map", nieuwste eerst. */
fun kiesbareJaren(mappen: List<MapInfo>, huidigJaar: Int): List<Int> {
    val wortelPrefix = "${Verbergregel.BIBLIOTHEEK}/"
    val bestaand = mappen.mapNotNull { info ->
        val rest = info.pad.trimEnd('/').removePrefix(wortelPrefix)
        if (rest == info.pad.trimEnd('/')) return@mapNotNull null
        val eersteDeel = rest.substringBefore('/')
        eersteDeel.takeIf { JAAR_MAP.matches(it) }?.toIntOrNull()
    }
    val minJaar = minOf(huidigJaar - 5, bestaand.minOrNull() ?: (huidigJaar - 5))
    val maxJaar = maxOf(huidigJaar, bestaand.maxOrNull() ?: huidigJaar)
    return (maxJaar downTo minJaar).toList()
}

data class VerplaatsStap(val item: MediaItem, val doelMap: String)

/** Onthoudt waar een item vandaan kwam ([item.map]) en waar het nu staat ([nieuweMap]). */
data class VerplaatstItem(val item: MediaItem, val nieuweMap: String)

data class VerplaatsPlan(val doen: List<VerplaatsStap>, val overgeslagen: Int)

/**
 * Plant het verplaatsen van [items] naar [doelMap].
 * Slaat verborgen app-media (WhatsApp, Telegram, LINE), items die al in [doelMap] staan, en naambotsingen over.
 */
fun planVerplaatsing(
    items: List<MediaItem>,
    doelMap: String,
    bestaandeNamen: Set<String>,
): VerplaatsPlan {
    val doel = doelMap.trimEnd('/')
    val bezet = bestaandeNamen.mapTo(HashSet()) { it.lowercase(Locale.ROOT) }
    val doen = ArrayList<VerplaatsStap>()
    var overgeslagen = 0
    for (item in items) {
        val naamKlein = item.naam.lowercase(Locale.ROOT)
        val alDaar = item.map.trimEnd('/').equals(doel, ignoreCase = true)
        if (item.verborgen || alDaar || naamKlein in bezet) {
            overgeslagen++
        } else {
            bezet += naamKlein
            doen += VerplaatsStap(item, doel)
        }
    }
    return VerplaatsPlan(doen, overgeslagen)
}

/**
 * Plant het terugzetten van [verplaatst] naar de oude mappen ([VerplaatstItem.item.map]),
 * zonder bestaande bestanden te overschrijven of te hernoemen.
 */
fun planTerugzetten(
    verplaatst: List<VerplaatstItem>,
    bestaandePerMap: Map<String, Set<String>>,
): VerplaatsPlan {
    val bezetPerMap = HashMap<String, MutableSet<String>>()
    val doen = ArrayList<VerplaatsStap>()
    var overgeslagen = 0
    for (entry in verplaatst) {
        val oudeMap = entry.item.map.trimEnd('/')
        val sleutel = oudeMap.lowercase(Locale.ROOT)
        val bezet = bezetPerMap.getOrPut(sleutel) {
            bestaandePerMap.entries
                .firstOrNull { it.key.trimEnd('/').equals(oudeMap, ignoreCase = true) }
                ?.value
                .orEmpty()
                .mapTo(HashSet()) { it.lowercase(Locale.ROOT) }
        }
        val naamKlein = entry.item.naam.lowercase(Locale.ROOT)
        if (naamKlein in bezet) {
            overgeslagen++
        } else {
            bezet += naamKlein
            doen += VerplaatsStap(entry.item, oudeMap)
        }
    }
    return VerplaatsPlan(doen, overgeslagen)
}

fun verplaatsBalkTekst(verplaatst: Int, blevenStaan: Int): String {
    val deelStaan = when (blevenStaan) {
        0 -> null
        1 -> "1 bleef staan"
        else -> "$blevenStaan bleven staan"
    }
    return when {
        verplaatst > 0 && deelStaan != null -> "$verplaatst verplaatst, $deelStaan"
        verplaatst > 0 -> "$verplaatst verplaatst"
        else -> deelStaan ?: "Niets verplaatst"
    }
}
