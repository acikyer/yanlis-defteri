package com.yanlisdefteri.app.ui.camera

import android.content.Context
import android.net.Uri
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.yanlisdefteri.app.ui.image.decodePhoto
import java.io.File

private const val THUMBNAIL_PX = 240

/** [CameraViewModel] için küçük görsel yükleyicisi. */
fun captureThumbnailLoader(context: Context): suspend (File) -> ImageBitmap? {
    val appContext = context.applicationContext
    return { file -> decodePhoto(appContext, Uri.fromFile(file), THUMBNAIL_PX)?.asImageBitmap() }
}
