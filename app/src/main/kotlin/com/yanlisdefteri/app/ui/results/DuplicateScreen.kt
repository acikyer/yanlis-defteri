package com.yanlisdefteri.app.ui.results

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.yanlisdefteri.app.R
import com.yanlisdefteri.app.ui.components.AppButton
import com.yanlisdefteri.app.ui.components.BottomActionBar
import com.yanlisdefteri.app.ui.components.ButtonKind
import com.yanlisdefteri.app.ui.components.ConfirmDialog
import com.yanlisdefteri.app.ui.components.LocalImage
import com.yanlisdefteri.app.ui.components.TopHeader
import com.yanlisdefteri.app.ui.theme.AppTheme

@Composable
fun DuplicateScreen(
    state: DuplicateUiState,
    actions: DuplicateActions,
    modifier: Modifier = Modifier,
) {
    Column(modifier.fillMaxSize()) {
        // Eş okunmadan "defterde var" denmez.
        val title =
            when (state.pair?.existingIsDraft) {
                null -> R.string.results_confirm_title
                true -> R.string.results_duplicate_title_draft
                false -> R.string.results_duplicate_title
            }
        TopHeader(
            title = stringResource(title),
            subtitle = stringResource(R.string.results_duplicate_subtitle),
            onBack = actions.onBack,
        )
        when {
            state.loadError != null -> LoadErrorState(state.loadError, actions.onRetry)
            state.pair == null -> LoadingState()
            else -> Comparison(state, state.pair, actions)
        }
    }
}

@Composable
private fun ColumnScope.Comparison(
    state: DuplicateUiState,
    pair: DuplicatePair,
    actions: DuplicateActions,
) {
    val resources = LocalResources.current
    Column(
        modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        val existingDay = dayText(resources, pair.existingAddedOn, state.today)
        ComparisonCard(
            title = stringResource(R.string.results_new_photo),
            info = dayText(resources, pair.newAddedOn, state.today),
            imagePath = pair.newImagePath,
        )
        ComparisonCard(
            title =
                stringResource(
                    if (pair.existingIsDraft) R.string.results_previous_photo else R.string.results_existing_photo,
                ),
            info = pair.topicName?.let { stringResource(R.string.results_existing_info, existingDay, it) } ?: existingDay,
            imagePath = pair.existingImagePath,
        )
        if (!pair.existingIsDraft) {
            Text(
                text = reviewText(resources, pair.reviewCount, pair.failedCount),
                style = AppTheme.typography.bodyMedium,
                color = AppTheme.colors.muted,
            )
        }
    }
    var confirming by rememberSaveable { mutableStateOf(false) }
    BottomActionBar {
        state.actionError?.let { ErrorText(it) }
        val enabled = !state.deciding && !state.locked && !state.closed
        AppButton(
            text = stringResource(R.string.results_discard_new),
            onClick = { if (state.savedQuestion) confirming = true else actions.onDiscardNew(state.questionId) },
            modifier = Modifier.fillMaxWidth(),
            enabled = enabled,
        )
        AppButton(
            text = stringResource(R.string.results_keep_both),
            onClick = { actions.onKeepBoth(state.questionId) },
            modifier = Modifier.fillMaxWidth(),
            kind = ButtonKind.TONAL,
            enabled = enabled,
        )
    }
    if (confirming) {
        DeleteSavedDialog(
            onConfirm = {
                confirming = false
                actions.onDiscardNew(state.questionId)
            },
            onDismiss = { confirming = false },
        )
    }
}

@Composable
private fun DeleteSavedDialog(
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    ConfirmDialog(
        title = stringResource(R.string.results_discard_saved_title),
        message = stringResource(R.string.results_discard_saved_message),
        confirmText = stringResource(R.string.results_delete_confirm),
        dismissText = stringResource(R.string.results_cancel),
        onConfirm = onConfirm,
        onDismiss = onDismiss,
        destructive = true,
    )
}

@Composable
private fun ComparisonCard(
    title: String,
    info: String,
    imagePath: String,
) {
    Column(
        Modifier
            .fillMaxWidth()
            .border(1.dp, AppTheme.colors.line, RoundedCornerShape(12.dp))
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(title, style = AppTheme.typography.titleMedium, color = AppTheme.colors.ink)
            Text(info, style = AppTheme.typography.bodyMedium, color = AppTheme.colors.muted)
        }
        LocalImage(imagePath, Modifier.fillMaxWidth().height(190.dp), contentScale = ContentScale.Fit)
    }
}
