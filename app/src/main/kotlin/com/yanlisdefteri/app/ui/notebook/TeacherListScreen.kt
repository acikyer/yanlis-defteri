package com.yanlisdefteri.app.ui.notebook

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.yanlisdefteri.app.R
import com.yanlisdefteri.app.ui.components.AppButton
import com.yanlisdefteri.app.ui.components.BottomActionBar
import com.yanlisdefteri.app.ui.components.ButtonKind
import com.yanlisdefteri.app.ui.components.EmptyState
import com.yanlisdefteri.app.ui.components.TopHeader
import com.yanlisdefteri.app.ui.components.bottomLine
import com.yanlisdefteri.app.ui.icons.AppIcons
import com.yanlisdefteri.app.ui.theme.AppTheme
import java.time.LocalDate

@Composable
fun TeacherListScreen(
    state: TeacherUiState,
    actions: TeacherActions,
    modifier: Modifier = Modifier,
) {
    val ready = state as? TeacherUiState.Ready
    Column(modifier.fillMaxSize()) {
        TopHeader(
            title = stringResource(R.string.teacher_title),
            subtitle = ready?.let { stringResource(R.string.teacher_count, it.questions.size) },
            onBack = actions.onBack,
        )
        when (state) {
            TeacherUiState.Loading -> NotebookLoading()
            TeacherUiState.Failed -> NotebookError(actions.onRetry)
            is TeacherUiState.Ready -> TeacherContent(state, actions)
        }
    }
}

@Composable
private fun TeacherContent(
    state: TeacherUiState.Ready,
    actions: TeacherActions,
) {
    Column(Modifier.fillMaxSize()) {
        if (state.questions.isEmpty()) {
            ScrollingMessage(Modifier.weight(1f)) {
                EmptyState(
                    icon = AppIcons.AskTeacher,
                    title = stringResource(R.string.teacher_empty_title),
                    message = stringResource(R.string.teacher_empty_message),
                )
            }
        } else {
            LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(horizontal = 20.dp)) {
                items(state.questions, key = { it.id }) { question -> TeacherRow(question, state.today, actions) }
            }
        }
        TeacherNotices(state, actions)
        if (state.questions.isNotEmpty()) {
            BottomActionBar {
                AppButton(
                    text = stringResource(R.string.teacher_send, state.questions.size),
                    onClick = { actions.onSendAsPdf(state.questions.map { it.id }) },
                    modifier = Modifier.fillMaxWidth(),
                    icon = AppIcons.Share,
                )
            }
        }
    }
}

@Composable
private fun TeacherNotices(
    state: TeacherUiState.Ready,
    actions: TeacherActions,
) {
    if (state.writeFailed) {
        InfoBar(stringResource(R.string.teacher_write_failed), onTimeout = actions.onDismissError)
    }
    if (state.undoId != null) {
        // Art arda işaretlemede süre baştan başlar.
        key(state.undoId) {
            InfoBar(
                message = stringResource(R.string.teacher_asked_notice),
                onTimeout = actions.onDismissUndo,
                actionText = stringResource(R.string.teacher_undo),
                onAction = actions.onUndo,
            )
        }
    }
}

@Composable
private fun TeacherRow(
    question: NotebookQuestion,
    today: LocalDate,
    actions: TeacherActions,
) {
    val colors = AppTheme.colors
    Column(Modifier.fillMaxWidth().bottomLine(colors.line).padding(vertical = 10.dp)) {
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .clickable(role = Role.Button) { actions.onOpenQuestion(question.id) }
                    .padding(vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Thumbnail(question.imagePath)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(questionTitle(question), fontWeight = FontWeight.SemiBold, color = colors.ink)
                Text(
                    text = listOfNotNull(question.subject?.shortName, formatDay(question.addedOn, today)).joinToString(", "),
                    style = AppTheme.typography.bodyMedium,
                    color = colors.muted,
                )
            }
        }
        // Düğme satırın dışındadır ki satıra dokunmak yanlışlıkla listeden çıkarmasın.
        AppButton(
            text = stringResource(R.string.teacher_asked),
            onClick = { actions.onAsked(question.id) },
            modifier = Modifier.align(Alignment.End),
            kind = ButtonKind.TONAL,
            icon = AppIcons.Check,
        )
    }
}
