package com.yanlisdefteri.app.ui.tagging

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.yanlisdefteri.app.R
import com.yanlisdefteri.app.ui.components.AppButton
import com.yanlisdefteri.app.ui.components.BottomActionBar
import com.yanlisdefteri.app.ui.components.Chip
import com.yanlisdefteri.app.ui.components.TopHeader
import com.yanlisdefteri.app.ui.icons.AppIcons
import com.yanlisdefteri.app.ui.theme.AppTheme
import com.yanlisdefteri.core.model.Difficulty
import com.yanlisdefteri.core.model.QuestionKind

private const val SHORT_LIST = 4

@Composable
internal fun ColumnScope.LessonPage(
    state: TaggingUiState,
    onEvent: (TaggingEvent) -> Unit,
    onBack: () -> Unit,
) {
    TopHeader(stringResource(R.string.tagging_lesson_title), onBack = onBack)
    Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
        SectionTitle(stringResource(R.string.tagging_label_subject), InfoField.SUBJECT in state.review)
        SubjectGrid(state.tags.subject, { onEvent(TaggingEvent.SelectSubject(it)) })
        SectionTitle(stringResource(R.string.tagging_label_topic), InfoField.TOPIC in state.review)
        TopicPicker(state, { onEvent(TaggingEvent.SelectTopic(it)) })
        SectionTitle(stringResource(R.string.tagging_label_type), InfoField.TYPE in state.review)
        ChoiceChips(QuestionKind.entries, state.tags.type, { it.displayName }, { onEvent(TaggingEvent.SelectType(it)) })
        SectionTitle(stringResource(R.string.tagging_label_difficulty), InfoField.DIFFICULTY in state.review)
        ChoiceChips(Difficulty.entries, state.tags.difficulty, { it.displayName }, {
            onEvent(TaggingEvent.SelectDifficulty(it))
        })
    }
    BottomActionBar {
        AppButton(
            text = stringResource(R.string.tagging_done),
            onClick = { onEvent(TaggingEvent.ConfirmPage) },
            modifier = Modifier.fillMaxWidth(),
            icon = AppIcons.Check,
        )
    }
}

@Composable
private fun TopicPicker(
    state: TaggingUiState,
    onSelect: (String) -> Unit,
) {
    var showAll by rememberSaveable(state.tags.subject) { mutableStateOf(false) }
    // Başta seçili olan konu çapadır; başka konu seçilince kısa listedeki satırlar kaymaz.
    val anchor = rememberSaveable(state.tags.subject) { state.tags.topicId.orEmpty() }
    val selected = setOfNotNull(state.tags.topicId)
    when {
        state.tags.subject == null -> {
            MutedText(stringResource(R.string.tagging_pick_subject_first))
        }

        state.topics.isEmpty() -> {
            MutedText(stringResource(R.string.tagging_no_topics))
        }

        showAll || state.topics.size <= SHORT_LIST -> {
            TopicList(state.topics, selected, onSelect)
        }

        else -> {
            val anchored = shortTopics(state.topics, anchor)
            val visible = state.tags.topicId == null || anchored.any { it.id == state.tags.topicId }
            TopicList(if (visible) anchored else shortTopics(state.topics, state.tags.topicId), selected, onSelect)
            Box(
                modifier =
                    Modifier.fillMaxWidth().clickable(role = Role.Button) { showAll = true }.heightIn(min = 48.dp),
                contentAlignment = Alignment.CenterStart,
            ) {
                Text(
                    text = stringResource(R.string.tagging_show_all_topics, state.topics.size),
                    style = AppTheme.typography.titleSmall,
                    color = AppTheme.colors.accent,
                )
            }
        }
    }
}

/** Kısa listede ünite başlığı yoktur; seçili konu her zaman görünür. */
internal fun shortTopics(
    topics: List<TopicOption>,
    selectedId: String?,
): List<TopicOption> {
    val first = topics.take(SHORT_LIST)
    val selected = topics.firstOrNull { it.id == selectedId }
    val shown = if (selected == null || selected in first) first else first.dropLast(1) + selected
    return shown.map { it.copy(unit = null) }
}

@Composable
private fun MutedText(text: String) {
    Text(text, style = AppTheme.typography.bodyMedium, color = AppTheme.colors.muted)
}

@Composable
private fun <T> ChoiceChips(
    options: List<T>,
    selected: T?,
    label: (T) -> String,
    onSelect: (T) -> Unit,
) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        options.forEach { option ->
            Chip(label(option), option == selected, { onSelect(option) })
        }
    }
}
