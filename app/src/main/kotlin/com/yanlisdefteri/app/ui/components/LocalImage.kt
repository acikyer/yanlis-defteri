package com.yanlisdefteri.app.ui.components

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.exifinterface.media.ExifInterface
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.yanlisdefteri.app.ui.icons.AppIcons
import com.yanlisdefteri.app.ui.theme.AppTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import kotlin.coroutines.CoroutineContext

const val LOCAL_IMAGE_LOADED_TAG = "local-image-loaded"
const val LOCAL_IMAGE_MISSING_TAG = "local-image-missing"

private const val MAX_DECODED_PIXELS = 4_000_000L
private const val HALF_TURN = 180
private const val ZOOM_LONG_EDGE = 2048
private const val ZOOM_MAX_PIXELS = 9_000_000L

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
    var resumes by remember { mutableIntStateOf(0) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { resumes++ }
    val version = remember(path, resumes) { File(path).let { it.lastModified() to it.length() } }
    // Yol değişince eski görsel tek kare bile gösterilmez.
    val load by key(path) {
        produceState<ImageLoad>(ImageLoad.Pending, size, version) {
            if (size.width > 0 && size.height > 0) {
                val bitmap = withContext(context) { decodeSampledBitmap(path, size.width, size.height) }
                value = if (bitmap == null) ImageLoad.Missing else ImageLoad.Ready(bitmap)
            }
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
): Bitmap? =
    decodeOriented(path) { width, height, sideways ->
        BitmapFactory.Options().apply {
            inSampleSize =
                sampleSize(
                    width = width,
                    height = height,
                    targetWidth = if (sideways) targetHeight else targetWidth,
                    targetHeight = if (sideways) targetWidth else targetHeight,
                )
        }
    }

/** Yakınlaştırılacak görsel: kaynak yetiyorsa uzun kenarı en az 2048 kalır. */
fun decodeZoomableBitmap(path: String): Bitmap? = decodeOriented(path) { width, height, _ -> zoomOptions(width, height) }

private fun zoomOptions(
    width: Int,
    height: Int,
): BitmapFactory.Options {
    val longest = maxOf(width, height)
    var sample = 1
    while (longest / (sample * 2) >= ZOOM_LONG_EDGE) sample *= 2
    return BitmapFactory.Options().apply {
        inSampleSize = sample
        // Yarıya indirilemeyen büyük görsel bellek için tam 2048'e ölçeklenir.
        if ((width / sample).toLong() * (height / sample) > ZOOM_MAX_PIXELS) {
            inDensity = longest / sample
            inTargetDensity = ZOOM_LONG_EDGE
        }
    }
}

private fun decodeOriented(
    path: String,
    options: (width: Int, height: Int, sideways: Boolean) -> BitmapFactory.Options,
): Bitmap? {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(path, bounds)
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
    val exif = readExif(path)
    val degrees = exif?.rotationDegrees ?: 0
    val chosen = options(bounds.outWidth, bounds.outHeight, degrees % HALF_TURN != 0)
    return BitmapFactory.decodeFile(path, chosen)?.oriented(degrees, exif?.isFlipped == true)
}

// EXIF sırası: önce yatay ayna, sonra saat yönünde döndürme.
private fun Bitmap.oriented(
    degrees: Int,
    flipped: Boolean,
): Bitmap {
    if (degrees == 0 && !flipped) return this
    val matrix =
        Matrix().apply {
            if (flipped) postScale(-1f, 1f)
            postRotate(degrees.toFloat())
        }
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

private fun readExif(path: String): ExifInterface? =
    try {
        ExifInterface(path)
    } catch (error: IOException) {
        android.util.Log.w("LocalImage", "Görselin yönü okunamadı", error)
        null
    }
