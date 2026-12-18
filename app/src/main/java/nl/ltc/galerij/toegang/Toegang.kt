package nl.ltc.galerij.toegang

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat

enum class ToegangStatus { VOLLEDIG, GEDEELTELIJK, GEEN }

/** Pure beslisregel: volledig = foto's én video's; alleen "geselecteerde foto's" = gedeeltelijk. */
fun bepaalStatus(images: Boolean, video: Boolean, userSelected: Boolean): ToegangStatus = when {
    images && video -> ToegangStatus.VOLLEDIG
    userSelected -> ToegangStatus.GEDEELTELIJK
    else -> ToegangStatus.GEEN
}

val gevraagdeRechten = arrayOf(
    Manifest.permission.READ_MEDIA_IMAGES,
    Manifest.permission.READ_MEDIA_VIDEO,
    Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED,
    Manifest.permission.ACCESS_MEDIA_LOCATION,
)

fun huidigeStatus(context: Context): ToegangStatus {
    fun heeft(recht: String) = ContextCompat.checkSelfPermission(context, recht) == PackageManager.PERMISSION_GRANTED
    return bepaalStatus(
        images = heeft(Manifest.permission.READ_MEDIA_IMAGES),
        video = heeft(Manifest.permission.READ_MEDIA_VIDEO),
        userSelected = heeft(Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED),
    )
}
