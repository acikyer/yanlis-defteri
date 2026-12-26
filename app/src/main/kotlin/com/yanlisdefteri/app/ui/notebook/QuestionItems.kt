package com.yanlisdefteri.app.ui.notebook

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.yanlisdefteri.app.R
import com.yanlisdefteri.app.ui.components.CheckMark
import com.yanlisdefteri.app.ui.components.QuestionImage
import com.yanlisdefteri.app.ui.components.bottomLine
import com.yanlisdefteri.app.ui.theme.AppTheme
import java.time.LocalDate

private val WideImageMaxHeight = 420.dp

@Composable
fun questionTitle(question: NotebookQuestion): String = question.topicName ?: stringResource(R.string.notebook_no_topic)

@Composable
fun WideQuestionCard(
    question: NotebookQuestion,
    today: LocalDate,
    selected: Boolean,
    actions: NotebookActions,
) {
    val colors = AppTheme.colors
    val shape = RoundedCornerShape(14.dp)
    Column(
        Modifier
            .fillMaxWidth()
            .border(if (selected) 2.dp else 1.dp, if (selected) colors.accent else colors.line, shape)
            .clip(shape)
            .clickable(role = Role.Button) { actions.onOpenQuestion(question.id) },
    ) {
        QuestionImage(
            path = question.imagePath,
            contentDescription = stringResource(R.string.notebook_image),
            modifier = Modifier.fillMaxWidth(),
            maxHeight = WideImageMaxHeight,
        )
        Row(
            modifier = Modifier.padding(start = 14.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            QuestionTexts(question, today, Modifier.weight(1f))
            SelectBox(questionTitle(question), selected) { actions.onToggle(question.id) }
        }
    }
}

@Composable
fun CompactQuestionRow(
    question: NotebookQuestion,
    today: LocalDate,
    selected: Boolean,
    actions: NotebookActions,
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .bottomLine(AppTheme.colors.line)
                .clickable(role = Role.Button) { actions.onOpenQuestion(question.id) }
                .padding(vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Thumbnail(question.imagePath)
        QuestionTexts(question, today, Modifier.weight(1f))
        SelectBox(questionTitle(question), selected) { actions.onToggle(question.id) }
    }
}

@Composable
fun Thumbnail(
    path: String,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(6.dp)
    QuestionImage(
        path = path,
        contentDescription = null,
        modifier = modifier.size(74.dp, 84.dp).border(1.dp, AppTheme.colors.line, shape).clip(shape),
    )
}

@Composable
private fun QuestionTexts(
    question: NotebookQuestion,
    today: LocalDate,
    modifier: Modifier = Modifier,
) {
    val colors = AppTheme.colors
    Column(modifier, verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(
            text = questionTitle(question),
            fontWeight = FontWeight.SemiBold,
            color = colors.ink,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = listOfNotNull(formatDay(question.addedOn, today), question.bookName).joinToString(", "),
            style = AppTheme.typography.bodyMedium,
            color = colors.muted,
        )
        reviewStatus(question, today)?.let { ReviewLine(it) }
    }
}

@Composable
private fun ReviewLine(status: ReviewStatus) {
    val colors = AppTheme.colors
    val (text, color) =
        when (status) {
            ReviewStatus.Learned -> stringResource(R.string.notebook_review_learned) to colors.success
            ReviewStatus.Today -> stringResource(R.string.notebook_review_today) to colors.accent
            ReviewStatus.Tomorrow -> stringResource(R.string.notebook_review_tomorrow) to colors.muted
            is ReviewStatus.InDays -> stringResource(R.string.notebook_review_days, status.days) to colors.muted
        }
    Text(text, style = AppTheme.typography.bodyMedium, fontWeight = FontWeight.Medium, color = color)
}

@Composable
private fun SelectBox(
    title: String,
    selected: Boolean,
    onToggle: () -> Unit,
) {
    val description = stringResource(R.string.notebook_select, title)
    Box(
        modifier =
            Modifier
                .size(48.dp)
                .toggleable(value = selected, role = Role.Checkbox) { onToggle() }
                .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        CheckMark(selected)
    }
}
