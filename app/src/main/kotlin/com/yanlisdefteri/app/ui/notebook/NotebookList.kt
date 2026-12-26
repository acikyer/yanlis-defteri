package com.yanlisdefteri.app.ui.notebook

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.yanlisdefteri.app.R
import com.yanlisdefteri.app.ui.components.AppButton
import com.yanlisdefteri.app.ui.components.ButtonKind
import com.yanlisdefteri.app.ui.components.EmptyState
import com.yanlisdefteri.app.ui.components.SegmentedControl
import com.yanlisdefteri.app.ui.icons.AppIcons
import com.yanlisdefteri.app.ui.theme.AppTheme

@Composable
fun NotebookList(
    state: NotebookUiState.Ready,
    wide: Boolean,
    onWideChange: (Boolean) -> Unit,
    actions: NotebookActions,
    modifier: Modifier = Modifier,
) {
    LazyColumn(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 12.dp),
        verticalArrangement = Arrangement.spacedBy(if (wide) 14.dp else 0.dp),
    ) {
        item(key = "controls") {
            ListControls(state, wide, onWideChange) { actions.onSelectSubject(NotebookFilter()) }
        }
        if (state.visible.isEmpty()) {
            item(key = "no-match") { NoMatch { actions.onSelectSubject(NotebookFilter()) } }
        }
        items(state.visible, key = { it.id }) { question ->
            val selected = question.id in state.selection
            if (wide) {
                WideQuestionCard(question, state.today, selected, actions)
            } else {
                CompactQuestionRow(question, state.today, selected, actions)
            }
        }
    }
}

@Composable
private fun ListControls(
    state: NotebookUiState.Ready,
    wide: Boolean,
    onWideChange: (Boolean) -> Unit,
    onClear: () -> Unit,
) {
    Column(Modifier.padding(bottom = 4.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        if (state.filter.isActive) {
            Text(
                text = filterSummary(state.filter, state.all, state.today),
                style = AppTheme.typography.bodyMedium,
                color = AppTheme.colors.muted,
            )
            // Boş sonuçta düğme ortadaki mesajın altındadır.
            if (state.visible.isNotEmpty()) ClearFilterButton(onClear)
        }
        SegmentedControl(
            options = listOf(stringResource(R.string.notebook_view_wide), stringResource(R.string.notebook_view_compact)),
            selectedIndex = if (wide) 0 else 1,
            onSelect = { onWideChange(it == 0) },
        )
    }
}

@Composable
private fun ClearFilterButton(onClear: () -> Unit) {
    AppButton(stringResource(R.string.notebook_clear_filter), onClear, kind = ButtonKind.TONAL)
}

@Composable
private fun NoMatch(onClear: () -> Unit) {
    EmptyState(
        icon = AppIcons.Filter,
        title = stringResource(R.string.notebook_no_match_title),
        message = stringResource(R.string.notebook_no_match_message),
        modifier = Modifier.padding(vertical = 32.dp),
    ) {
        ClearFilterButton(onClear)
    }
}
