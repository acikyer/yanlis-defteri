package com.yanlisdefteri.app.ui.notebook

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalAccessibilityManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.yanlisdefteri.app.R
import com.yanlisdefteri.app.ui.components.AppButton
import com.yanlisdefteri.app.ui.components.EmptyState
import com.yanlisdefteri.app.ui.icons.AppIcons
import com.yanlisdefteri.app.ui.theme.AppTheme
import kotlinx.coroutines.delay

private const val NOTICE_MILLIS = 6_000L

val MistakeReason.labelRes: Int
    get() =
        when (this) {
            MistakeReason.MISSING_KNOWLEDGE -> R.string.reason_missing_knowledge
            MistakeReason.CALCULATION -> R.string.reason_calculation
            MistakeReason.CARELESSNESS -> R.string.reason_carelessness
            MistakeReason.MISUNDERSTANDING -> R.string.reason_misunderstanding
            MistakeReason.TIME -> R.string.reason_time
        }

@Composable
fun SectionTitle(
    text: String,
    modifier: Modifier = Modifier,
) {
    Text(
        text = text,
        style = AppTheme.typography.titleSmall,
        color = AppTheme.colors.ink,
        modifier = modifier.padding(top = 18.dp, bottom = 8.dp).semantics { heading() },
    )
}

@Composable
fun NotebookLoading(modifier: Modifier = Modifier) {
    val label = stringResource(R.string.notebook_loading)
    Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        CircularProgressIndicator(Modifier.semantics { contentDescription = label }, color = AppTheme.colors.accent)
    }
}

@Composable
fun NotebookError(
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    ScrollingMessage(modifier) {
        EmptyState(
            icon = AppIcons.Offline,
            title = stringResource(R.string.notebook_error_title),
            message = stringResource(R.string.notebook_error_message),
        ) {
            AppButton(stringResource(R.string.notebook_retry), onRetry)
        }
    }
}

/** Boş durumlar küçük ekranda ve büyük yazıda kaydırılabilir. */
@Composable
fun ScrollingMessage(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Box(
        modifier = modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(vertical = 40.dp),
        contentAlignment = Alignment.Center,
    ) {
        content()
    }
}

/** Koyu bilgi çubuğu; `onTimeout` verilirse süre dolunca kapanır. */
@Composable
fun InfoBar(
    message: String,
    modifier: Modifier = Modifier,
    onTimeout: (() -> Unit)? = null,
    actionText: String? = null,
    onAction: () -> Unit = {},
) {
    val colors = AppTheme.colors
    if (onTimeout != null) {
        val timeout by rememberUpdatedState(onTimeout)
        val accessibility = LocalAccessibilityManager.current
        LaunchedEffect(message) {
            delay(
                accessibility?.calculateRecommendedTimeoutMillis(NOTICE_MILLIS, containsText = true, containsControls = true)
                    ?: NOTICE_MILLIS,
            )
            timeout()
        }
    }
    FlowRow(
        modifier =
            modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp)
                .background(colors.inverse, RoundedCornerShape(14.dp))
                .padding(start = 16.dp, end = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = message,
            style = AppTheme.typography.bodyMedium,
            color = colors.onInverse,
            modifier = Modifier.padding(vertical = 14.dp).semantics { liveRegion = LiveRegionMode.Polite },
        )
        if (actionText != null) {
            TextButton(onClick = onAction) {
                Text(actionText, style = AppTheme.typography.titleSmall, color = colors.onInverse)
            }
        }
    }
}
