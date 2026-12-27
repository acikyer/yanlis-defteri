package com.yanlisdefteri.app.ui.queue

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.yanlisdefteri.app.R
import com.yanlisdefteri.app.ui.components.AppButton
import com.yanlisdefteri.app.ui.components.ButtonKind
import com.yanlisdefteri.app.ui.icons.AppIcons
import com.yanlisdefteri.app.ui.theme.AppTheme

@Composable
internal fun QueueHeader(
    state: QueueUiState,
    onBack: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    val color = AppTheme.colors.onHero
    HeroHeader(onBack) {
        Text(
            text = stringResource(if (state.allDone) R.string.queue_title_done else R.string.queue_title_working),
            style = AppTheme.typography.headlineLarge,
            color = color,
            modifier = Modifier.padding(top = 8.dp).semantics { heading() },
        )
        Row(
            Modifier.padding(top = 12.dp).semantics(mergeDescendants = true) {},
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text("${state.doneCount}", Modifier.alignByBaseline(), color, style = AppTheme.typography.displayLarge)
            Text(
                text = stringResource(R.string.queue_progress, state.batchSize),
                modifier = Modifier.alignByBaseline(),
                color = color,
                style = AppTheme.typography.headlineSmall,
                fontWeight = FontWeight.Normal,
            )
        }
        HeroProgress(state.doneCount.toFloat() / state.batchSize.coerceAtLeast(1))
        Text(statusMessage(state), Modifier.padding(top = 18.dp), color)
        // Bildirim metni yalnız iş sürerken yazılır; düğme de onunla görünür.
        if (!state.allDone && !state.notificationsEnabled) {
            AppButton(
                text = stringResource(R.string.queue_open_settings),
                onClick = onOpenSettings,
                modifier = Modifier.padding(top = 12.dp),
                kind = ButtonKind.LIGHT,
                icon = AppIcons.Bell,
            )
        }
    }
}

@Composable
private fun HeroProgress(fraction: Float) {
    val shape = RoundedCornerShape(5.dp)
    Box(
        Modifier
            .padding(top = 12.dp)
            .fillMaxWidth()
            .height(10.dp)
            .background(AppTheme.colors.brandDeep, shape)
            .semantics { progressBarRangeInfo = ProgressBarRangeInfo(fraction, 0f..1f) },
    ) {
        Box(Modifier.fillMaxWidth(fraction).fillMaxHeight().background(AppTheme.colors.onHero, shape))
    }
}

@Composable
private fun statusMessage(state: QueueUiState): String {
    if (!state.allDone) {
        val notify = if (state.notificationsEnabled) R.string.queue_notify else R.string.queue_notify_off
        return stringResource(R.string.queue_wait) + " " + stringResource(notify)
    }
    val parts =
        listOfNotNull(
            state.readyCount.takeIf { it > 0 }?.let { stringResource(R.string.queue_done_ready, it) },
            state.retakeCount.takeIf { it > 0 }?.let {
                val text = if (state.readyCount > 0) R.string.queue_done_retake_some else R.string.queue_done_retake
                stringResource(text, it)
            },
            state.failedCount.takeIf { it > 0 }?.let {
                val first = state.readyCount + state.retakeCount == 0
                stringResource(if (first) R.string.queue_done_failed else R.string.queue_done_failed_some, it)
            },
        )
    return parts.joinToString() + "."
}
