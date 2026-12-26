package com.yanlisdefteri.app.ui.tagging

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.yanlisdefteri.app.R
import com.yanlisdefteri.app.ui.components.AppButton
import com.yanlisdefteri.app.ui.components.BottomActionBar
import com.yanlisdefteri.app.ui.components.ButtonKind
import com.yanlisdefteri.app.ui.components.LocalImageContext
import com.yanlisdefteri.app.ui.components.TopHeader
import com.yanlisdefteri.app.ui.components.decodeSampledBitmap
import com.yanlisdefteri.app.ui.theme.AppTheme
import kotlinx.coroutines.withContext

private const val VIEWER_PIXELS = 2048
private const val MAX_ZOOM = 5f
private const val TAP_ZOOM = 2.5f

private data class Photo(
    val bitmap: ImageBitmap? = null,
    val loading: Boolean = true,
)

@Composable
internal fun SolutionViewer(
    path: String,
    onClose: () -> Unit,
    onReplace: () -> Unit,
    onRemove: () -> Unit,
) {
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(Modifier.fillMaxSize().background(AppTheme.colors.background)) {
            TopHeader(stringResource(R.string.tagging_solution_title), onBack = onClose)
            ZoomablePhoto(path, Modifier.weight(1f).fillMaxWidth())
            BottomActionBar {
                AppButton(stringResource(R.string.tagging_replace_solution), onReplace, Modifier.fillMaxWidth())
                AppButton(
                    text = stringResource(R.string.tagging_remove_solution),
                    onClick = onRemove,
                    modifier = Modifier.fillMaxWidth(),
                    kind = ButtonKind.OUTLINED,
                )
            }
        }
    }
}

@Composable
private fun ZoomablePhoto(
    path: String,
    modifier: Modifier,
) {
    // LocalImage ekran boyutuna küçültür; yakınlaştırmada netlik için daha büyük açılır.
    val context = LocalImageContext.current
    val photo by produceState(Photo(), path) {
        value = Photo()
        val bitmap = withContext(context) { decodeSampledBitmap(path, VIEWER_PIXELS, VIEWER_PIXELS) }
        value = Photo(bitmap?.asImageBitmap(), loading = false)
    }
    var zoom by remember(path) { mutableFloatStateOf(1f) }
    var offset by remember(path) { mutableStateOf(Offset.Zero) }

    Box(
        modifier =
            modifier
                .clipToBounds()
                .pointerInput(path) {
                    detectTapGestures(
                        onDoubleTap = {
                            zoom = if (zoom > 1f) 1f else TAP_ZOOM
                            offset = Offset.Zero
                        },
                    )
                }.pointerInput(path) {
                    detectTransformGestures { _, pan, change, _ ->
                        zoom = (zoom * change).coerceIn(1f, MAX_ZOOM)
                        val limitX = size.width * (zoom - 1f) / 2
                        val limitY = size.height * (zoom - 1f) / 2
                        val moved = offset + pan
                        offset = Offset(moved.x.coerceIn(-limitX, limitX), moved.y.coerceIn(-limitY, limitY))
                    }
                },
        contentAlignment = Alignment.Center,
    ) {
        val bitmap = photo.bitmap
        if (bitmap != null) {
            Image(
                bitmap = bitmap,
                contentDescription = stringResource(R.string.tagging_solution_image),
                modifier =
                    Modifier.fillMaxSize().graphicsLayer {
                        scaleX = zoom
                        scaleY = zoom
                        translationX = offset.x
                        translationY = offset.y
                    },
            )
        } else {
            val message = if (photo.loading) R.string.tagging_loading else R.string.tagging_photo_failed
            Text(stringResource(message), color = AppTheme.colors.muted)
        }
    }
}
