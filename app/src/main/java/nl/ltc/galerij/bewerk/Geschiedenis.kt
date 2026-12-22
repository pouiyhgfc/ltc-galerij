package nl.ltc.galerij.bewerk

data class Geschiedenis(val huidig: Bewerking = Bewerking(), val vorige: List<Bewerking> = emptyList())

fun Geschiedenis.doe(nieuw: Bewerking): Geschiedenis =
    if (nieuw == huidig) this else Geschiedenis(huidig = nieuw, vorige = vorige + huidig)

fun Geschiedenis.ongedaan(): Geschiedenis =
    if (vorige.isEmpty()) this else Geschiedenis(huidig = vorige.last(), vorige = vorige.dropLast(1))
