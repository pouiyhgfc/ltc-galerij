package nl.ltc.galerij.ui

/** Hooguit zoveel foto's en video's in één keer delen via Android. */
const val MAX_DELEN = 100

/** Gekozen foto's en video's, onthouden op id zodat de keuze blijft kloppen als de lijst verandert. */
data class Keuze(val ids: Set<Long> = emptySet()) {
    val actief: Boolean get() = ids.isNotEmpty()
    val aantal: Int get() = ids.size

    operator fun contains(id: Long): Boolean = id in ids

    /** Ingedrukt houden: kiezen begint en deze foto is gekozen (blijft aan als hij dat al was). */
    fun begin(id: Long): Keuze = Keuze(ids + id)

    /** Tikken tijdens het kiezen: aan- of uitzetten; de laatste uitzetten stopt het kiezen. */
    fun tik(id: Long): Keuze = if (!actief) this else Keuze(if (id in ids) ids - id else ids + id)

    /** Na het verwijderen: deze ids uit de keuze halen; blijft er niets over, dan stopt het kiezen. */
    fun verwijder(weg: Set<Long>): Keuze = Keuze(ids - weg)

    fun stop(): Keuze = LEEG

    companion object {
        val LEEG = Keuze()
    }
}

fun magDelen(aantal: Int): Boolean = aantal in 1..MAX_DELEN

fun deelMime(mimes: Collection<String>): String {
    val geldig = mimes.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
    if (geldig.isEmpty()) return "*/*"
    if (geldig.size == 1) return geldig.first()
    val soorten = geldig.map { if ('/' in it) it.substringBefore('/') else "" }.distinct()
    return if (soorten.size == 1 && soorten.first().isNotEmpty()) "${soorten.first()}/*" else "*/*"
}
