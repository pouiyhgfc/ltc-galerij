package nl.ltc.bestanden.kern

import java.io.File
import java.io.IOException
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.LinkOption.NOFOLLOW_LINKS
import java.nio.file.StandardCopyOption.ATOMIC_MOVE

class BestaatAlFout(val doel: File) : IOException("Er staat al iets met de naam ${doel.name}")
class AndereOpslagFout(val doel: File) : IOException("${doel.name} ligt op een andere opslag")

/**
 * De enige plek in de app die hernoemt. ATOMIC_MOVE en File.renameTo overschrijven een bestaand bestand zonder iets te zeggen,
 * en Files.move zonder opties kopieert stil naar een andere opslag en wist de bron. Daarom altijd hierlangs.
 */
object Hernoemer {
    fun hernoem(bron: File, doel: File) {
        val van = bron.toPath()
        val naar = doel.toPath()
        if (alleenAndereLetters(bron, doel)) {
            // rechtstreeks doet Linux hier niets, zonder fout. Valt de app ertussenin uit, dan heet het bestand "foto (2).jpg".
            val bezet = doel.absoluteFile.parentFile.list().orEmpty().mapTo(HashSet()) { NaamRegels.sleutel(it) }
            val tussen = File(doel.parentFile, NaamRegels.genummerd(doel.name, bron.isDirectory) { it in bezet })
            hernoem(bron, tussen)
            return hernoem(tussen, doel)
        }
        // notExists is ook onwaar als Android het niet kan zeggen; dan liever niet doorgaan
        if (!Files.notExists(naar, NOFOLLOW_LINKS)) throw BestaatAlFout(doel)
        try {
            Files.move(van, naar, ATOMIC_MOVE)
        } catch (_: AtomicMoveNotSupportedException) {
            throw AndereOpslagFout(doel)
        }
    }

    /** foto.jpg naar Foto.jpg: op Android is dat hetzelfde bestand. */
    private fun alleenAndereLetters(bron: File, doel: File) =
        bron.name != doel.name && NaamRegels.gelijk(bron.name, doel.name) && bron.absoluteFile.parentFile == doel.absoluteFile.parentFile &&
            Files.exists(doel.toPath(), NOFOLLOW_LINKS) && Files.isSameFile(bron.toPath(), doel.toPath()) &&
            bron.absoluteFile.parentFile?.list().orEmpty().none { it == doel.name }
}
