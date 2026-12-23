package nl.ltc.galerij.zoek

/** zo veel stukjes tekst kan het model aan, inclusief begin en eind */
const val TEKST_LENGTE = 77

private const val BEGIN = 49406
private const val EIND = 49407
private const val WOORDEINDE = "</w>"
private val STUKKEN = Regex("""'s|'t|'re|'ve|'m|'ll|'d|\p{L}+|\p{N}|[^\s\p{L}\p{N}]+""")

/**
 * Knipt Engelse tekst in de stukjes die CLIP kent (byte-pair-codering uit openai/CLIP, MIT).
 * [regels] is de inhoud van `assets/zoek/merges.txt`.
 */
class ClipWoorden(regels: Sequence<String>) {
    private val tekenVanByte = bytesNaarTekens()
    private val rang = HashMap<Pair<String, String>, Int>(100_000)
    private val nummer = HashMap<String, Int>(100_000)

    init {
        // volgorde van de nummers: losse bytes, bytes aan een woordeinde, dan alle samenvoegingen
        val tekens = tekenVanByte.entries.map { it.value.toString() }
        tekens.forEach { nummer[it] = nummer.size }
        tekens.forEach { nummer[it + WOORDEINDE] = nummer.size }
        for (regel in regels) {
            if (regel.startsWith("#version") || regel.isBlank()) continue
            val (links, rechts) = regel.split(' ')
            rang[links to rechts] = rang.size
            nummer[links + rechts] = nummer.size
        }
    }

    /** Nummers met begin- en eindteken; te lange tekst wordt afgekapt. */
    fun codeer(tekst: String): IntArray {
        val uit = ArrayList<Int>()
        for (stuk in STUKKEN.findAll(tekst.lowercase())) {
            val tekens = stuk.value.toByteArray().map { tekenVanByte.getValue(it.toInt() and 0xFF).toString() }
            samenvoegen(tekens).mapNotNullTo(uit) { nummer[it] }
        }
        return intArrayOf(BEGIN) + uit.take(TEKST_LENGTE - 2) + EIND
    }

    private fun samenvoegen(tekens: List<String>): List<String> {
        val woord = tekens.toMutableList()
        woord[woord.lastIndex] = woord.last() + WOORDEINDE
        while (woord.size > 1) {
            val beste = (0 until woord.lastIndex).minBy { rang[woord[it] to woord[it + 1]] ?: Int.MAX_VALUE }
            val paar = woord[beste] to woord[beste + 1]
            if (paar !in rang) break
            var i = 0
            while (i < woord.lastIndex) {
                if (woord[i] == paar.first && woord[i + 1] == paar.second) {
                    woord[i] = paar.first + paar.second
                    woord.removeAt(i + 1)
                }
                i++
            }
        }
        return woord
    }
}

/** Elke byte een zichtbaar teken; onzichtbare bytes krijgen een teken vanaf 256. Volgorde telt. */
private fun bytesNaarTekens(): Map<Int, Char> {
    val zichtbaar = (33..126) + (161..172) + (174..255)
    val uit = LinkedHashMap<Int, Char>()
    zichtbaar.forEach { uit[it] = it.toChar() }
    var extra = 256
    for (b in 0..255) if (b !in uit) uit[b] = (extra++).toChar()
    return uit
}
