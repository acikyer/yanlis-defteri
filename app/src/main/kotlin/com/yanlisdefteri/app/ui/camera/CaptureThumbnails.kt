package com.yanlisdefteri.app.ui.camera

import android.content.Context
import android.net.Uri
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.yanlisdefteri.app.ui.image.decodePhoto
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

private const val THUMBNAIL_PX = 240

/** [CameraViewModel] için küçük görsel yükleyicisi. */
fun captureThumbnailLoader(context: Context): suspend (File) -> ImageBitmap? {
    val appContext = context.applicationContext
    return { file -> decodePhoto(appContext, Uri.fromFile(file), THUMBNAIL_PX)?.asImageBitmap() }
}

/** Yavaş çözülen eski bir görsel son çekiminkinin üstüne yazmaz. */
internal class LatestThumbnail(
    private val scope: CoroutineScope,
    private val ioDispatcher: CoroutineDispatcher,
    private val load: suspend (File) -> ImageBitmap?,
    private val onImage: (ImageBitmap) -> Unit,
) {
    private var latestShot = 0

    fun show(file: File): Job {
        val shot = ++latestShot
        return scope.launch(Dispatchers.Main.immediate) {
            val image = withContext(ioDispatcher) { load(file) }
            if (image != null && shot == latestShot) onImage(image)
        }
    }
}
