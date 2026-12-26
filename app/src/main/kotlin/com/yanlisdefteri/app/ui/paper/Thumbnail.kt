package com.yanlisdefteri.app.ui.paper

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import com.yanlisdefteri.app.ui.components.LocalImageDispatcher
import com.yanlisdefteri.app.ui.icons.AppIcons
import com.yanlisdefteri.app.ui.theme.AppTheme
import kotlinx.coroutines.withContext
import java.io.File

private const val THUMBNAIL_PIXELS = 200

private data class Decoded(
    val bitmap: Bitmap?,
)

/** Süs görselidir; ekran okuyucu soruyu yanındaki addan tanır. */
@Composable
internal fun Thumbnail(
    image: File,
    modifier: Modifier = Modifier,
) {
    val dispatcher = LocalImageDispatcher.current
    val decoded by produceState<Decoded?>(null, image) {
        value = Decoded(withContext(dispatcher) { decodeSmall(image) })
    }
    val shape = RoundedCornerShape(6.dp)
    Box(
        modifier =
            modifier
                .size(width = 50.dp, height = 56.dp)
                .clip(shape)
                .background(PaperColors.paper)
                .border(1.dp, AppTheme.colors.line, shape)
                .padding(4.dp),
        contentAlignment = Alignment.Center,
    ) {
        val result = decoded ?: return@Box
        if (result.bitmap == null) {
            Icon(AppIcons.Picture, contentDescription = null, modifier = Modifier.size(22.dp), tint = PaperColors.ink)
        } else {
            Image(
                bitmap = result.bitmap.asImageBitmap(),
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Fit,
            )
        }
    }
}

private fun decodeSmall(image: File): Bitmap? {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(image.path, bounds)
    val options = BitmapFactory.Options()
    options.inSampleSize = Integer.highestOneBit(maxOf(1, maxOf(bounds.outWidth, bounds.outHeight) / THUMBNAIL_PIXELS))
    return BitmapFactory.decodeFile(image.path, options)
}
