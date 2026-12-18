package nl.ltc.galerij.index

import android.content.ContentUris
import android.net.Uri
import android.provider.MediaStore

/** content://-adres van een item; per soort, want miniaturen werken alleen op de Images/Video-adressen. */
fun mediaUri(id: Long, isVideo: Boolean): Uri {
    val basis = if (isVideo) {
        MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
    } else {
        MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
    }
    return ContentUris.withAppendedId(basis, id)
}

val MediaItem.uri: Uri get() = mediaUri(id, isVideo)
