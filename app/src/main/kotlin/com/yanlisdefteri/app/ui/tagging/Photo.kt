package com.yanlisdefteri.app.ui.tagging

import android.graphics.BitmapFactory
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.produceState
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal data class Photo(
    val bitmap: ImageBitmap? = null,
    val loading: Boolean = true,
)

/** Büyük fotoğraf belleği doldurmasın diye küçültülerek açılır. */
@Composable
internal fun rememberPhoto(
    path: String?,
    maxSide: Int,
): State<Photo> =
    produceState(Photo(), path, maxSide) {
        value = Photo()
        val bitmap = path?.let { withContext(Dispatchers.IO) { decodePhoto(it, maxSide) } }
        value = Photo(bitmap, loading = false)
    }

private fun decodePhoto(
    path: String,
    maxSide: Int,
): ImageBitmap? {
    val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(path, options)
    var sample = 1
    while (maxOf(options.outWidth, options.outHeight) / sample > maxSide) sample *= 2
    options.inJustDecodeBounds = false
    options.inSampleSize = sample
    return BitmapFactory.decodeFile(path, options)?.asImageBitmap()
}
