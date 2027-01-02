package nl.ltc.galerij.verplaats

import nl.ltc.galerij.index.HOOFDVOLUME
import nl.ltc.galerij.index.MapInfo
import nl.ltc.galerij.index.MediaItem
import nl.ltc.galerij.index.effectiefMomentUtc
import nl.ltc.galerij.index.opnameZone
import nl.ltc.galerij.regels.Verbergregel
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.Locale

/** Hooguit zoveel foto's en video's in één keer verplaatsen. */
const val MAX_VERPLAATSEN = 500

/** Hooguit zoveel tekens in een nieuwe mapnaam. */
const val MAX_MAPNAAM_TEKENS = 60

fun magVerplaatsen(aantal: Int): Boolean = aantal in 1..MAX_VERPLAATSEN

enum class NaamFout(val melding: String) {
    LEEG("Vul een naam in"),
    TE_LANG("Hooguit $MAX_MAPNAAM_TEKENS tekens"),
    ONGELDIG_TEKEN("""Gebruik geen \ / : * ? " < > |"""),
    PUNT("Geen punt aan het begin of eind"),
    JAAR_MAAND("Begin niet met jaar-maand (zoals 2026-12)"),
}

sealed interface NaamKeuring {
    data class Geldig(val naam: String) : NaamKeuring
    data class Ongeldig(val reden: NaamFout) : NaamKeuring
}

private val VERBODEN_TEKENS = setOf('\\', '/', ':', '*', '?', '"', '<', '>', '|')
private val JAAR_MAAND_BEGIN = Regex("""^\d{4}-(0[1-9]|1[0-2])($|\D)""")

/** Keurt een ingevulde mapnaam: spaties aan begin en eind verdwijnen; &, é en ' blijven toegestaan. */
fun keurMapnaam(invoer: String): NaamKeuring {
    val schoon = invoer.trim()
    if (schoon.isEmpty()) return NaamKeuring.Ongeldig(NaamFout.LEEG)
    if (schoon.length > MAX_MAPNAAM_TEKENS) return NaamKeuring.Ongeldig(NaamFout.TE_LANG)
    if (schoon.any { it in VERBODEN_TEKENS || it.code < 32 }) {
        return NaamKeuring.Ongeldig(NaamFout.ONGELDIG_TEKEN)
    }
    if (schoon.startsWith('.') || schoon.endsWith('.')) {
        return NaamKeuring.Ongeldig(NaamFout.PUNT)
    }
    if (JAAR_MAAND_BEGIN.containsMatchIn(schoon)) {
        return NaamKeuring.Ongeldig(NaamFout.JAAR_MAAND)
    }
    return NaamKeuring.Geldig(schoon)
}

/** Jaar van de nieuwste gekozen foto (volgens opnamemoment en opnametijdzone). */
fun kiesJaar(
    items: List<MediaItem>,
    terugvalZone: ZoneId = ZoneId.systemDefault(),
    terugvalJaar: Int = LocalDate.now(terugvalZone).year,
): Int {
    val nieuwste = items.maxWithOrNull(compareBy<MediaItem>({ it.effectiefMomentUtc }, { it.id }))
        ?: return terugvalJaar
    return Instant.ofEpochMilli(nieuwste.effectiefMomentUtc)
        .atZone(nieuwste.opnameZone(terugvalZone))
        .year
}

/** Geeft het bestaande mappad terug als de map al bestaat (hoofdletters tellen niet), anders het nieuwe pad. */
fun bepaalNieuweMapDoel(
    jaar: Int,
    naam: String,
    bestaandeMappen: Collection<String>,
    bibliotheek: String = Verbergregel.BIBLIOTHEEK,
): String {
    val kandidaat = "$bibliotheek/$jaar/$naam"
    return bestaandeMappen.firstOrNull { it.equals(kandidaat, ignoreCase = true) } ?: kandidaat
}

/** Alle mappen onder Pictures/Fotobibliotheek, nieuwste eerst. */
fun bibliotheekMappen(
    mappen: List<MapInfo>,
    bibliotheek: String = Verbergregel.BIBLIOTHEEK,
): List<MapInfo> =
    mappen
        .filter { it.pad.startsWith("$bibliotheek/", ignoreCase = true) }
        .sortedWith(compareByDescending<MapInfo> { it.nieuwsteUtc }.thenBy { it.pad })

/** Kort pad voor weergave, bv. "Fotobibliotheek/2026/Barbecue". */
fun kortBibliotheekPad(pad: String, volume: String = HOOFDVOLUME): String {
    val pictures = "$volume/Pictures/"
    return if (pad.startsWith(pictures, ignoreCase = true)) {
        pad.substring(pictures.length)
    } else {
        pad.removePrefix("$volume/")
    }
}

/** Zet een absoluut mappad om naar een MediaStore RELATIVE_PATH zonder begin- of eindslash. */
fun naarRelatiefPad(mapPad: String, volume: String = HOOFDVOLUME): String? = when {
    mapPad == volume -> ""
    mapPad.startsWith("$volume/") -> mapPad.removePrefix("$volume/").trim('/')
    else -> null
}

fun isInAndroidMedia(mapPad: String, volume: String = HOOFDVOLUME): Boolean {
    val rel = naarRelatiefPad(mapPad, volume) ?: return false
    return rel.equals("Android/media", ignoreCase = true) ||
        rel.startsWith("Android/media/", ignoreCase = true)
}

enum class SlaOverReden {
    ANDROID_MEDIA,
    AL_IN_DOELMAP,
    NAAM_BESTAAT_AL,
    DUBBEL_IN_KEUZE,
    BIBLIOTHEEK_MISLUKT,
}

data class Overgeslagen(
    val item: MediaItem,
    val reden: SlaOverReden,
)

/** Koppelt een origineel [origineel] buiten Fotobibliotheek aan zijn enkele exemplaar [bibliotheek] erin. */
data class Koppeling(
    val origineel: MediaItem,
    val bibliotheek: MediaItem,
    val moetVerplaatsen: Boolean,
)

data class VerplaatsPlan(
    val teVerplaatsen: List<MediaItem>,
    val overgeslagen: List<Overgeslagen>,
    val koppelingen: List<Koppeling> = emptyList(),
)

/** Verdeelt gekozen items in wat verplaatst kan worden, gekoppelde originelen en wat wordt overgeslagen. */
fun maakVerplaatsPlan(
    items: List<MediaItem>,
    doelMap: String,
    bestaandeNamenInDoel: Collection<String>,
    volume: String = HOOFDVOLUME,
    vervangingen: Map<Long, MediaItem> = emptyMap(),
): VerplaatsPlan {
    val doelNamenKlein = bestaandeNamenInDoel.mapTo(HashSet()) { it.lowercase(Locale.ROOT) }
    val overgeslagen = ArrayList<Overgeslagen>()
    val alInDoelKoppelingen = ArrayList<Koppeling>()
    val directeKandidaten = ArrayList<MediaItem>(items.size)
    val verplaatsKandidaatKoppelingen = ArrayList<Pair<MediaItem, MediaItem>>()
    val uniekeDoelItems = LinkedHashMap<Long, MediaItem>(items.size)

    for (item in items) {
        if (isInAndroidMedia(item.map, volume)) {
            overgeslagen += Overgeslagen(item, SlaOverReden.ANDROID_MEDIA)
            continue
        }
        val vervanging = vervangingen[item.id]
        if (vervanging != null) {
            when {
                vervanging.map.equals(doelMap, ignoreCase = true) ->
                    alInDoelKoppelingen += Koppeling(item, vervanging, moetVerplaatsen = false)
                vervanging.naam.lowercase(Locale.ROOT) in doelNamenKlein ->
                    overgeslagen += Overgeslagen(item, SlaOverReden.NAAM_BESTAAT_AL)
                else -> {
                    verplaatsKandidaatKoppelingen += item to vervanging
                    uniekeDoelItems.putIfAbsent(vervanging.id, vervanging)
                }
            }
        } else {
            when {
                item.map.equals(doelMap, ignoreCase = true) ->
                    overgeslagen += Overgeslagen(item, SlaOverReden.AL_IN_DOELMAP)
                item.naam.lowercase(Locale.ROOT) in doelNamenKlein ->
                    overgeslagen += Overgeslagen(item, SlaOverReden.NAAM_BESTAAT_AL)
                else -> {
                    directeKandidaten += item
                    uniekeDoelItems.putIfAbsent(item.id, item)
                }
            }
        }
    }

    val aantallen = HashMap<String, Int>(uniekeDoelItems.size)
    for (doel in uniekeDoelItems.values) {
        val sleutel = doel.naam.lowercase(Locale.ROOT)
        aantallen[sleutel] = (aantallen[sleutel] ?: 0) + 1
    }

    val teVerplaatsen = ArrayList<MediaItem>(uniekeDoelItems.size)
    for (doel in uniekeDoelItems.values) {
        if ((aantallen[doel.naam.lowercase(Locale.ROOT)] ?: 0) <= 1) {
            teVerplaatsen += doel
        }
    }

    for (item in directeKandidaten) {
        if ((aantallen[item.naam.lowercase(Locale.ROOT)] ?: 0) > 1) {
            overgeslagen += Overgeslagen(item, SlaOverReden.DUBBEL_IN_KEUZE)
        }
    }

    val verplaatsKoppelingen = ArrayList<Koppeling>(verplaatsKandidaatKoppelingen.size)
    for ((origineel, vervanging) in verplaatsKandidaatKoppelingen) {
        if ((aantallen[vervanging.naam.lowercase(Locale.ROOT)] ?: 0) > 1) {
            overgeslagen += Overgeslagen(origineel, SlaOverReden.DUBBEL_IN_KEUZE)
        } else {
            verplaatsKoppelingen += Koppeling(origineel, vervanging, moetVerplaatsen = true)
        }
    }

    return VerplaatsPlan(
        teVerplaatsen = teVerplaatsen,
        overgeslagen = overgeslagen,
        koppelingen = alInDoelKoppelingen + verplaatsKoppelingen,
    )
}

private val REDEN_VOLGORDE = listOf(
    SlaOverReden.NAAM_BESTAAT_AL,
    SlaOverReden.DUBBEL_IN_KEUZE,
    SlaOverReden.AL_IN_DOELMAP,
    SlaOverReden.ANDROID_MEDIA,
    SlaOverReden.BIBLIOTHEEK_MISLUKT,
)

private fun redenTekst(reden: SlaOverReden, aantal: Int): String = when (reden) {
    SlaOverReden.NAAM_BESTAAT_AL -> "naam bestaat al"
    SlaOverReden.DUBBEL_IN_KEUZE -> "dezelfde naam in keuze"
    SlaOverReden.AL_IN_DOELMAP -> if (aantal == 1) "staat er al" else "staan er al"
    SlaOverReden.ANDROID_MEDIA -> if (aantal == 1) "staat in Android/media" else "staan in Android/media"
    SlaOverReden.BIBLIOTHEEK_MISLUKT -> "kopie in Fotobibliotheek niet verplaatst"
}

/** Maakt een korte melding voor overgeslagen of mislukte foto's, of null als alles gelukt is. */
fun meldingOvergeslagen(overgeslagen: List<Overgeslagen>, mislukt: Int = 0): String? {
    if (overgeslagen.isEmpty() && mislukt <= 0) return null
    if (overgeslagen.isEmpty()) return "$mislukt niet verplaatst"

    val perReden = overgeslagen.groupBy { it.reden }
    val groepen = REDEN_VOLGORDE.mapNotNull { reden ->
        perReden[reden]?.let { reden to it }
    }
    val basis = if (groepen.size == 1) {
        val (reden, lijst) = groepen.first()
        "${overgeslagen.size} overgeslagen: ${redenTekst(reden, lijst.size)}"
    } else {
        "${overgeslagen.size} overgeslagen: " + groepen.joinToString(", ") { (reden, lijst) ->
            "${lijst.size} ${redenTekst(reden, lijst.size)}"
        }
    }
    return if (mislukt > 0) "$basis; $mislukt niet gelukt" else basis
}
