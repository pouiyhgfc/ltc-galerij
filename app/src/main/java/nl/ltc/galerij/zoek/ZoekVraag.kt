package nl.ltc.galerij.zoek

import java.text.Normalizer
import java.time.DateTimeException
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.TemporalAdjusters

enum class Soort(val label: String) {
    FOTO("Foto's"),
    VIDEO("Video's"),
    SCHERMAFBEELDING("Schermafbeeldingen"),
}

/** Van en tot en met. */
data class Periode(val van: LocalDate, val tot: LocalDate)

/** Een zoekvraag, uitgesplitst: "strand japan 2026" is tekst "strand", land JP en heel 2026. */
data class ZoekVraag(
    val tekst: String = "",
    /** wat er niet op mag staan: "zonsondergang zonder mensen" */
    val zonder: String = "",
    val periode: Periode? = null,
    /** alleen een maand, in elk jaar: "december" */
    val maand: Int? = null,
    val land: String? = null,
    val plaats: Plaats? = null,
    val soort: Soort? = null,
    val map: String? = null,
    /** een getypt jaar kan ook als getal op de foto staan */
    val jaarOpFoto: String? = null,
) {
    /** getallen herkent het beeldmodel niet; die staan in de tekst of de naam */
    val alleenCijfers: Boolean get() = tekst.isNotEmpty() && tekst.any { it.isDigit() } && tekst.none { it.isLetter() }
    val heeftFilter: Boolean get() = periode != null || maand != null || land != null || plaats != null || soort != null || map != null
    val isLeeg: Boolean get() = tekst.isBlank() && !heeftFilter
}

/** Kleine letters zonder accenten, zodat "cafe" ook "Café" vindt, en "12,50" gelijk aan "12.50". */
fun normaliseer(tekst: String): String =
    Normalizer.normalize(tekst.lowercase(), Normalizer.Form.NFD).replace(ACCENTEN, "")
        .replace(KOMMA, ".").replace(WIT, " ").trim()

private val KOMMA = Regex("(?<=\\d),(?=\\d)")
private val SCHEIDING = Regex("\\s+|,(?!\\d)|(?<!\\d),")

private val ACCENTEN = Regex("[\\u0300-\\u036f]")
private val WIT = Regex("\\s+")

private val MAANDEN = mapOf(
    "januari" to 1, "februari" to 2, "maart" to 3, "april" to 4, "mei" to 5, "juni" to 6, "juli" to 7,
    "augustus" to 8, "september" to 9, "oktober" to 10, "november" to 11, "december" to 12,
)

/** alleen met een dag of jaar erbij, want "jan" is ook een naam */
private val MAANDEN_KORT = mapOf(
    "jan" to 1, "feb" to 2, "mrt" to 3, "apr" to 4, "jun" to 6, "jul" to 7, "aug" to 8, "sep" to 9, "sept" to 9,
    "okt" to 10, "nov" to 11, "dec" to 12,
)

private val SOORTEN = mapOf(
    "video" to Soort.VIDEO, "video's" to Soort.VIDEO, "videos" to Soort.VIDEO,
    "filmpje" to Soort.VIDEO, "filmpjes" to Soort.VIDEO,
    "screenshot" to Soort.SCHERMAFBEELDING, "screenshots" to Soort.SCHERMAFBEELDING,
    "schermafbeelding" to Soort.SCHERMAFBEELDING, "schermafbeeldingen" to Soort.SCHERMAFBEELDING,
)

private val LAND_BIJNAMEN = mapOf(
    "holland" to "NL", "amerika" to "US", "usa" to "US", "engeland" to "GB", "korea" to "KR", "china" to "CN",
    "vk" to "GB",
)

private val VULWOORDEN = setOf("foto", "foto's", "fotos", "plaatje", "plaatjes", "afbeelding", "afbeeldingen", "beelden", "alle", "mijn", "de", "het", "een")
private val VOORZETSELS = setOf("in", "uit", "van", "op", "tijdens", "sinds", "met", "bij", "en", "om")
private val DATUM_CIJFERS = Regex("""(\d{1,2})[-/.](\d{1,2})[-/.](\d{4})""")

/**
 * Staat [plek] als los woord in de map: ".../2026-11 Japan" hoort bij Japan. Voor foto's zonder locatie,
 * zoals die van WhatsApp.
 */
internal fun mapNoemt(map: String, plek: String): Boolean {
    val gezocht = normaliseer(plek)
    return gezocht.isNotEmpty() && Regex("(?<!\\p{L})${Regex.escape(gezocht)}(?!\\p{L})").containsMatchIn(normaliseer(map))
}

/**
 * Haalt datum, land en soort uit wat er getypt is; de rest is waar inhoudelijk op gezocht wordt.
 * [landen] zijn de landen waar foto's van zijn: genormaliseerde naam → code; [plaatsen] net zo, zie [plaatsSleutel].
 */
fun leesZoekVraag(
    invoer: String,
    vandaag: LocalDate,
    landen: Map<String, String>,
    plaatsen: Map<String, Plaats> = emptyMap(),
): ZoekVraag {
    val w = invoer.lowercase().replace('’', '\'').split(SCHEIDING).filter { it.isNotBlank() }
    val rest = ArrayList<String>()
    var periode: Periode? = null
    var maand: Int? = null
    var land: String? = null
    var plaats: Plaats? = null
    var soort: Soort? = null
    var jaarOpFoto: String? = null

    fun jaarOp(i: Int): Int? = w.getOrNull(i)?.takeIf { it.length == 4 }?.toIntOrNull()?.takeIf { it in 1990..vandaag.year + 1 }
    fun maandOp(i: Int, kort: Boolean): Int? = w.getOrNull(i)?.removeSuffix(".")?.let { MAANDEN[it] ?: if (kort) MAANDEN_KORT[it] else null }

    /** "in" van "in japan" hoort bij het filter en niet bij de zoektekst */
    fun gebruikt() {
        while (rest.isNotEmpty() && rest.last() in VOORZETSELS) rest.removeAt(rest.lastIndex)
    }

    var i = 0
    while (i < w.size) {
        val woord = w[i]
        val dag = woord.toIntOrNull()?.takeIf { it in 1..31 && woord.length <= 2 }
        val cijfers = DATUM_CIJFERS.matchEntire(woord)

        // 12 december 2026
        val dagMaand = if (dag != null) maandOp(i + 1, kort = true) else null
        if (dag != null && dagMaand != null) {
            val jaar = jaarOp(i + 2)
            val datum = datumOfNull(jaar ?: vandaag.year, dagMaand, dag)
                ?.let { if (jaar == null && it > vandaag) it.minusYears(1) else it }
            if (datum != null) {
                periode = Periode(datum, datum)
                gebruikt()
                i += if (jaar != null) 3 else 2
                continue
            }
        }
        // 12-12-2026
        if (cijfers != null) {
            val (d, m, j) = cijfers.destructured
            val datum = datumOfNull(j.toInt(), m.toInt(), d.toInt())
            if (datum != null) {
                periode = Periode(datum, datum)
                gebruikt()
                i++
                continue
            }
        }
        // december 2026
        val metJaar = maandOp(i, kort = true)
        val jaarErna = jaarOp(i + 1)
        if (metJaar != null && jaarErna != null) {
            val ym = YearMonth.of(jaarErna, metJaar)
            periode = Periode(ym.atDay(1), ym.atEndOfMonth())
            gebruikt()
            i += 2
            continue
        }
        // december
        val losseMaand = maandOp(i, kort = false)
        if (losseMaand != null) {
            maand = losseMaand
            gebruikt()
            i++
            continue
        }
        // 2026
        val jaar = jaarOp(i)
        if (jaar != null) {
            periode = Periode(LocalDate.of(jaar, 1, 1), LocalDate.of(jaar, 12, 31))
            jaarOpFoto = woord
            gebruikt()
            i++
            continue
        }
        // vandaag, vorige week
        val gesproken = gesprokenPeriode(woord, w.getOrNull(i + 1), vandaag)
        if (gesproken != null) {
            periode = gesproken.first
            gebruikt()
            i += gesproken.second
            continue
        }
        // japan, verenigde staten, kyoto
        var gevonden: String? = null
        var gevondenPlaats: Plaats? = null
        var lengte = minOf(3, w.size - i)
        while (lengte >= 1) {
            val naam = normaliseer(w.subList(i, i + lengte).joinToString(" "))
            gevonden = landen[naam] ?: LAND_BIJNAMEN[naam]?.takeIf { it in landen.values }
            if (gevonden == null) gevondenPlaats = plaatsen[plaatsSleutel(naam)]
            if (gevonden != null || gevondenPlaats != null) break
            lengte--
        }
        if (gevonden != null || gevondenPlaats != null) {
            if (gevonden != null) land = gevonden else plaats = gevondenPlaats
            gebruikt()
            i += lengte
            continue
        }
        val gevondenSoort = SOORTEN[woord]
        if (gevondenSoort != null) {
            soort = gevondenSoort
        } else {
            rest += woord
        }
        i++
    }

    val knip = rest.indexOf("zonder")
    val tekst = zonderVulling(if (knip >= 0) rest.take(knip) else rest)
    return ZoekVraag(
        tekst = tekst,
        zonder = if (knip >= 0 && tekst.isNotEmpty()) zonderVulling(rest.drop(knip + 1)) else "",
        periode = periode,
        maand = maand,
        land = land,
        plaats = plaats,
        soort = soort,
        // alleen als er verder niets gevraagd is, anders gaat het om het jaar
        jaarOpFoto = jaarOpFoto.takeIf { w.size == 1 },
    )
}

/** "foto's van een kat" → "kat"; "kat op het bed" blijft heel. */
private fun zonderVulling(woorden: List<String>): String = woorden
    .dropWhile { it in VULWOORDEN || it in VOORZETSELS }
    .dropLastWhile { it in VULWOORDEN || it in VOORZETSELS }
    .joinToString(" ")

private fun datumOfNull(jaar: Int, maand: Int, dag: Int): LocalDate? = try {
    LocalDate.of(jaar, maand, dag)
} catch (_: DateTimeException) {
    null
}

/** De periode en hoeveel woorden die besloeg. */
private fun gesprokenPeriode(woord: String, volgende: String?, vandaag: LocalDate): Pair<Periode, Int>? {
    when (woord) {
        "vandaag" -> return Periode(vandaag, vandaag) to 1
        "gisteren" -> return vandaag.minusDays(1).let { Periode(it, it) } to 1
        "eergisteren" -> return vandaag.minusDays(2).let { Periode(it, it) } to 1
    }
    val terug = when (woord) {
        "deze", "dit" -> 0L
        "vorige", "vorig", "afgelopen" -> 1L
        else -> return null
    }
    val periode = when (volgende) {
        "week" -> {
            val maandag = vandaag.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)).minusWeeks(terug)
            Periode(maandag, maandag.plusDays(6))
        }
        "maand" -> YearMonth.from(vandaag).minusMonths(terug).let { Periode(it.atDay(1), it.atEndOfMonth()) }
        "jaar" -> (vandaag.year - terug.toInt()).let { Periode(LocalDate.of(it, 1, 1), LocalDate.of(it, 12, 31)) }
        "weekend" -> {
            val zaterdag = vandaag.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)).plusDays(5).minusWeeks(terug)
            Periode(zaterdag, zaterdag.plusDays(1))
        }
        else -> return null
    }
    return periode to 2
}

/**
 * Staan alle woorden van [zoek] in [tekst]? Beide genormaliseerd. Korte woorden moeten los staan,
 * anders vindt "ei" ook "meeting". Getallen mogen niet midden in een langer getal staan: "2580" vindt
 * wel "NL2580A", maar niet "1258012".
 */
fun bevatAlles(tekst: String, zoek: List<String>): Boolean = zoek.all { woord ->
    val isGetal = woord.first().isDigit() && woord.last().isDigit()
    if (!isGetal && (woord.length > 3 || woord.any { it.code > 0x2E80 })) {
        tekst.contains(woord)
    } else {
        fun grens(teken: Char) = if (isGetal) !teken.isDigit() else !teken.isLetterOrDigit()
        var plek = tekst.indexOf(woord)
        while (plek >= 0) {
            val los = (plek == 0 || grens(tekst[plek - 1])) &&
                (plek + woord.length == tekst.length || grens(tekst[plek + woord.length]))
            if (los) return@all true
            plek = tekst.indexOf(woord, plek + 1)
        }
        false
    }
}
