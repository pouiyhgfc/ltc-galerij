package nl.ltc.galerij.tijd

import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.MediaStore
import androidx.exifinterface.media.ExifInterface
import nl.ltc.galerij.index.mediaUri
import java.io.FileInputStream

/**
 * Leest alleen EXIF- of videometadata van één item (nooit schrijven).
 */
class MetadataLezer(private val context: Context) {
    private val resolver = context.contentResolver

    /** null = het bestand was nu niet te openen; later opnieuw proberen. */
    fun lees(id: Long, isVideo: Boolean, mime: String): RuweMetadata? {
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

    private fun probeerOrigineleUri(uri: Uri): Uri = try {
        MediaStore.setRequireOriginal(uri)
    } catch (_: UnsupportedOperationException) {
        uri
    } catch (_: SecurityException) {
        uri
    }

    private fun leesFoto(mime: String, origineelUri: Uri, basisUri: Uri): RuweMetadata? {
        if (mime.equals("image/gif", ignoreCase = true) || mime.equals("image/svg+xml", ignoreCase = true)) {
            return RuweMetadata()
        }
        val exif = leesExifMetTerugval(origineelUri, basisUri) ?: return null
        val latLong = exif.latLong
        return RuweMetadata(
            exifDatumOrigineel = exif.getAttribute(ExifInterface.TAG_DATETIME_ORIGINAL),
            exifSubSecOrigineel = exif.getAttribute(ExifInterface.TAG_SUBSEC_TIME_ORIGINAL),
            exifOffsetOrigineel = exif.getAttribute(ExifInterface.TAG_OFFSET_TIME_ORIGINAL),
            gpsDatumUtc = exif.getAttribute(ExifInterface.TAG_GPS_DATESTAMP),
            gpsTijdUtc = exif.getAttribute(ExifInterface.TAG_GPS_TIMESTAMP),
            lat = latLong?.getOrNull(0),
            lon = latLong?.getOrNull(1),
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
                val coord = parseIso6709(locatie) ?: leesPlekZelf(origineelUri)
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

    /** Android kent alleen de plek die telefooncamera's schrijven, niet die van Snapchat of van de laptop. */
    private fun leesPlekZelf(uri: Uri): Pair<Double, Double>? = try {
        resolver.openFileDescriptor(uri, "r")?.use { pfd ->
            FileInputStream(pfd.fileDescriptor).channel.use { leesVideoPlek(it) }
        }
    } catch (_: Exception) {
        null
    }
}
