package nl.ltc.bestanden

import android.content.Context
import android.graphics.Bitmap
import android.media.ThumbnailUtils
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
import java.io.File
import kotlinx.coroutines.Dispatchers

/** Model voor Coil: het kleine plaatje van een foto of video. Verandert het bestand, dan verandert de sleutel. */
data class Miniatuur(val pad: String, val gewijzigd: Long, val grootte: Long, val isVideo: Boolean)

private const val MINIATUUR_PX = 160
private const val TEGELIJK = 4

private class MiniatuurFetcher(private val data: Miniatuur) : Fetcher {
    override suspend fun fetch(): FetchResult {
        val maat = Size(MINIATUUR_PX, MINIATUUR_PX)
        // gebruikt het plaatje dat al in een foto zit, en leest anders verkleind: een foto van 200 MP gaat nooit helemaal open
        val gelezen = if (data.isVideo) {
            ThumbnailUtils.createVideoThumbnail(File(data.pad), maat, null)
        } else {
            ThumbnailUtils.createImageThumbnail(File(data.pad), maat, null)
        }
        // alvast naar het videogeheugen, anders gebeurt dat tijdens het scrollen (geleerd bij LTC Galerij)
        val bitmap = gelezen.copy(Bitmap.Config.HARDWARE, false) ?: gelezen
        return ImageFetchResult(image = bitmap.asImage(), isSampled = false, dataSource = DataSource.DISK)
    }

    class Factory : Fetcher.Factory<Miniatuur> {
        override fun create(data: Miniatuur, options: Options, imageLoader: ImageLoader): Fetcher = MiniatuurFetcher(data)
    }
}

private class MiniatuurKeyer : Keyer<Miniatuur> {
    override fun key(data: Miniatuur, options: Options): String = "${data.pad}|${data.gewijzigd}|${data.grootte}"
}

fun maakImageLoader(context: Context): ImageLoader = ImageLoader.Builder(context)
    .components {
        add(MiniatuurFetcher.Factory())
        add(MiniatuurKeyer())
    }
    .memoryCache { MemoryCache.Builder().maxSizePercent(context, 0.15).build() }
    .fetcherCoroutineContext(Dispatchers.IO.limitedParallelism(TEGELIJK))
    .build()
