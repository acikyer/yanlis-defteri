@file:SuppressLint("ExifInterface")

package com.yanlisdefteri.app.ui.components

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.yanlisdefteri.app.ui.icons.AppIcons
import com.yanlisdefteri.app.ui.theme.AppTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException
import kotlin.coroutines.CoroutineContext

const val LOCAL_IMAGE_LOADED_TAG = "local-image-loaded"
const val LOCAL_IMAGE_MISSING_TAG = "local-image-missing"

private const val MAX_DECODED_PIXELS = 4_000_000L
private const val QUARTER_TURN = 90
private const val HALF_TURN = 180
private const val THREE_QUARTER_TURN = 270

/** Testler eşzamanlı çözebilsin diye değiştirilebilir. */
val LocalImageContext = staticCompositionLocalOf<CoroutineContext> { Dispatchers.IO }

private sealed interface ImageLoad {
    data object Pending : ImageLoad

    data class Ready(
        val bitmap: Bitmap,
    ) : ImageLoad

    data object Missing : ImageLoad
}

/** Dosyadaki görseli ekrandaki boyutuna küçültüp gösterir; boyutu `modifier` belirlemelidir. */
@Composable
fun LocalImage(
    path: String,
    modifier: Modifier = Modifier,
    contentDescription: String? = null,
    contentScale: ContentScale = ContentScale.Crop,
) {
    var size by remember { mutableStateOf(IntSize.Zero) }
    val context = LocalImageContext.current
    val load by produceState<ImageLoad>(ImageLoad.Pending, path, size) {
        if (size.width > 0 && size.height > 0) {
            val bitmap = withContext(context) { decodeSampledBitmap(path, size.width, size.height) }
            value = if (bitmap == null) ImageLoad.Missing else ImageLoad.Ready(bitmap)
        }
    }
    Box(
        modifier.onSizeChanged { size = it }.clipToBounds().background(AppTheme.colors.tint),
        contentAlignment = Alignment.Center,
    ) {
        when (val current = load) {
            is ImageLoad.Ready -> {
                Image(
                    bitmap = remember(current) { current.bitmap.asImageBitmap() },
                    contentDescription = contentDescription,
                    modifier = Modifier.matchParentSize().testTag(LOCAL_IMAGE_LOADED_TAG),
                    contentScale = contentScale,
                )
            }

            ImageLoad.Missing -> {
                Icon(
                    AppIcons.Picture,
                    contentDescription = contentDescription,
                    modifier = Modifier.size(24.dp).testTag(LOCAL_IMAGE_MISSING_TAG),
                    tint = AppTheme.colors.muted,
                )
            }

            ImageLoad.Pending -> {
                Unit
            }
        }
    }
}

/** Eksik ya da bozuk dosyada `null` döner. */
fun decodeSampledBitmap(
    path: String,
    targetWidth: Int,
    targetHeight: Int,
): Bitmap? {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(path, bounds)
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
    val degrees = rotationDegrees(path)
    val sideways = degrees % HALF_TURN != 0
    val options =
        BitmapFactory.Options().apply {
            inSampleSize =
                sampleSize(
                    width = bounds.outWidth,
                    height = bounds.outHeight,
                    targetWidth = if (sideways) targetHeight else targetWidth,
                    targetHeight = if (sideways) targetWidth else targetHeight,
                )
        }
    return BitmapFactory.decodeFile(path, options)?.rotated(degrees)
}

private fun Bitmap.rotated(degrees: Int): Bitmap {
    if (degrees == 0) return this
    val matrix = Matrix().apply { postRotate(degrees.toFloat()) }
    return Bitmap.createBitmap(this, 0, 0, width, height, matrix, true)
}

private fun sampleSize(
    width: Int,
    height: Int,
    targetWidth: Int,
    targetHeight: Int,
): Int {
    var sample = 1
    // Çok uzun ya da geniş görseller hedefe bakılmaksızın piksel sınırına iner.
    while (
        (width / (sample * 2) >= targetWidth && height / (sample * 2) >= targetHeight) ||
        (width / sample).toLong() * (height / sample) > MAX_DECODED_PIXELS
    ) {
        sample *= 2
    }
    return sample
}

// androidx.exifinterface uygulama bağımlılıklarında yok; minSdk 26'da platform sınıfı yön okumaya yeter.
private fun rotationDegrees(path: String): Int {
    val orientation =
        try {
            ExifInterface(path).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
        } catch (error: IOException) {
            android.util.Log.w("LocalImage", "Görselin yönü okunamadı", error)
            ExifInterface.ORIENTATION_NORMAL
        }
    return when (orientation) {
        ExifInterface.ORIENTATION_ROTATE_90 -> QUARTER_TURN
        ExifInterface.ORIENTATION_ROTATE_180 -> HALF_TURN
        ExifInterface.ORIENTATION_ROTATE_270 -> THREE_QUARTER_TURN
        else -> 0
    }
}
