package nl.ltc.bestanden.kern

import java.util.Locale

object NaamRegels {
    private const val MAX_BYTES = 255
    /** Ook op de telefoon zelf: Android weigert deze tekens op gedeelde opslag. */
    private const val VERBODEN = "\\:*?\"<>|"

    /** Uitleg wat er mis is met een naam, of null als hij goed is. */
    fun fout(naam: String, opFat: Boolean): String? = when {
        naam.isBlank() -> "Vul een naam in."
        naam == "." || naam == ".." -> "Deze naam is van het systeem."
        '/' in naam || '\u0000' in naam -> "Een naam mag geen / bevatten."
        isEigenBestand(naam) -> "Deze naam gebruikt de app zelf."
        naam.toByteArray().size > MAX_BYTES -> "Deze naam is te lang."
        naam.any { it in VERBODEN || it < ' ' } -> "Een naam mag geen $VERBODEN bevatten."
        opFat && (naam.endsWith('.') || naam.endsWith(' ')) -> "Op een USB-stick mag een naam niet eindigen op een punt of spatie."
        else -> null
    }

    /** Android maakt op gedeelde opslag geen verschil tussen Foto.jpg en foto.jpg. */
    fun sleutel(naam: String): String = naam.lowercase(Locale.ROOT)

    fun gelijk(a: String, b: String) = sleutel(a) == sleutel(b)

    /** De eerste vrije naam: "a (2).txt", "a (3).txt", ... [bezet] krijgt een [sleutel]. */
    fun genummerd(naam: String, isMap: Boolean, bezet: (sleutel: String) -> Boolean): String {
        val punt = if (isMap) -1 else naam.lastIndexOf('.')
        val stam = if (punt > 0) naam.substring(0, punt) else naam
        val eind = if (punt > 0) naam.substring(punt) else ""
        var nummer = 2
        while (true) {
            val achter = " ($nummer)$eind"
            val poging = stam.kort(MAX_BYTES - achter.toByteArray().size) + achter
            if (!bezet(sleutel(poging))) return poging
            nummer++
        }
    }

    private fun String.kort(maxBytes: Int): String {
        var eind = length
        while (eind > 0 && substring(0, eind).toByteArray().size > maxBytes) eind -= if (eind > 1 && this[eind - 1].isLowSurrogate()) 2 else 1
        return substring(0, eind)
    }

    /** foto2 vóór foto10, zonder op hoofdletters te letten. */
    val volgorde: Comparator<String> = Comparator { a, b -> vergelijk(a, b).takeIf { it != 0 } ?: a.compareTo(b) }

    private fun vergelijk(a: String, b: String): Int {
        var i = 0
        var j = 0
        while (i < a.length && j < b.length) {
            val ca = a[i]
            val cb = b[j]
            if (ca in '0'..'9' && cb in '0'..'9') {
                var si = i
                var sj = j
                while (si < a.length && a[si] == '0') si++
                while (sj < b.length && b[sj] == '0') sj++
                var ei = si
                var ej = sj
                while (ei < a.length && a[ei] in '0'..'9') ei++
                while (ej < b.length && b[ej] in '0'..'9') ej++
                if (ei - si != ej - sj) return (ei - si) - (ej - sj)
                for (k in 0 until ei - si) if (a[si + k] != b[sj + k]) return a[si + k] - b[sj + k]
                i = ei
                j = ej
            } else {
                val verschil = ca.lowercaseChar() - cb.lowercaseChar()
                if (verschil != 0) return verschil
                i++
                j++
            }
        }
        return (a.length - i) - (b.length - j)
    }
}
