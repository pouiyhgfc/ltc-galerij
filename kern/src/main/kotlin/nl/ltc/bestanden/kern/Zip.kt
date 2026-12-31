package nl.ltc.bestanden.kern

import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.nio.charset.Charset
import java.util.concurrent.CancellationException
import java.util.zip.CRC32
import java.util.zip.ZipEntry
import java.util.zip.ZipException
import java.util.zip.ZipFile

data class ZipRegel(val naam: String, val isMap: Boolean, val grootte: Long)

class ZipFout(uitleg: String) : IOException(uitleg)

/** Een zip bekijken en uitpakken. Uitpakken gebeurt in een tijdelijke map die pas aan het eind zijn echte naam krijgt. */
class Zip(private val logboek: Logboek, private val opslagen: Opslagen, private val vrij: (File) -> Long = File::getUsableSpace) {

    fun inhoud(zip: File): List<ZipRegel> = openZip(zip) { bestand ->
        bestand.entries().asSequence().map { ZipRegel(it.name, it.isDirectory, it.size.coerceAtLeast(0)) }.toList()
    }

    /** @return de nieuwe map naast de zip, of in [naar] */
    fun pakUit(zip: File, naar: File = zip.absoluteFile.parentFile, bytesKlaar: (Long) -> Unit = {}, gestopt: () -> Boolean = { false }): File {
        val opFat = opslagen.van(naar)?.isFat ?: throw ZipFout("De doelmap is er niet meer")
        val opdracht = Opdracht.nieuw(Soort.KOPIEER, listOf(zip.path), naar.path)
        val tijdelijk = Kopieerder().tijdelijkPad(naar, opdracht.id, 0)
        logboek.begin(opdracht)
        logboek.tijdelijk(opdracht.id, zip, tijdelijk)
        try {
            openZip(zip) { bestand ->
                val regels = bestand.entries().asSequence().toList()
                val totaal = regels.sumOf { it.size.coerceAtLeast(0) }
                if (vrij(naar) < totaal + MARGE) throw ZipFout("Er is te weinig ruimte om uit te pakken")
                if (!tijdelijk.mkdir()) throw ZipFout("Hier kan niets bewaard worden")
                for (regel in regels) {
                    val doel = plek(tijdelijk, regel.name, opFat)
                    if (regel.isDirectory) {
                        if (!doel.isDirectory && !doel.mkdirs()) throw ZipFout("Dubbele naam in de zip: ${regel.name}")
                    } else {
                        pakUit(bestand, regel, doel, bytesKlaar, gestopt)
                    }
                }
            }
            val bezet = naar.list().orEmpty().mapTo(HashSet()) { NaamRegels.sleutel(it) }
            val naam = zip.nameWithoutExtension.trim().ifEmpty { "zip" }
            val doel = File(naar, if (NaamRegels.sleutel(naam) in bezet) NaamRegels.genummerd(naam, true) { it in bezet } else naam)
            Hernoemer.hernoem(tijdelijk, doel)
            return doel
        } finally {
            if (tijdelijk.exists()) wisBoom(tijdelijk)
            logboek.klaar(opdracht.id)
        }
    }

    private fun pakUit(zip: ZipFile, regel: ZipEntry, doel: File, bytesKlaar: (Long) -> Unit, gestopt: () -> Boolean) {
        doel.parentFile.let { if (!it.isDirectory && !it.mkdirs()) throw ZipFout("Dubbele naam in de zip: ${regel.name}") }
        if (!doel.createNewFile()) throw ZipFout("Dubbele naam in de zip: ${regel.name}")
        val som = CRC32()
        var geschreven = 0L
        zip.getInputStream(regel).use { invoer ->
            FileOutputStream(doel).use { uitvoer ->
                val blok = ByteArray(1 shl 16)
                while (true) {
                    if (gestopt()) throw CancellationException("gestopt")
                    val n = invoer.read(blok)
                    if (n < 0) break
                    geschreven += n
                    // een zip die meer bevat dan hij zegt, vult anders ongemerkt de telefoon
                    if (regel.size in 0 until geschreven) throw ZipFout("${regel.name} is groter dan de zip aangeeft")
                    uitvoer.write(blok, 0, n)
                    som.update(blok, 0, n)
                    bytesKlaar(n.toLong())
                }
                uitvoer.fd.sync()
            }
        }
        // ZipFile controleert dit zelf niet
        if (regel.crc >= 0 && regel.crc != som.value) throw ZipFout("${regel.name} is beschadigd")
        if (regel.lastModifiedTime != null) doel.setLastModified(regel.lastModifiedTime.toMillis())
    }

    /** Een naam uit de zip mag nooit buiten de map uitkomen. */
    private fun plek(map: File, naam: String, opFat: Boolean): File {
        val delen = naam.replace('\\', '/').split('/').filter { it.isNotEmpty() && it != "." }
        if (naam.startsWith('/') || delen.isEmpty() || delen.any { it == ".." }) throw ZipFout("Onveilige naam in de zip: $naam")
        for (deel in delen) NaamRegels.fout(deel, opFat)?.let { throw ZipFout("$deel: $it") }
        return delen.fold(map) { m, deel -> File(m, deel) }
    }

    private fun <T> openZip(zip: File, wat: (ZipFile) -> T): T = try {
        try {
            ZipFile(zip).use(wat)
        } catch (fout: ZipException) {
            if (fout is ZipException && ("bad entry name" in fout.message.orEmpty() || "invalid CEN" in fout.message.orEmpty())) {
                ZipFile(zip, Charset.forName("IBM437")).use(wat) // oude zips zonder UTF-8-namen
            } else {
                throw fout
            }
        }
    } catch (fout: ZipException) {
        throw ZipFout(if ("encrypted" in fout.message.orEmpty()) "Deze zip heeft een wachtwoord" else "Deze zip is beschadigd of geen echte zip")
    }

    private companion object {
        const val MARGE = 64L shl 20
    }
}
