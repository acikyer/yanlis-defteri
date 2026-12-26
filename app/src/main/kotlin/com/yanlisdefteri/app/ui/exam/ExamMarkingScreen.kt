package com.yanlisdefteri.app.ui.exam

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.yanlisdefteri.app.R
import com.yanlisdefteri.app.exam.ExamError
import com.yanlisdefteri.app.exam.ExamQuestion
import com.yanlisdefteri.app.exam.ExamUiState
import com.yanlisdefteri.app.ui.components.AppButton
import com.yanlisdefteri.app.ui.components.BottomActionBar
import com.yanlisdefteri.app.ui.components.QuestionImage
import com.yanlisdefteri.app.ui.components.StatusBarIcons
import com.yanlisdefteri.app.ui.components.bottomLine
import com.yanlisdefteri.app.ui.components.gridBackground
import com.yanlisdefteri.app.ui.icons.AppIcons
import com.yanlisdefteri.app.ui.theme.AppTheme

private const val HEADER_ITEMS = 1

@Composable
fun ExamMarkingScreen(
    state: ExamUiState.Marking,
    onMark: (Long, Boolean) -> Unit,
    onSave: () -> Unit,
) {
    val list = rememberLazyListState()
    StatusBarIcons(darkIcons = false)
    // Ekran dönünce aynı basış için yeniden kaydırılmaz.
    var handledAttempts by rememberSaveable { mutableIntStateOf(0) }
    LaunchedEffect(state.blockedAttempts) {
        if (state.blockedAttempts == handledAttempts) return@LaunchedEffect
        handledAttempts = state.blockedAttempts
        val index = state.firstUnmarkedIndex
        if (state.blockedAttempts > 0 && index >= 0) list.animateScrollToItem(index + HEADER_ITEMS)
    }
    Column(Modifier.fillMaxSize()) {
        LazyColumn(Modifier.weight(1f).fillMaxWidth(), state = list) {
            item { MarkingHeader(state) }
            itemsIndexed(state.questions, key = { _, question -> question.questionId }) { index, question ->
                MarkRow(index + 1, question, state.marks[question.questionId], !state.saving && !state.recorded) { solved ->
                    onMark(question.questionId, solved)
                }
            }
        }
        BottomActionBar {
            MarkingNotice(state)
            AppButton(
                text = stringResource(if (state.recorded) R.string.exam_retry else R.string.exam_save),
                onClick = onSave,
                modifier = Modifier.fillMaxWidth(),
                icon = AppIcons.Check,
                enabled = !state.saving,
            )
        }
    }
}

@Composable
private fun MarkingHeader(state: ExamUiState.Marking) {
    val colors = AppTheme.colors
    val title = if (state.timeUp) R.string.exam_time_up else R.string.exam_done
    Column(
        Modifier
            .fillMaxWidth()
            .gridBackground(colors.hero)
            .statusBarsPadding()
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(
            text = stringResource(title),
            modifier = Modifier.semantics { heading() },
            style = AppTheme.typography.headlineLarge,
            color = colors.onHero,
        )
        Text(
            text =
                stringResource(
                    R.string.exam_marking_message,
                    state.questions.size - state.unmarkedCount,
                    state.questions.size,
                ),
            style = AppTheme.typography.bodyLarge,
            color = colors.onHero,
        )
    }
}

@Composable
private fun MarkingNotice(state: ExamUiState.Marking) {
    when {
        state.recorded -> {
            if (!state.saving) ExamErrorText(stringResource(R.string.exam_clear_error))
        }

        state.error == ExamError.SAVE -> {
            ExamErrorText(stringResource(R.string.exam_save_error))
        }

        state.error == ExamError.STORE -> {
            ExamErrorText(stringResource(R.string.exam_store_error))
        }

        state.blockedAttempts > 0 && state.unmarkedCount > 0 -> {
            ExamErrorText(stringResource(R.string.exam_unmarked, state.unmarkedCount))
        }
    }
}

@Composable
private fun MarkRow(
    number: Int,
    question: ExamQuestion,
    mark: Boolean?,
    enabled: Boolean,
    onMark: (Boolean) -> Unit,
) {
    val colors = AppTheme.colors
    Row(
        Modifier
            .padding(horizontal = 16.dp)
            .fillMaxWidth()
            .bottomLine(colors.line)
            .heightIn(min = 64.dp)
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(number.toString(), Modifier.widthIn(min = 20.dp), style = AppTheme.typography.titleMedium, color = colors.ink)
        QuestionImage(
            path = question.image.path,
            contentDescription = null,
            modifier =
                Modifier
                    .size(width = 44.dp, height = 50.dp)
                    .border(BorderStroke(1.dp, colors.line), RoundedCornerShape(6.dp))
                    .clip(RoundedCornerShape(6.dp)),
        )
        Text(question.topicName, Modifier.weight(1f), style = AppTheme.typography.titleSmall, color = colors.ink)
        MarkButton(
            icon = AppIcons.Close,
            label = stringResource(R.string.exam_mark_unsolved, number),
            selected = mark == false,
            fill = colors.dangerFill to colors.onDangerFill,
            enabled = enabled,
            onClick = { onMark(false) },
        )
        MarkButton(
            icon = AppIcons.Check,
            label = stringResource(R.string.exam_mark_solved, number),
            selected = mark == true,
            fill = colors.successFill to colors.onSuccessFill,
            enabled = enabled,
            onClick = { onMark(true) },
        )
    }
}

@Composable
private fun MarkButton(
    icon: ImageVector,
    label: String,
    selected: Boolean,
    fill: Pair<Color, Color>,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val (container, content) = if (selected) fill else AppTheme.colors.tint to AppTheme.colors.muted
    Box(
        Modifier
            .size(width = 50.dp, height = 48.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(container)
            .selectable(selected = selected, enabled = enabled, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = label, modifier = Modifier.size(24.dp), tint = content)
    }
}
