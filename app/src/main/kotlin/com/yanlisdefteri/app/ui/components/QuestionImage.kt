package com.yanlisdefteri.app.ui.components

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.yanlisdefteri.app.R
import com.yanlisdefteri.app.ui.theme.AppTheme
import com.yanlisdefteri.app.ui.theme.LightAppColors
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private const val PARALLEL_DECODES = 3
private const val PLACEHOLDER_RATIO = 0.6f
private val FadeHeight = 56.dp

private val decodeDispatcher = Dispatchers.IO.limitedParallelism(PARALLEL_DECODES)

/** Testler görseli eşzamanlı çözmek için değiştirir. */
val LocalImageDispatcher = staticCompositionLocalOf<CoroutineDispatcher> { decodeDispatcher }

private sealed interface ImageState {
    data object Loading : ImageState

    data object Failed : ImageState

    data class Ready(
        val bitmap: Bitmap,
    ) : ImageState
}

/** Zemin her temada beyazdır; `maxHeight` verilirse oran korunur ve uzun görsel solar, yoksa genişliğe sığıp üstten dolar. */
@Composable
fun QuestionImage(
    path: String,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    maxHeight: Dp = Dp.Unspecified,
) {
    BoxWithConstraints(modifier.background(Color.White).clipToBounds()) {
        val key = imageKey(path, constraints.maxWidth)
        val state by rememberImage(key)
        val current = state
        val fit = maxHeight != Dp.Unspecified
        // Görsel gelince kart boy değiştirmesin diye oran ilk ölçümde dosya başlığından okunur.
        val ratio = if (fit) remember(key) { QuestionImageLoader.ratio(key.path) } else null
        val fullHeight = maxWidth * (ratio ?: PLACEHOLDER_RATIO)
        val box = if (fit) Modifier.fillMaxWidth().height(minOf(fullHeight, maxHeight)) else Modifier.fillMaxSize()
        Box(box, contentAlignment = Alignment.Center) {
            when (current) {
                ImageState.Loading -> Unit
                ImageState.Failed -> FailedImage()
                is ImageState.Ready -> LoadedImage(current.bitmap, contentDescription, fit, fit && fullHeight > maxHeight)
            }
        }
    }
}

@Composable
private fun imageKey(
    path: String,
    widthPx: Int,
): ImageKey {
    val minimum = with(LocalDensity.current) { 48.dp.roundToPx() }
    return QuestionImageLoader.key(path, widthPx.coerceAtLeast(minimum))
}

@Composable
private fun rememberImage(key: ImageKey): State<ImageState> {
    val dispatcher = LocalImageDispatcher.current
    val cached = QuestionImageLoader.cached(key)
    return produceState(cached?.let { ImageState.Ready(it) } ?: ImageState.Loading, key) {
        // Anahtar değişince eski görsel yeni sorunun yerinde kalmasın.
        value = cached?.let { ImageState.Ready(it) } ?: ImageState.Loading
        val bitmap = cached ?: withContext(dispatcher) { QuestionImageLoader.load(key) }
        value = bitmap?.let { ImageState.Ready(it) } ?: ImageState.Failed
    }
}

@Composable
private fun BoxScope.LoadedImage(
    bitmap: Bitmap,
    description: String?,
    fit: Boolean,
    cut: Boolean,
) {
    Image(
        bitmap = bitmap.asImageBitmap(),
        contentDescription = description,
        modifier = Modifier.fillMaxSize(),
        // Küçük resimde satırların tüm genişliği görünsün.
        contentScale =
            when {
                !fit -> ContentScale.FillWidth
                cut -> ContentScale.Crop
                else -> ContentScale.Fit
            },
        alignment = Alignment.TopCenter,
    )
    if (cut) {
        MoreHint(Modifier.align(Alignment.BottomCenter))
    }
}

@Composable
private fun MoreHint(modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth()) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(FadeHeight / 2)
                .background(Brush.verticalGradient(listOf(Color.White.copy(alpha = 0f), Color.White))),
        )
        // Yazının arkası düz beyazdır ki alttaki soru satırına karışmasın.
        Text(
            text = stringResource(R.string.question_image_more),
            style = AppTheme.typography.labelMedium,
            color = LightAppColors.accent,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().background(Color.White).padding(vertical = 6.dp),
        )
    }
}

@Composable
private fun FailedImage() {
    val text = stringResource(R.string.question_image_failed)
    Text(
        text = text,
        style = AppTheme.typography.bodySmall,
        // Zemin her temada beyaz olduğu için açık temanın rengi kullanılır.
        color = LightAppColors.muted,
        textAlign = TextAlign.Center,
        modifier = Modifier.padding(4.dp).semantics { contentDescription = text },
    )
}
