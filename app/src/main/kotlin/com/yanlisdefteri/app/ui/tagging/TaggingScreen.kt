package com.yanlisdefteri.app.ui.tagging

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.yanlisdefteri.app.R
import com.yanlisdefteri.app.ui.components.AppButton
import com.yanlisdefteri.app.ui.components.ConfirmDialog
import com.yanlisdefteri.app.ui.components.EmptyState
import com.yanlisdefteri.app.ui.components.TopHeader
import com.yanlisdefteri.app.ui.icons.AppIcons
import com.yanlisdefteri.app.ui.theme.AppTheme

@Composable
fun TaggingScreen(
    state: TaggingUiState,
    onEvent: (TaggingEvent) -> Unit,
    exits: TaggingExits,
    modifier: Modifier = Modifier,
) {
    var confirmDiscard by rememberSaveable { mutableStateOf(false) }
    val inner = state.status == LoadStatus.READY && state.page != TagPage.INFO
    val back = {
        when {
            state.busy.writing -> Unit
            inner -> onEvent(TaggingEvent.ClosePage)
            state.dirty -> confirmDiscard = true
            else -> exits.onBack()
        }
    }
    BackHandler(enabled = inner || state.dirty || state.busy.writing, onBack = back)
    Column(modifier.fillMaxSize().imePadding()) {
        when {
            state.status != LoadStatus.READY -> UnavailableContent(state.status, { onEvent(TaggingEvent.Retry) }, back)
            state.page == TagPage.LESSON -> LessonPage(state, onEvent, back)
            state.page == TagPage.BOOK -> BookPage(state, onEvent, back)
            else -> InfoPage(state, onEvent, exits.copy(onBack = back))
        }
    }
    if (confirmDiscard) {
        ConfirmDialog(
            title = stringResource(R.string.tagging_discard_title),
            message = stringResource(R.string.tagging_discard_message),
            confirmText = stringResource(R.string.tagging_discard_confirm),
            dismissText = stringResource(R.string.tagging_cancel),
            onConfirm = {
                confirmDiscard = false
                exits.onBack()
            },
            onDismiss = { confirmDiscard = false },
        )
    }
}

@Composable
private fun UnavailableContent(
    status: LoadStatus,
    onRetry: () -> Unit,
    onBack: () -> Unit,
) {
    TopHeader(stringResource(R.string.tagging_info_title), onBack = onBack)
    Box(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(vertical = 32.dp),
        contentAlignment = Alignment.Center,
    ) {
        when (status) {
            LoadStatus.FAILED -> {
                EmptyState(
                    icon = AppIcons.Book,
                    title = stringResource(R.string.tagging_load_failed_title),
                    message = stringResource(R.string.tagging_load_failed_message),
                ) {
                    AppButton(stringResource(R.string.tagging_retry), onRetry)
                }
            }

            LoadStatus.MISSING -> {
                EmptyState(
                    icon = AppIcons.Book,
                    title = stringResource(R.string.tagging_missing_title),
                    message = stringResource(R.string.tagging_missing_message),
                )
            }

            else -> {
                val label = stringResource(R.string.tagging_loading)
                CircularProgressIndicator(Modifier.semantics { contentDescription = label })
            }
        }
    }
}

@Composable
internal fun ErrorText(
    error: TaggingError?,
    modifier: Modifier = Modifier,
) {
    if (error == null) return
    Text(
        text = stringResource(error.messageRes),
        style = AppTheme.typography.bodyMedium,
        color = AppTheme.colors.danger,
        modifier = modifier.semantics { liveRegion = LiveRegionMode.Polite },
    )
}
