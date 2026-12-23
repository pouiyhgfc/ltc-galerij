package nl.ltc.galerij.miniatuur

import android.content.Context
import android.graphics.Bitmap
import android.util.Size
import coil3.ImageLoader
import coil3.asImage
import coil3.decode.DataSource
import coil3.fetch.FetchResult
import coil3.fetch.Fetcher
import coil3.fetch.ImageFetchResult
import coil3.key.Keyer
import coil3.memory.MemoryCache
import coil3.request.Options
import kotlinx.coroutines.Dispatchers
import nl.ltc.galerij.index.MapInfo
import nl.ltc.galerij.index.MediaItem
import nl.ltc.galerij.index.mediaUri

/**
 * Model voor Coil: de miniatuur van een item. Gebruik `AsyncImage(model = Miniatuur(item), ...)`.
 * Haalt de kant-en-klare miniatuur van Android (ContentResolver.loadThumbnail), ook voor video's.
 */
data class Miniatuur(val id: Long, val isVideo: Boolean, val generatie: Long) {
    constructor(item: MediaItem) : this(item.id, item.isVideo, item.generatie)
}

/** Omslag van een map (het nieuwste item). */
val MapInfo.omslag: Miniatuur get() = Miniatuur(omslagId, omslagIsVideo, omslagGeneratie)

/** ruim genoeg voor drie foto's naast elkaar */
const val MINIATUUR_PX = 512

/** Meer tegelijk maakt snel scrollen juist trager. */
private const val TEGELIJK = 8

/** Sleutel voor het geheugen; met generatie, zodat een gewijzigd bestand een nieuwe miniatuur krijgt. */
fun Miniatuur.sleutel(): String = "miniatuur-$id-$generatie"

private class MiniatuurFetcher(private val data: Miniatuur, private val options: Options) : Fetcher {
    override suspend fun fetch(): FetchResult {
        val gelezen = options.context.contentResolver.loadThumbnail(
            mediaUri(data.id, data.isVideo),
            Size(MINIATUUR_PX, MINIATUUR_PX),
            null,
        )
        // alvast naar het videogeheugen, anders gebeurt dat tijdens het scrollen op de hoofdthread
        val bitmap = gelezen.copy(Bitmap.Config.HARDWARE, false) ?: gelezen
        // isSampled = false: er bestaat geen grotere versie. Met true leest Coil een miniatuur die kleiner is dan
        // zijn vak elke keer opnieuw van schijf in plaats van hem uit het geheugen te halen.
        return ImageFetchResult(image = bitmap.asImage(), isSampled = false, dataSource = DataSource.DISK)
    }

    class Factory : Fetcher.Factory<Miniatuur> {
        override fun create(data: Miniatuur, options: Options, imageLoader: ImageLoader): Fetcher =
            MiniatuurFetcher(data, options)
    }
}

private class MiniatuurKeyer : Keyer<Miniatuur> {
    override fun key(data: Miniatuur, options: Options): String = data.sleutel()
}

/** De ImageLoader van de app (in MainActivity ingesteld). */
fun maakImageLoader(context: Context): ImageLoader =
    ImageLoader.Builder(context)
        .components {
            add(MiniatuurFetcher.Factory())
            add(MiniatuurKeyer())
        }
        .memoryCache { MemoryCache.Builder().maxSizePercent(context, 0.35).build() }
        .fetcherCoroutineContext(Dispatchers.IO.limitedParallelism(TEGELIJK))
        .build()
