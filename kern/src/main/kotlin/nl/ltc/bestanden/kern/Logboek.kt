package nl.ltc.bestanden.kern

import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import kotlinx.serialization.SerializationException
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

data class OpenOpdracht(
    val opdracht: Opdracht,
    /** bron en het tijdelijke bestand ervan */
    val tijdelijk: List<Pair<File, File>>,
    /** bron en het doel dat klaar en gecontroleerd is */
    val kopieKlaar: List<Pair<File, File>>,
)

/**
 * Onthoudt welke opdracht bezig is, zodat de app na uitval weet wat er open stond.
 * Eén bestand per opdracht: eerst de opdracht, dan een regel per melding.
 */
class Logboek(private val map: File) {
    @Serializable
    private data class Regel(val wat: String, val bron: String, val naar: String)

    /** [tijdelijk]: elke bron met het tijdelijke bestand dat ervoor gemaakt gaat worden. In één keer, want elke regel apart bewaren kost tijd. */
    fun begin(opdracht: Opdracht, tijdelijk: List<Pair<File, File>> = emptyList()) {
        map.mkdirs()
        val bestand = bestand(opdracht.id)
        if (!bestand.createNewFile()) throw IOException("Deze opdracht staat al in het logboek")
        schrijf(bestand, (listOf(Json.encodeToString(Opdracht.serializer(), opdracht)) + tijdelijk.map { (bron, tmp) -> tekst(Regel(TIJDELIJK, bron.path, tmp.path)) }).joinToString("\n"))
    }

    /** Als de kopie zijn echte naam heeft, en vóór de bron weg mag. */
    fun kopieKlaar(id: String, bron: File, doel: File) = schrijf(bestand(id), tekst(Regel(KLAAR, bron.path, doel.path)))

    fun klaar(id: String) {
        bestand(id).delete()
    }

    fun open(): List<OpenOpdracht> = map.listFiles { f -> f.name.endsWith(EIND) }.orEmpty().sortedBy { it.lastModified() }.mapNotNull { bestand ->
        val tekst = bestand.readText()
        // een regel zonder einde is half geschreven
        val regels = tekst.substringBeforeLast('\n', "").lines().filter { it.isNotEmpty() }
        val opdracht = regels.firstOrNull()?.let { lees(Opdracht.serializer(), it) }
        if (opdracht == null) {
            bestand.delete() // uitgevallen vóór er iets gebeurde
            return@mapNotNull null
        }
        val meldingen = regels.drop(1).mapNotNull { lees(Regel.serializer(), it) }
        fun soort(wat: String) = meldingen.filter { it.wat == wat }.map { File(it.bron) to File(it.naar) }
        OpenOpdracht(opdracht, soort(TIJDELIJK), soort(KLAAR))
    }

    private fun tekst(regel: Regel) = Json.encodeToString(Regel.serializer(), regel)

    private fun schrijf(bestand: File, tekst: String) = FileOutputStream(bestand, true).use {
        it.write((tekst + "\n").toByteArray())
        it.fd.sync()
    }

    private fun <T> lees(vorm: kotlinx.serialization.KSerializer<T>, tekst: String): T? = try {
        Json.decodeFromString(vorm, tekst)
    } catch (_: SerializationException) {
        null
    }

    private fun bestand(id: String) = File(map, id + EIND)

    private companion object {
        const val EIND = ".opdracht"
        const val TIJDELIJK = "tijdelijk"
        const val KLAAR = "klaar"
    }
}
