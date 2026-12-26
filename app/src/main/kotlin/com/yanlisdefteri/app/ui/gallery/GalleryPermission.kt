package com.yanlisdefteri.app.ui.gallery

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.core.content.ContextCompat
import com.yanlisdefteri.app.R

internal fun galleryPermissions(): Array<String> =
    when {
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE -> {
            arrayOf(Manifest.permission.READ_MEDIA_IMAGES, Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED)
        }

        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU -> {
            arrayOf(Manifest.permission.READ_MEDIA_IMAGES)
        }

        else -> {
            arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)
        }
    }

internal fun galleryAccess(context: Context): GalleryAccess {
    fun granted(permission: String) = ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED
    val permissions = galleryPermissions()
    return when {
        granted(permissions.first()) -> GalleryAccess.FULL
        permissions.drop(1).any(::granted) -> GalleryAccess.PARTIAL
        else -> GalleryAccess.NONE
    }
}

internal fun appSettingsIntent(context: Context): Intent =
    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null))

/** Sistem penceresini açacak uygulama yoksa bunu kullanıcıya söyler. */
internal fun launchOrExplain(
    context: Context,
    launch: () -> Unit,
) {
    try {
        launch()
    } catch (_: ActivityNotFoundException) {
        Toast.makeText(context, R.string.gallery_no_app, Toast.LENGTH_LONG).show()
    }
}
