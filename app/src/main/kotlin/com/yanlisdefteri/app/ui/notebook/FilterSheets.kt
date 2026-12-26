package com.yanlisdefteri.app.ui.notebook

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.yanlisdefteri.app.R
import com.yanlisdefteri.app.ui.components.AppButton
import com.yanlisdefteri.app.ui.components.CheckMark
import com.yanlisdefteri.app.ui.components.CheckboxRow
import com.yanlisdefteri.app.ui.components.bottomLine
import com.yanlisdefteri.app.ui.theme.AppTheme
import com.yanlisdefteri.core.curriculum.Curriculum
import com.yanlisdefteri.core.notebook.EntryFilter

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SelectionSheet(
    title: String,
    onDismiss: () -> Unit,
    content: LazyListScope.() -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = AppTheme.colors.surface,
    ) {
        LazyColumn(Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, bottom = 16.dp)) {
            item {
                Text(
                    text = title,
                    style = AppTheme.typography.titleLarge,
                    color = AppTheme.colors.ink,
                    modifier = Modifier.padding(bottom = 8.dp).semantics { heading() },
                )
            }
            content()
        }
    }
}

@Composable
fun ChoiceRow(
    title: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .bottomLine(AppTheme.colors.line)
                .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
                .heightIn(min = 52.dp)
                .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text(title, Modifier.weight(1f), color = AppTheme.colors.ink)
        CheckMark(selected)
    }
}

@Composable
private fun NoOptions() {
    Text(
        text = stringResource(R.string.filter_no_options),
        style = AppTheme.typography.bodyMedium,
        color = AppTheme.colors.muted,
        modifier = Modifier.padding(vertical = 12.dp),
    )
}

@Composable
fun TopicSheet(
    filter: EntryFilter,
    questions: List<NotebookQuestion>,
    curriculum: Curriculum,
    onFilterChange: (EntryFilter) -> Unit,
    onDismiss: () -> Unit,
) {
    val topics = topicOptions(questions, filter.subject, curriculum, filter.topicIds)
    val done = stringResource(R.string.filter_done)
    SelectionSheet(stringResource(R.string.filter_topic), onDismiss) {
        if (topics.isEmpty()) item { NoOptions() }
        items(topics, key = { it.id }) { topic ->
            CheckboxRow(
                title = topic.name,
                checked = topic.id in filter.topicIds,
                onCheckedChange = { checked ->
                    val ids = if (checked) filter.topicIds + topic.id else filter.topicIds - topic.id
                    onFilterChange(filter.copy(topicIds = ids))
                },
            )
        }
        item { AppButton(done, onDismiss, Modifier.fillMaxWidth().padding(top = 12.dp)) }
    }
}

@Composable
fun BookSheet(
    filter: EntryFilter,
    questions: List<NotebookQuestion>,
    onFilterChange: (EntryFilter) -> Unit,
    onDismiss: () -> Unit,
) {
    SingleChoiceSheet(
        title = stringResource(R.string.filter_book),
        options = bookOptions(questions),
        selected = filter.book,
        onSelect = { onFilterChange(filter.withBook(it)) },
        onDismiss = onDismiss,
    )
}

@Composable
fun TestSheet(
    filter: EntryFilter,
    questions: List<NotebookQuestion>,
    onFilterChange: (EntryFilter) -> Unit,
    onDismiss: () -> Unit,
) {
    SingleChoiceSheet(
        title = stringResource(R.string.filter_test),
        options = testOptions(questions, filter.book),
        selected = filter.test,
        onSelect = { onFilterChange(filter.copy(test = it)) },
        onDismiss = onDismiss,
    )
}

@Composable
private fun SingleChoiceSheet(
    title: String,
    options: List<String>,
    selected: String?,
    onSelect: (String?) -> Unit,
    onDismiss: () -> Unit,
) {
    val any = stringResource(R.string.filter_any)
    val choose = { value: String? ->
        onSelect(value)
        onDismiss()
    }
    SelectionSheet(title, onDismiss) {
        item { ChoiceRow(any, selected == null) { choose(null) } }
        if (options.isEmpty()) item { NoOptions() }
        items(options) { option -> ChoiceRow(option, option == selected) { choose(option) } }
    }
}
