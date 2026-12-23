package nl.ltc.galerij.zoek

/** Na deze woorden blijft het Engelse lidwoord staan: "kat op bed" → "a cat on a bed", maar "rode bus" → "red bus". */
private val KOPPELWOORDEN = setOf("met", "zonder", "in", "op", "bij", "aan", "onder", "naast", "en", "van")
private val LIDWOORD = Regex("^(a|an|the) ")
private const val LANGSTE_GROEP = 3

/**
 * Zet een Nederlandse zoekvraag woord voor woord om naar Engels, want daarmee is het beeldmodel getraind.
 * [woorden] is de lijst uit `assets/zoek/woorden.tsv`. Onbekende woorden en Engels gaan er ongewijzigd door.
 */
class Vertaler(private val woorden: Map<String, String>) {

    fun kent(woord: String): Boolean = woord in woorden

    fun naarEngels(vraag: String): String {
        val delen = vraag.lowercase().split(' ', '\t', '\n', ',').filter { it.isNotBlank() }
        val uit = ArrayList<String>()
        var vorige: String? = null
        var i = 0
        while (i < delen.size) {
            var aantal = minOf(LANGSTE_GROEP, delen.size - i)
            var vertaald: String? = null
            while (aantal >= 1) {
                vertaald = woorden[delen.subList(i, i + aantal).joinToString(" ")]
                if (vertaald != null || aantal == 1) break
                aantal--
            }
            var tekst = vertaald ?: samengesteld(delen[i]) ?: delen[i]
            if (uit.isNotEmpty() && vorige !in KOPPELWOORDEN) tekst = tekst.replace(LIDWOORD, "")
            if (tekst.isNotEmpty()) {
                uit += tekst
                vorige = delen[i + aantal - 1]
            }
            i += aantal
        }
        return uit.joinToString(" ")
    }

    /** "wijnglas" staat er niet in, maar "wijn" en "glas" wel. De langste twee delen winnen. */
    private fun samengesteld(woord: String): String? {
        for (knip in woord.length - 3 downTo 3) {
            val eind = woorden[woord.substring(knip)] ?: continue
            val begin = woord.substring(0, knip)
            val start = woorden[begin] ?: woorden[begin.removeSuffix("s")] ?: continue
            return "$start ${eind.replace(LIDWOORD, "")}"
        }
        return null
    }

    companion object {
        fun lees(regels: Sequence<String>): Vertaler = Vertaler(
            regels.mapNotNull { regel ->
                val tab = regel.indexOf('\t')
                if (tab <= 0) null else regel.substring(0, tab) to regel.substring(tab + 1)
            }.toMap(HashMap(32_000)),
        )
    }
}
