package com.yanlisdefteri.app.ui.paper

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.yanlisdefteri.app.R
import com.yanlisdefteri.app.paper.A4_HEIGHT_MM
import com.yanlisdefteri.app.paper.A4_WIDTH_MM
import com.yanlisdefteri.app.paper.PdfPageRenderer
import com.yanlisdefteri.app.ui.components.AppButton
import com.yanlisdefteri.app.ui.components.ButtonKind
import java.io.File
import kotlin.math.ceil

private const val MAX_ZOOM = 4f
private const val DOUBLE_TAP_ZOOM = 2.5f
private const val MAX_RENDER_STEP = 3

// 300 dpi A4 genişliği; daha keskini baskıda da yoktur.
private const val MAX_RENDER_WIDTH = 2480

@Stable
internal class ZoomState {
    var scale by mutableFloatStateOf(1f)
        private set
    var offset by mutableStateOf(Offset.Zero)
        private set
    val zoomed: Boolean get() = scale > 1f

    fun transform(
        zoom: Float,
        pan: Offset,
        width: Int,
        height: Int,
    ) {
        scale = (scale * zoom).coerceIn(1f, MAX_ZOOM)
        val maxX = width * (scale - 1f) / 2
        val maxY = height * (scale - 1f) / 2
        val moved = offset + pan
        offset = Offset(moved.x.coerceIn(-maxX, maxX), moved.y.coerceIn(-maxY, maxY))
    }

    fun toggle() {
        scale = if (zoomed) 1f else DOUBLE_TAP_ZOOM
        offset = Offset.Zero
    }

    fun reset() {
        scale = 1f
        offset = Offset.Zero
    }
}

internal data class PageSpec(
    val file: File,
    val index: Int,
    val label: String,
    val grey: Boolean,
)

private sealed interface Rendered {
    data class Page(
        val bitmap: Bitmap,
    ) : Rendered

    data object Failed : Rendered
}

@Composable
internal fun ZoomablePage(
    page: PageSpec,
    renderer: PdfPageRenderer,
    zoom: ZoomState,
    modifier: Modifier = Modifier,
) {
    BoxWithConstraints(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        val ratio = A4_WIDTH_MM / A4_HEIGHT_MM
        val fitsHeight = maxWidth / maxHeight > ratio
        val width = if (fitsHeight) (constraints.maxHeight * ratio).toInt() else constraints.maxWidth
        val step = ceil(zoom.scale).toInt().coerceIn(1, MAX_RENDER_STEP)
        var attempt by remember { mutableIntStateOf(0) }
        var rendered by remember { mutableStateOf<Rendered?>(null) }
        LaunchedEffect(width, step, attempt) {
            if (width > 0) rendered = render(renderer, page, minOf(width * step, MAX_RENDER_WIDTH))
        }
        Box(
            Modifier
                .aspectRatio(ratio, matchHeightConstraintsFirst = fitsHeight)
                .shadow(8.dp)
                .background(PaperColors.paper),
            contentAlignment = Alignment.Center,
        ) {
            when (val result = rendered) {
                null -> CircularProgressIndicator()
                is Rendered.Page -> PageImage(result.bitmap, page, zoom)
                Rendered.Failed -> PageError { attempt++ }
            }
        }
    }
}

private suspend fun render(
    renderer: PdfPageRenderer,
    page: PageSpec,
    width: Int,
): Rendered {
    val bitmap = attempt("Sayfa çizilemedi") { renderer.render(page.file, page.index, width) }
    return bitmap?.let(Rendered::Page) ?: Rendered.Failed
}

@Composable
private fun PageImage(
    bitmap: Bitmap,
    page: PageSpec,
    zoom: ZoomState,
) {
    val action = stringResource(if (zoom.zoomed) R.string.paper_zoom_out else R.string.paper_zoom_in)
    Image(
        bitmap = bitmap.asImageBitmap(),
        contentDescription = null,
        contentScale = ContentScale.Fit,
        colorFilter = if (page.grey) ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) }) else null,
        modifier =
            Modifier
                .fillMaxSize()
                .clipToBounds()
                .semantics {
                    contentDescription = page.label
                    customActions =
                        listOf(
                            CustomAccessibilityAction(action) {
                                zoom.toggle()
                                true
                            },
                        )
                }.pointerInput(zoom) { detectTapGestures(onDoubleTap = { zoom.toggle() }) }
                .pointerInput(zoom) { detectZoom(zoom) }
                .graphicsLayer {
                    scaleX = zoom.scale
                    scaleY = zoom.scale
                    translationX = zoom.offset.x
                    translationY = zoom.offset.y
                },
    )
}

// Tek parmak ve yakınlaştırma yokken olaylar tüketilmez; sayfalar kaydırılabilir.
private suspend fun PointerInputScope.detectZoom(zoom: ZoomState) {
    awaitEachGesture {
        awaitFirstDown(requireUnconsumed = false)
        do {
            val event = awaitPointerEvent()
            if (zoom.zoomed || event.changes.count { it.pressed } > 1) {
                zoom.transform(event.calculateZoom(), event.calculatePan(), size.width, size.height)
                event.changes.filter { it.positionChanged() }.forEach { it.consume() }
            }
        } while (event.changes.any { it.pressed })
    }
}

@Composable
private fun PageError(onRetry: () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        // Kâğıt her temada beyaz olduğu için yazı kâğıt mürekkebiyle yazılır.
        Text(stringResource(R.string.paper_page_failed), color = PaperColors.ink)
        AppButton(stringResource(R.string.paper_retry), onRetry, kind = ButtonKind.TONAL)
    }
}
