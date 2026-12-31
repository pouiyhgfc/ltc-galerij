package nl.ltc.bestanden.kern

import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException
import java.nio.channels.FileChannel
import java.nio.file.Files
import java.nio.file.LinkOption.NOFOLLOW_LINKS
import java.nio.file.StandardOpenOption
import java.nio.file.attribute.BasicFileAttributes
import java.security.MessageDigest
import java.util.concurrent.CancellationException

enum class Stap { TMP_GEMAAKT, TMP_HALF, TMP_KLAAR, GECONTROLEERD, OUD_IN_PRULLENBAK, HERNOEMD, GEMELD, BRON_WEG }

class BronVeranderdFout(val bron: File) : IOException("${bron.name} veranderde tijdens het kopiëren")
class ControleFout(val bron: File) : IOException("De kopie van ${bron.name} klopt niet")

/** Grootte en datum van een bestand, om te zien of het tussendoor veranderd is. */
internal data class Stand(val grootte: Long, val gewijzigd: Long)

internal fun stand(bestand: File): Stand =
    Files.readAttributes(bestand.toPath(), BasicFileAttributes::class.java, NOFOLLOW_LINKS).let { Stand(it.size(), it.lastModifiedTime().toMillis()) }

/** Zorgt dat namen in deze map echt op de opslag staan. Geeft false als deze opslag dat niet kan. */
fun syncMapOpSchijf(map: File): Boolean = try {
    FileChannel.open(map.toPath(), StandardOpenOption.READ).use { it.force(true) }
    true
} catch (_: IOException) {
    false
}

/** Kopieert één bestand naar een tijdelijk bestand en controleert het. Het krijgt hier nog niet zijn echte naam. */
class Kopieerder(private val opStap: (Stap) -> Unit = {}) {
    fun tijdelijkPad(doelMap: File, opdrachtId: String, nummer: Int) = File(doelMap, "$TIJDELIJK_BEGIN$opdrachtId-$nummer")

    /** @return de stand van de bron, om vlak vóór het wissen nog eens mee te vergelijken */
    internal fun schrijf(
        bron: File,
        tijdelijk: File,
        leesTerug: Boolean,
        bytesKlaar: (Long) -> Unit,
        gestopt: () -> Boolean,
    ): Stand {
        if (Files.exists(tijdelijk.toPath(), NOFOLLOW_LINKS)) throw BestaatAlFout(tijdelijk)
        var klaar = false
        try {
            val vooraf = stand(bron)
            val som = if (leesTerug) MessageDigest.getInstance("SHA-256") else null
            var gelezen = 0L
            FileInputStream(bron).use { invoer ->
                FileOutputStream(tijdelijk).use { uitvoer ->
                    opStap(Stap.TMP_GEMAAKT)
                    val blok = ByteArray(BLOK)
                    while (true) {
                        if (gestopt()) throw CancellationException("gestopt")
                        val n = invoer.read(blok)
                        if (n < 0) break
                        uitvoer.write(blok, 0, n)
                        som?.update(blok, 0, n)
                        if (gelezen == 0L) opStap(Stap.TMP_HALF)
                        gelezen += n
                        bytesKlaar(n.toLong())
                    }
                    uitvoer.fd.sync()
                }
            }
            opStap(Stap.TMP_KLAAR)
            if (stand(bron) != vooraf || gelezen != vooraf.grootte) throw BronVeranderdFout(bron)
            if (tijdelijk.length() != gelezen) throw ControleFout(bron)
            if (som != null && !som.digest().contentEquals(somVan(tijdelijk, gestopt))) throw ControleFout(bron)
            // lukt de datum niet, dan is de inhoud nog steeds goed
            tijdelijk.setLastModified(vooraf.gewijzigd)
            opStap(Stap.GECONTROLEERD)
            klaar = true
            return vooraf
        } finally {
            if (!klaar) tijdelijk.delete()
        }
    }

    companion object {
        private const val BLOK = 1 shl 20

        internal fun somVan(bestand: File, gestopt: () -> Boolean = { false }): ByteArray {
            val som = MessageDigest.getInstance("SHA-256")
            val blok = ByteArray(BLOK)
            FileInputStream(bestand).use { invoer ->
                while (true) {
                    if (gestopt()) throw CancellationException("gestopt")
                    val n = invoer.read(blok)
                    if (n < 0) break
                    som.update(blok, 0, n)
                }
            }
            return som.digest()
        }
    }
}
