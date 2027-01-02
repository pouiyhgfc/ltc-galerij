package nl.ltc.updates

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

enum class Melding { GEEN_NET, VREEMD, VOL, MISLUKT, INGETROKKEN }

/** Alles wat er op het scherm staat, in de taal van de app. */
enum class Taal(
    private val land: Locale,
    val versie: String, val klaar: String, val bekijk: String, val download: String, val openen: String, val blijft: String,
    val stop: String, val werkBij: String, val later: String, val bezig: String, val teInstalleren: String, val bij: String,
    private val vandaag: String, private val gisteren: String, private val meldingen: List<String>,
    val nooit: String, val naar: String, val kijk: String, val vanzelf: String, val vanzelfAan: String, val vanzelfUit: String,
) {
    NL(
        Locale.forLanguageTag("nl-NL"),
        "Versie %s", "Versie %s staat klaar", "Bekijk", "Downloaden, %d%%", "Openen", "%s. Je instellingen blijven staan. De eerste keer vraagt Android of deze app updates mag installeren.",
        "Stop", "Bijwerken", "Later", "Kijken of er een update is", "Versie %s staat klaar om te installeren", "Je hebt de nieuwste versie. Gekeken: %s.",
        "vandaag", "gisteren",
        listOf(
            "Kijken lukte niet. Heb je internet?", "Deze update komt niet van de maker van deze app en is niet geïnstalleerd.",
            "Te weinig ruimte op je telefoon. Er is niets veranderd.", "Het downloaden lukte niet. Er is niets veranderd.", "Die update is ingetrokken. Je hebt de nieuwste versie.",
        ),
        "Nog niet naar updates gekeken", "Bijwerken naar %s", "Controleer op updates", "Vanzelf controleren", "Eén keer per dag, op GitHub", "Alleen als je op de knop tikt",
    ),
    EN(
        Locale.ENGLISH,
        "Version %s", "Version %s is ready", "View", "Downloading, %d%%", "Opening", "%s. Your settings stay. The first time, Android asks if this app may install updates.",
        "Stop", "Update", "Later", "Checking for updates", "Version %s is ready to install", "You're up to date. Checked %s.",
        "today", "yesterday",
        listOf(
            "Couldn't check. Are you online?", "This update isn't from the maker of this app, so it wasn't installed.",
            "Not enough space on your phone. Nothing changed.", "The download didn't work. Nothing changed.", "That update was withdrawn. You're up to date.",
        ),
        "Not checked for updates yet", "Update to %s", "Check for updates", "Check automatically", "Once a day, on GitHub", "Only when you tap the button",
    );

    fun melding(m: Melding) = meldingen[m.ordinal]

    fun moment(wanneer: Long, nu: LocalDate = LocalDate.now(), zone: ZoneId = ZoneId.systemDefault()): String {
        val t = Instant.ofEpochMilli(wanneer).atZone(zone)
        val uur = DateTimeFormatter.ofPattern("HH:mm", land).format(t)
        return when (t.toLocalDate()) {
            nu -> "$vandaag $uur"
            nu.minusDays(1) -> "$gisteren $uur"
            else -> DateTimeFormatter.ofPattern("d MMM yyyy", land).format(t)
        }
    }
}
