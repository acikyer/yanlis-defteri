package com.yanlisdefteri.app.ui.components

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.yanlisdefteri.app.R
import com.yanlisdefteri.app.ui.theme.AppTheme
import com.yanlisdefteri.app.ui.theme.LightAppColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

private const val DEFAULT_MAX_WIDTH_PX = 1600

private sealed interface ImageState {
    data object Loading : ImageState

    data class Loaded(
        val bitmap: Bitmap,
    ) : ImageState

    data object Failed : ImageState
}

@Composable
fun QuestionImage(
    file: File,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    maxWidthPx: Int = DEFAULT_MAX_WIDTH_PX,
) {
    val state by produceState<ImageState>(ImageState.Loading, file, maxWidthPx) {
        value = ImageState.Loading
        val bitmap = withContext(Dispatchers.IO) { decodeSampled(file, maxWidthPx) }
        value = bitmap?.let { ImageState.Loaded(it) } ?: ImageState.Failed
    }
    // Soru fotoğrafı kâğıt gibi okunsun diye zemin koyu temada da beyaz.
    val surface = modifier.background(Color.White)
    when (val current = state) {
        ImageState.Loading -> {
            Box(surface.defaultMinSize(minHeight = 120.dp))
        }

        is ImageState.Loaded -> {
            Image(
                bitmap = current.bitmap.asImageBitmap(),
                contentDescription = contentDescription,
                modifier = modifier.heightFollowsWidth(current.bitmap).background(Color.White),
                contentScale = ContentScale.Fit,
            )
        }

        ImageState.Failed -> {
            Box(surface.defaultMinSize(minHeight = 120.dp), contentAlignment = Alignment.Center) {
                Text(
                    text = stringResource(R.string.question_image_error),
                    modifier = Modifier.padding(16.dp),
                    style = AppTheme.typography.bodyMedium,
                    color = LightAppColors.muted,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

// Fit, yalnız genişlik sabitken küçük görselin yüksekliğini büyütmüyor.
private fun Modifier.heightFollowsWidth(bitmap: Bitmap): Modifier =
    layout { measurable, constraints ->
        val adjusted =
            if (constraints.hasFixedWidth && !constraints.hasFixedHeight) {
                val scaled = (constraints.maxWidth.toLong() * bitmap.height / bitmap.width).toInt()
                val height = scaled.coerceIn(constraints.minHeight, constraints.maxHeight)
                constraints.copy(minHeight = height, maxHeight = height)
            } else {
                constraints
            }
        val placeable = measurable.measure(adjusted)
        layout(placeable.width, placeable.height) { placeable.place(0, 0) }
    }

private fun decodeSampled(
    file: File,
    maxWidthPx: Int,
): Bitmap? {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(file.path, bounds)
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
    val options = BitmapFactory.Options().apply { inSampleSize = sampleSizeFor(bounds.outWidth, maxWidthPx) }
    return BitmapFactory.decodeFile(file.path, options)
}

internal fun sampleSizeFor(
    width: Int,
    maxWidthPx: Int,
): Int {
    var sample = 1
    while (width / sample > maxWidthPx.coerceAtLeast(1)) sample *= 2
    return sample
}
