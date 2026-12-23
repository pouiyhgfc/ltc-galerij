package nl.ltc.galerij.tijd

import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.MediaStore
import androidx.exifinterface.media.ExifInterface
import nl.ltc.galerij.index.mediaUri

/**
 * Leest alleen EXIF- of videometadata van één item (nooit schrijven).
 */
class MetadataLezer(private val context: Context) {
    private val resolver = context.contentResolver

    fun lees(id: Long, isVideo: Boolean, mime: String): RuweMetadata {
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

    private fun leesFoto(mime: String, origineelUri: Uri, basisUri: Uri): RuweMetadata {
        if (mime.equals("image/gif", ignoreCase = true) || mime.equals("image/svg+xml", ignoreCase = true)) {
            return RuweMetadata()
        }
        val exif = leesExifMetTerugval(origineelUri, basisUri) ?: return RuweMetadata().also { android.util.Log.w("LtcIndex", "geen exif $origineelUri") }
        val latLong = exif.latLong
        if (latLong == null && geteld++ < 3) {
            val proef = runCatching { context.assets.open("proef.jpg").use { ExifInterface(it) } }
            android.util.Log.w("LtcProef", "asset latlong=${proef.getOrNull()?.latLong?.joinToString()} lat=${proef.getOrNull()?.getAttribute(ExifInterface.TAG_GPS_LATITUDE)} ${proef.exceptionOrNull()}")
            android.util.Log.w("LtcProef", "permissie=${context.checkSelfPermission(android.Manifest.permission.ACCESS_MEDIA_LOCATION)}")
            for (u in listOf(origineelUri, basisUri)) {
                val kop = runCatching { resolver.openInputStream(u)?.use { i -> ByteArray(230).also { i.read(it) } } }
                android.util.Log.w("LtcProef", "ruw $u " + (kop.getOrNull()?.joinToString("") { "%02x".format(it) } ?: kop.exceptionOrNull().toString()))
                val viaStroom = runCatching { resolver.openInputStream(u)?.use { i -> ExifInterface(i) } }.getOrNull()
                android.util.Log.w("LtcProef", "stroom lat=${viaStroom?.getAttribute(ExifInterface.TAG_GPS_LATITUDE)} ref=${viaStroom?.getAttribute(ExifInterface.TAG_GPS_LATITUDE_REF)}")
            }
        }
        if (latLong == null) android.util.Log.w("LtcIndex", "geen gps: $origineelUri datum=${exif.getAttribute(ExifInterface.TAG_DATETIME_ORIGINAL)} lat=${exif.getAttribute(ExifInterface.TAG_GPS_LATITUDE)} make=${exif.getAttribute(ExifInterface.TAG_MAKE)}")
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
        } catch (fout: SecurityException) {
            android.util.Log.w("LtcIndex", "origineel geweigerd", fout)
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

    private fun leesVideo(origineelUri: Uri, basisUri: Uri): RuweMetadata {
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
                val coord = parseIso6709(locatie)
                RuweMetadata(
                    videoDatum = datum,
                    lat = coord?.first,
                    lon = coord?.second,
                )
            }
        } catch (_: Exception) {
            RuweMetadata()
        }
    }
}

private var geteld = 0
