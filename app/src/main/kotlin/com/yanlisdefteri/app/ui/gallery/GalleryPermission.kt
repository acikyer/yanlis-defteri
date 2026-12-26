package com.yanlisdefteri.app.ui.gallery

import android.Manifest
import android.content.Context
import android.os.Build
import com.yanlisdefteri.app.ui.system.hasPermission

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
    val permissions = galleryPermissions()
    return when {
        context.hasPermission(permissions.first()) -> GalleryAccess.FULL
        permissions.drop(1).any(context::hasPermission) -> GalleryAccess.PARTIAL
        else -> GalleryAccess.NONE
    }
}
