package nl.ltc.galerij.regels

/**
 * Herkent mappen van WhatsApp, Telegram en LINE, behalve alles onder de Fotobibliotheek.
 * Die staan niet op de Kaart, en in Alles alleen als dat aanstaat ([Voorkeuren]).
 * Overgenomen uit taak T-04 van de vroegere Aves-fork (zelfde regel en testgevallen).
 */
object Verbergregel {
    const val BIBLIOTHEEK = "/storage/emulated/0/Pictures/Fotobibliotheek"

    private val bibliotheekKlein = BIBLIOTHEEK.lowercase()

    private val segmentPatroon = Regex(
        """(^|[^a-z0-9])(whatsapp|telegram)|(^|[^a-z0-9])line([^a-z0-9]|$)""",
        RegexOption.IGNORE_CASE,
    )

    /** @param map absoluut mappad zonder slash aan het eind */
    fun isVerborgen(map: String?): Boolean {
        if (map.isNullOrEmpty()) return false
        val klein = map.lowercase()
        if (klein == bibliotheekKlein || klein.startsWith("$bibliotheekKlein/")) return false
        return map.split('/').any { segmentPatroon.containsMatchIn(it) }
    }
}
