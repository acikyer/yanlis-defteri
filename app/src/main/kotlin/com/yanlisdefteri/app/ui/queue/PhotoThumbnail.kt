package com.yanlisdefteri.app.ui.queue

import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import com.yanlisdefteri.app.ui.icons.AppIcons
import com.yanlisdefteri.app.ui.image.PhotoState
import com.yanlisdefteri.app.ui.image.rememberPhoto
import com.yanlisdefteri.app.ui.theme.AppTheme
import java.io.File

private const val THUMBNAIL_PX = 200

@Composable
internal fun PhotoThumbnail(
    image: File?,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(8.dp)
    Box(
        modifier =
            modifier
                .size(48.dp, 54.dp)
                .clip(shape)
                .background(AppTheme.colors.tint)
                .border(1.dp, AppTheme.colors.line, shape),
        contentAlignment = Alignment.Center,
    ) {
        if (image == null) {
            Placeholder()
        } else {
            val photo by rememberPhoto(Uri.fromFile(image), THUMBNAIL_PX)
            when (val state = photo) {
                is PhotoState.Ready -> {
                    Image(state.image, contentDescription = null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                }

                PhotoState.Unreadable -> {
                    Placeholder()
                }

                PhotoState.Loading -> {
                    Unit
                }
            }
        }
    }
}

@Composable
private fun Placeholder() {
    Icon(AppIcons.Picture, contentDescription = null, Modifier.size(24.dp), tint = AppTheme.colors.muted)
}
