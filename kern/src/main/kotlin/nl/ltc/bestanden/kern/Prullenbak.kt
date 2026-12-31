package nl.ltc.bestanden.kern

import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.nio.file.FileVisitResult
import java.nio.file.Files
import java.nio.file.LinkOption.NOFOLLOW_LINKS
import java.nio.file.Path
import java.nio.file.SimpleFileVisitor
import java.nio.file.attribute.BasicFileAttributes
import java.util.UUID
import kotlinx.serialization.SerializationException
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

enum class Reden { VERWIJDERD, OVERSCHREVEN }

@Serializable
data class PrulMeta(
    val id: String,
    /** Ten opzichte van de opslag, want een USB-stick krijgt soms een ander pad. */
    val oudPad: String,
    val isMap: Boolean,
    val grootte: Long,
    val verwijderdOp: Long,
    val reden: Reden,
    val opdrachtId: String? = null,
)

/** [meta] ontbreekt als meta.json beschadigd is; het bestand zelf blijft dan zichtbaar. */
data class PrulItem(val meta: PrulMeta?, val map: File, val inhoud: File, val opslag: Opslag) {
    val oudePlek: File? get() = meta?.let { File(opslag.wortel, it.oudPad) }
    val naam: String get() = oudePlek?.name ?: map.name
}

class KanNietWegFout(uitleg: String) : IOException(uitleg)

/** Per opslag een map met alles wat verwijderd is. Alleen hernoemen, nooit kopiëren; alleen hier wordt definitief gewist. */
class Prullenbak(private val opslagen: Opslagen, private val nu: () -> Long = System::currentTimeMillis) {
    private val json = Json { ignoreUnknownKeys = true }

    fun weg(bestand: File, reden: Reden, opdrachtId: String? = null): PrulItem {
        val opslag = opslagen.van(bestand) ?: throw KanNietWegFout("${bestand.name} staat niet op een bekende opslag")
        val pad = bestand.absolutePath
        val wortel = opslag.wortel.absolutePath
        if (pad == wortel || pad.ligtIn("$wortel/$PRULLENBAK_MAP")) throw KanNietWegFout("${bestand.name} kan niet weg")
        val a = Files.readAttributes(bestand.toPath(), BasicFileAttributes::class.java, NOFOLLOW_LINKS)
        val meta = PrulMeta(
            id = UUID.randomUUID().toString(),
            oudPad = pad.removePrefix(wortel).trimStart('/'),
            isMap = a.isDirectory,
            grootte = if (a.isDirectory) 0 else a.size(),
            verwijderdOp = nu(),
            reden = reden,
            opdrachtId = opdrachtId,
        )
        val item = PrulItem(meta, File(itemsMap(opslag), meta.id), File(File(itemsMap(opslag), meta.id), INHOUD), opslag)
        maakBak(opslag)
        if (!item.map.mkdir()) throw KanNietWegFout("De prullenbak kan niet gemaakt worden")
        try {
            FileOutputStream(File(item.map, META)).use {
                it.write(json.encodeToString(PrulMeta.serializer(), meta).toByteArray())
                it.fd.sync()
            }
            Hernoemer.hernoem(bestand, item.inhoud)
        } catch (fout: IOException) {
            ruimLegeItemMap(item)
            throw fout
        }
        return item
    }

    /** Nieuwste eerst. */
    fun alles(opslag: Opslag): List<PrulItem> = itemsMap(opslag).listFiles().orEmpty().mapNotNull { map ->
        val inhoud = File(map, INHOUD)
        if (Files.notExists(inhoud.toPath(), NOFOLLOW_LINKS)) return@mapNotNull null
        PrulItem(leesMeta(map, opslag), map, inhoud, opslag)
    }.sortedByDescending { it.meta?.verwijderdOp ?: 0 }

    /** Zet terug op de oude plek of op [doel]. Gooit [BestaatAlFout] als daar al iets staat. */
    fun zetTerug(item: PrulItem, doel: File? = null): File {
        val naar = doel ?: item.oudePlek ?: throw KanNietWegFout("De oude plek is onbekend")
        // is de stick eruit, dan zou mkdirs zijn map opnieuw maken op de verkeerde opslag
        if (!item.opslag.wortel.isDirectory) throw KanNietWegFout("De opslag is er niet meer")
        val ouder = naar.absoluteFile.parentFile
        if (!ouder.isDirectory && !ouder.mkdirs()) throw KanNietWegFout("De map ${ouder.name} kan niet gemaakt worden")
        Hernoemer.hernoem(item.inhoud, naar)
        ruimLegeItemMap(item)
        return naar
    }

    fun wisDefinitief(item: PrulItem) {
        val basis = itemsMap(item.opslag).toPath().toRealPath()
        if (item.map.toPath().toRealPath().parent != basis) throw KanNietWegFout("Dit staat niet in de prullenbak")
        wisBoom(item.inhoud)
        ruimLegeItemMap(item)
    }

    private fun itemsMap(opslag: Opslag) = File(File(opslag.wortel, PRULLENBAK_MAP), "items")

    private fun maakBak(opslag: Opslag) {
        if (!opslag.wortel.isDirectory) throw KanNietWegFout("De opslag is er niet meer")
        val items = itemsMap(opslag)
        if (!items.isDirectory && !items.mkdirs()) throw KanNietWegFout("De prullenbak kan niet gemaakt worden")
        // anders laten galerij-apps de weggegooide foto's zien
        val geenMedia = File(items.parentFile, ".nomedia")
        if (!geenMedia.exists()) runCatching { geenMedia.createNewFile() }
    }

    private fun leesMeta(map: File, opslag: Opslag): PrulMeta? = try {
        json.decodeFromString(PrulMeta.serializer(), File(map, META).readText()).takeIf { meta ->
            val plek = File(opslag.wortel, meta.oudPad)
            meta.oudPad.isNotBlank() && plek.toPath().normalize() == plek.toPath() && !meta.oudPad.ligtIn(PRULLENBAK_MAP)
        }
    } catch (_: IOException) {
        null
    } catch (_: SerializationException) {
        null
    }

    private fun ruimLegeItemMap(item: PrulItem) {
        if (!Files.notExists(item.inhoud.toPath(), NOFOLLOW_LINKS)) return
        File(item.map, META).delete()
        item.map.delete()
    }

    private companion object {
        const val META = "meta.json"
        const val INHOUD = "inhoud"
    }
}

/** Wist een bestand of een hele map, zonder koppelingen te volgen. Alleen voor de prullenbak en eigen tijdelijke bestanden. */
internal fun wisBoom(begin: File) {
    Files.walkFileTree(begin.toPath(), object : SimpleFileVisitor<Path>() {
        override fun visitFile(file: Path, attrs: BasicFileAttributes): FileVisitResult {
            Files.delete(file)
            return FileVisitResult.CONTINUE
        }

        override fun postVisitDirectory(dir: Path, exc: IOException?): FileVisitResult {
            if (exc != null) throw exc
            Files.delete(dir)
            return FileVisitResult.CONTINUE
        }
    })
}
