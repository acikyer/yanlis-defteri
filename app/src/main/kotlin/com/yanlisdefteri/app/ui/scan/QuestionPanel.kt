package com.yanlisdefteri.app.ui.scan

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.yanlisdefteri.app.R
import com.yanlisdefteri.app.scan.ScanState
import com.yanlisdefteri.app.scan.ScannedQuestion
import com.yanlisdefteri.app.ui.components.AppButton
import com.yanlisdefteri.app.ui.components.AppIconButton
import com.yanlisdefteri.app.ui.components.ButtonKind
import com.yanlisdefteri.app.ui.components.LocalImageDispatcher
import com.yanlisdefteri.app.ui.icons.AppIcons
import com.yanlisdefteri.app.ui.theme.AppTheme
import kotlinx.coroutines.withContext
import java.io.File
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

internal const val THUMBNAIL_TAG = "scan-thumbnail"
private const val THUMBNAIL_PIXELS = 320
private val SIDE_BY_SIDE_WIDTH = 310.dp
private val dayMonth = DateTimeFormatter.ofPattern("d MMMM", Locale.forLanguageTag("tr-TR"))

internal fun sourceLine(
    source: String,
    addedOn: LocalDate,
): String = listOf(source, dayMonth.format(addedOn)).filter { it.isNotBlank() }.joinToString(", ")

@Composable
internal fun QuestionPanel(
    state: ScanState.Found,
    actions: ScanActions,
) {
    Column(
        modifier =
            Modifier
                .verticalScroll(
                    rememberScrollState(),
                ).padding(start = 20.dp, end = 20.dp, top = 18.dp, bottom = 20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            QuestionSummary(state.question, enabled = !state.saving, modifier = Modifier.weight(1f)) {
                actions.onOpenQuestion(state.question.id)
            }
            AppIconButton(AppIcons.Close, stringResource(R.string.scan_dismiss), actions.onDismiss, enabled = !state.saving)
        }
        val status =
            when {
                state.saving -> R.string.scan_saving
                state.saveFailed -> R.string.scan_save_failed
                else -> null
            }
        if (status != null) {
            Text(
                text = stringResource(status),
                style = AppTheme.typography.bodyMedium,
                color = if (state.saveFailed) AppTheme.colors.danger else AppTheme.colors.muted,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            )
        }
        AnswerButtons(enabled = !state.saving, onAnswer = actions.onAnswer)
    }
}

@Composable
private fun QuestionSummary(
    question: ScannedQuestion,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    onOpen: () -> Unit,
) {
    Row(
        modifier =
            modifier
                .clip(RoundedCornerShape(10.dp))
                .clickable(
                    enabled = enabled,
                    onClickLabel = stringResource(R.string.scan_open_question),
                    role = Role.Button,
                    onClick = onOpen,
                ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Thumbnail(question.image)
        Column(Modifier.weight(1f)) {
            Text(question.title, style = AppTheme.typography.headlineSmall, color = AppTheme.colors.ink)
            Text(
                sourceLine(question.source, question.addedOn),
                style = AppTheme.typography.bodyMedium,
                color = AppTheme.colors.muted,
            )
        }
    }
}

@Composable
private fun Thumbnail(file: File) {
    val dispatcher = LocalImageDispatcher.current
    val image by produceState<ImageBitmap?>(null, file) {
        value = withContext(dispatcher) { loadThumbnail(file) }
    }
    val shape = RoundedCornerShape(10.dp)
    Box(
        modifier = Modifier.size(width = 70.dp, height = 80.dp).border(1.dp, AppTheme.colors.line, shape).clip(shape),
        contentAlignment = Alignment.Center,
    ) {
        val loaded = image
        if (loaded == null) {
            Icon(AppIcons.Picture, contentDescription = null, tint = AppTheme.colors.muted)
        } else {
            Image(
                loaded,
                contentDescription = null,
                Modifier.fillMaxSize().testTag(THUMBNAIL_TAG),
                contentScale = ContentScale.Crop,
            )
        }
    }
}

private fun loadThumbnail(file: File): ImageBitmap? {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(file.path, bounds)
    var sample = 1
    while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= THUMBNAIL_PIXELS) sample *= 2
    val options = BitmapFactory.Options().apply { inSampleSize = sample }
    return BitmapFactory.decodeFile(file.path, options)?.asImageBitmap()
}

@Composable
private fun AnswerButtons(
    enabled: Boolean,
    onAnswer: (Boolean) -> Unit,
) {
    val unsolved: @Composable (Modifier) -> Unit = { modifier ->
        AppButton(
            text = stringResource(R.string.scan_unsolved),
            onClick = { onAnswer(false) },
            modifier = modifier,
            kind = ButtonKind.DANGER,
            icon = AppIcons.Close,
            enabled = enabled,
        )
    }
    val solved: @Composable (Modifier) -> Unit = { modifier ->
        AppButton(
            text = stringResource(R.string.scan_solved),
            onClick = { onAnswer(true) },
            modifier = modifier,
            kind = ButtonKind.SUCCESS,
            icon = AppIcons.Check,
            enabled = enabled,
        )
    }
    // Dar ya da büyük yazılı panelde yan yana iki düğme sözcükleri böler.
    val scale = LocalDensity.current.fontScale
    BoxWithConstraints {
        if (maxWidth < SIDE_BY_SIDE_WIDTH * scale) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                unsolved(Modifier.fillMaxWidth())
                solved(Modifier.fillMaxWidth())
            }
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                unsolved(Modifier.weight(1f))
                solved(Modifier.weight(1f))
            }
        }
    }
}
