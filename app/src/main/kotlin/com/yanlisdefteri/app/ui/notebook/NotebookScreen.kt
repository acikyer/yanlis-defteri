package com.yanlisdefteri.app.ui.notebook

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import com.yanlisdefteri.app.R
import com.yanlisdefteri.app.ui.components.AppIconButton
import com.yanlisdefteri.app.ui.components.Chip
import com.yanlisdefteri.app.ui.components.EmptyState
import com.yanlisdefteri.app.ui.components.TopHeader
import com.yanlisdefteri.app.ui.icons.AppIcons
import com.yanlisdefteri.app.ui.theme.AppTheme
import com.yanlisdefteri.core.notebook.EntryFilter

@Composable
fun NotebookScreen(
    state: NotebookUiState,
    actions: NotebookActions,
    modifier: Modifier = Modifier,
) {
    Column(modifier.fillMaxSize()) {
        NotebookHeader(state as? NotebookUiState.Ready, actions)
        when (state) {
            NotebookUiState.Loading -> NotebookLoading()
            NotebookUiState.Failed -> NotebookError(actions.onRetry)
            is NotebookUiState.Ready -> NotebookContent(state, actions)
        }
    }
}

@Composable
private fun NotebookHeader(
    ready: NotebookUiState.Ready?,
    actions: NotebookActions,
) {
    val subtitle =
        ready?.let {
            if (it.filter.isActive) {
                stringResource(R.string.notebook_count_filtered, it.visible.size, it.all.size)
            } else {
                stringResource(R.string.notebook_count, it.all.size)
            }
        }
    val hasQuestions = ready?.all?.isNotEmpty() == true
    TopHeader(title = stringResource(R.string.notebook_title), subtitle = subtitle) {
        AppIconButton(
            AppIcons.Search,
            stringResource(R.string.notebook_search),
            actions.onSearch,
            tint = iconTint(hasQuestions),
            enabled = hasQuestions,
        )
        FilterButton(ready?.filter?.isActive == true, hasQuestions, actions.onFilter)
        AppIconButton(
            AppIcons.AskTeacher,
            stringResource(R.string.notebook_teacher_list),
            actions.onTeacherList,
            tint = iconTint(ready != null),
            enabled = ready != null,
        )
    }
}

@Composable
private fun iconTint(enabled: Boolean): Color = if (enabled) AppTheme.colors.ink else AppTheme.colors.checkBorder

@Composable
private fun FilterButton(
    active: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val description = stringResource(R.string.notebook_filter_on)
    Box {
        AppIconButton(
            icon = AppIcons.Filter,
            contentDescription = stringResource(R.string.notebook_filter),
            onClick = onClick,
            modifier = if (active) Modifier.semantics { stateDescription = description } else Modifier,
            tint = if (active) AppTheme.colors.accent else iconTint(enabled),
            enabled = enabled,
        )
        if (active) {
            Box(
                Modifier
                    .align(Alignment.TopEnd)
                    .padding(8.dp)
                    .size(10.dp)
                    .background(AppTheme.colors.accent, CircleShape),
            )
        }
    }
}

@Composable
private fun NotebookContent(
    state: NotebookUiState.Ready,
    actions: NotebookActions,
) {
    var wide by rememberSaveable { mutableStateOf(true) }
    BackHandler(enabled = state.selection.isNotEmpty(), onBack = actions.onClearSelection)
    Column(Modifier.fillMaxSize()) {
        if (state.all.isEmpty()) {
            ScrollingMessage(Modifier.weight(1f)) {
                EmptyState(
                    icon = AppIcons.Book,
                    title = stringResource(R.string.notebook_empty_title),
                    message = stringResource(R.string.notebook_empty_message),
                )
            }
        } else {
            SubjectChips(state, actions.onSelectSubject)
            NotebookList(state, wide, { wide = it }, actions, Modifier.weight(1f))
        }
        state.updatedCount?.let {
            InfoBar(stringResource(R.string.notebook_updated, it), onTimeout = actions.onDismissNotice)
        }
        if (state.selection.isNotEmpty()) SelectionBar(state.selection, actions)
    }
}

/** Çip, diğer ölçütleri bırakıp yalnız dersi gösterir; böylece üzerindeki sayı listeyle aynı olur. */
@Composable
private fun SubjectChips(
    state: NotebookUiState.Ready,
    onSelect: (EntryFilter) -> Unit,
) {
    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(bottom = 4.dp)) {
        item { Spacer(Modifier.width(12.dp)) }
        item {
            Chip(
                text = stringResource(R.string.notebook_chip_all),
                selected = !state.filter.isActive,
                onClick = { onSelect(EntryFilter()) },
            )
        }
        items(subjectCounts(state.all), key = { it.first }) { (subject, count) ->
            Chip(
                text = stringResource(R.string.notebook_chip_subject, subject.shortName, count),
                selected = state.filter.subject == subject,
                onClick = { onSelect(EntryFilter(subject = subject)) },
            )
        }
        item { Spacer(Modifier.width(12.dp)) }
    }
}
