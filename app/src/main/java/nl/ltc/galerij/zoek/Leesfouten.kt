package nl.ltc.galerij.zoek

/** korter dan dit: dan lijkt bijna alles er wel op */
const val KORTSTE_MET_FOUT = 6
private const val LANG_WOORD = 9

/**
 * Staat [woord] in [tekst], op een enkele leesfout na? "bouziani" vindt ook "b0uziani", "bouzianl" en "ptstbouziani",
 * de machineleesbare regel van een paspoort. Beide genormaliseerd.
 */
fun lijktErop(tekst: String, woord: String): Boolean {
    if (woord.length < KORTSTE_MET_FOUT) return false
    val gezocht = zonderVerwarring(woord)
    val gelezen = zonderVerwarring(tekst)
    val fouten = if (woord.length >= LANG_WOORD) 2 else 1
    return gelezen.split(NIET_IN_WOORD).any { deel ->
        when {
            deel.length < gezocht.length - fouten -> false
            deel.length <= gezocht.length + fouten -> verschil(deel, gezocht, fouten) <= fouten
            // er zit iets aan vast: alleen het begin of het eind mag het woord zijn
            else -> verschil(deel.take(gezocht.length), gezocht, 1) <= 1 || verschil(deel.takeLast(gezocht.length), gezocht, 1) <= 1
        }
    }
}

private val NIET_IN_WOORD = Regex("[^\\p{L}\\p{N}]+")

/** Cijfers die een lezer vaak voor letters aanziet, en andersom. */
private fun zonderVerwarring(tekst: String): String =
    tekst.replace('0', 'o').replace('1', 'i').replace('5', 's').replace('8', 'b')

/** Aantal letters dat anders, te veel of te weinig is (Levenshtein); stopt zodra het meer dan [meest] is. */
internal fun verschil(a: String, b: String, meest: Int): Int {
    var vorige = IntArray(b.length + 1) { it }
    for (i in 1..a.length) {
        val rij = IntArray(b.length + 1)
        rij[0] = i
        var laagste = i
        for (j in 1..b.length) {
            rij[j] = minOf(rij[j - 1] + 1, vorige[j] + 1, vorige[j - 1] + if (a[i - 1] == b[j - 1]) 0 else 1)
            laagste = minOf(laagste, rij[j])
        }
        if (laagste > meest) return laagste
        vorige = rij
    }
    return vorige[b.length]
}
