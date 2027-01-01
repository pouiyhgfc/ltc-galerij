package nl.ltc.galerij.tijd

import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.MediaStore
import android.util.Log
import androidx.exifinterface.media.ExifInterface
import nl.ltc.galerij.index.mediaUri
import java.io.FileInputStream
import java.nio.channels.SeekableByteChannel

/**
 * Leest alleen EXIF- of videometadata van één item (nooit schrijven).
 */
class MetadataLezer(private val context: Context) {
    private val resolver = context.contentResolver

    /** null = het bestand was nu niet te openen; later opnieuw proberen. */
    fun lees(id: Long, isVideo: Boolean, mime: String): RuweMetadata? = try {
        leesOfFout(id, isVideo, mime)
    } catch (fout: Exception) {
        // één lastig bestand houdt de rest nooit tegen
        Log.w("LtcMeta", "item $id niet te lezen", fout)
        null
    }

    private fun leesOfFout(id: Long, isVideo: Boolean, mime: String): RuweMetadata? {
        val basisUri = mediaUri(id, isVideo)
        val origineelUri = probeerOrigineleUri(basisUri)
        return if (isVideo) {
            leesVideo(origineelUri, basisUri)
        } else {
            leesFoto(mime, origineelUri, basisUri)
        }
    }

    /** Volledige EXIF van een foto, inclusief locatie. Alleen om te lezen; niet op opslaan. */
    fun leesFotoExif(id: Long): ExifInterface? {
        val basisUri = mediaUri(id, false)
        return leesExifMetTerugval(probeerOrigineleUri(basisUri), basisUri)
    }

    /** Voor Info: rechtstreeks uit het bestand, ook als de index nog niet zover is. null = niet te openen. */
    fun leesVoorInfo(id: Long, isVideo: Boolean, mime: String): Bestandsgegevens? = try {
        val basisUri = mediaUri(id, isVideo)
        val origineelUri = probeerOrigineleUri(basisUri)
        if (isVideo) {
            leesVideo(origineelUri, basisUri)?.let { ruw ->
                val moment = when (val datum = parseVideoDatum(ruw.videoDatum)) {
                    is VideoDatum.MetOffset -> datum.instantMs
                    is VideoDatum.Utc -> datum.instantMs
                    null -> null
                }
                Bestandsgegevens(videoMomentUtc = moment, plek = geldigeCoordinaten(ruw.lat, ruw.lon))
            }
        } else {
            val exif = if (zonderExif(mime)) null else leesExifMetTerugval(origineelUri, basisUri)
            when {
                exif != null -> fotogegevens(
                    tag = exif::getAttribute,
                    plek = exif.latLong?.let { geldigeCoordinaten(it[0], it[1]) } ?: leesPlekZelf(origineelUri, ::leesFotoPlek),
                )
                // wel te openen, maar een soort waar geen gegevens in kunnen
                else -> resolver.openFileDescriptor(basisUri, "r")?.use { Bestandsgegevens() }
            }
        }
    } catch (fout: Exception) {
        Log.w("LtcMeta", "item $id niet te lezen voor Info", fout)
        null
    }

    private fun zonderExif(mime: String) =
        mime.equals("image/gif", ignoreCase = true) || mime.equals("image/svg+xml", ignoreCase = true)

    private fun probeerOrigineleUri(uri: Uri): Uri = try {
        MediaStore.setRequireOriginal(uri)
    } catch (_: UnsupportedOperationException) {
        uri
    } catch (_: SecurityException) {
        uri
    }

    private fun leesFoto(mime: String, origineelUri: Uri, basisUri: Uri): RuweMetadata? {
        if (zonderExif(mime)) return RuweMetadata()
        val exif = leesExifMetTerugval(origineelUri, basisUri) ?: return null
        val plek = exif.latLong?.let { it[0] to it[1] } ?: leesPlekZelf(origineelUri, ::leesFotoPlek)
        return RuweMetadata(
            exifDatumOrigineel = exif.getAttribute(ExifInterface.TAG_DATETIME_ORIGINAL),
            exifSubSecOrigineel = exif.getAttribute(ExifInterface.TAG_SUBSEC_TIME_ORIGINAL),
            exifOffsetOrigineel = exif.getAttribute(ExifInterface.TAG_OFFSET_TIME_ORIGINAL),
            gpsDatumUtc = exif.getAttribute(ExifInterface.TAG_GPS_DATESTAMP),
            gpsTijdUtc = exif.getAttribute(ExifInterface.TAG_GPS_TIMESTAMP),
            lat = plek?.first,
            lon = plek?.second,
        )
    }

    private fun leesExifMetTerugval(origineelUri: Uri, basisUri: Uri): ExifInterface? {
        return try {
            leesExif(origineelUri)
        } catch (_: SecurityException) {
            if (origineelUri == basisUri) {
                null
            } else {
                try {
                    leesExif(basisUri)
                } catch (_: Exception) {
                    null
                }
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun leesExif(uri: Uri): ExifInterface? {
        val viaFd = try {
            resolver.openFileDescriptor(uri, "r")?.use { pfd ->
                ExifInterface(pfd.fileDescriptor)
            }
        } catch (fout: SecurityException) {
            throw fout
        } catch (_: Exception) {
            null
        }
        if (viaFd != null) return viaFd

        return resolver.openInputStream(uri)?.use { stream ->
            ExifInterface(stream)
        }
    }

    private fun leesVideo(origineelUri: Uri, basisUri: Uri): RuweMetadata? {
        return try {
            MediaMetadataRetriever().use { retriever ->
                try {
                    retriever.setDataSource(context, origineelUri)
                } catch (fout: SecurityException) {
                    if (origineelUri == basisUri) throw fout
                    retriever.setDataSource(context, basisUri)
                }
                val datum = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DATE)
                val locatie = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_LOCATION)
                val coord = parseIso6709(locatie) ?: leesPlekZelf(origineelUri, ::leesVideoPlek)
                RuweMetadata(
                    videoDatum = datum,
                    lat = coord?.first,
                    lon = coord?.second,
                )
            }
        } catch (_: Exception) {
            null
        }
    }

    /** Android leest niet elke plek: zie [leesFotoPlek] en [leesVideoPlek]. */
    private fun leesPlekZelf(uri: Uri, lezer: (SeekableByteChannel) -> Pair<Double, Double>?): Pair<Double, Double>? = try {
        // alleen pfd sluiten: sluit het kanaal hem ook, dan gaat hetzelfde bestand twee keer dicht en stopt Android de app
        resolver.openFileDescriptor(uri, "r")?.use { pfd -> lezer(FileInputStream(pfd.fileDescriptor).channel) }
    } catch (_: Exception) {
        null
    }
}
