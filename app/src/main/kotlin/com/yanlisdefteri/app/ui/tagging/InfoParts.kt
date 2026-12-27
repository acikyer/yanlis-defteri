package com.yanlisdefteri.app.ui.tagging

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.yanlisdefteri.app.R
import com.yanlisdefteri.app.processing.LabelProblem
import com.yanlisdefteri.app.ui.components.LocalImage
import com.yanlisdefteri.app.ui.components.bottomLine
import com.yanlisdefteri.app.ui.icons.AppIcons
import com.yanlisdefteri.app.ui.queue.reasonRes
import com.yanlisdefteri.app.ui.theme.AppTheme

@Composable
internal fun QuestionSummary(
    state: TaggingUiState,
    onEditImage: () -> Unit,
    enabled: Boolean,
) {
    Row(
        modifier = Modifier.fillMaxWidth().bottomLine(AppTheme.colors.line).padding(bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        QuestionThumbnail(state.info.imagePath, onEditImage, enabled)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            SummaryLine(explanation(state))
            if (state.info.lowQuality) SummaryLine(stringResource(R.string.tagging_low_quality))
            reviewText(state)?.let {
                Text(
                    text = it,
                    style = AppTheme.typography.titleSmall,
                    color = if (state.daysToReview == null) AppTheme.colors.success else AppTheme.colors.ink,
                )
            }
        }
    }
}

@Composable
private fun SummaryLine(text: String) {
    Text(text, style = AppTheme.typography.bodyMedium, color = AppTheme.colors.muted)
}

@Composable
private fun explanation(state: TaggingUiState): String =
    when {
        state.info.labelPending -> pendingExplanation(state.info.labelProblem)
        !state.info.taggedByAi -> stringResource(R.string.tagging_explain_manual)
        state.review.isEmpty() -> stringResource(R.string.tagging_explain_ai)
        else -> stringResource(R.string.tagging_explain_ai_review)
    }

@Composable
private fun pendingExplanation(problem: LabelProblem?): String {
    val reason = problem.reasonRes() ?: return stringResource(R.string.tagging_explain_pending)
    return stringResource(R.string.tagging_explain_problem, stringResource(reason))
}

@Composable
private fun reviewText(state: TaggingUiState): String? {
    val days = state.daysToReview
    return when {
        state.info.reviewStatus == ReviewStatus.Learned -> stringResource(R.string.tagging_learned)
        days == null -> null
        days <= 0 -> stringResource(R.string.tagging_review_today)
        days == 1L -> stringResource(R.string.tagging_review_tomorrow)
        else -> stringResource(R.string.tagging_review_in_days, days)
    }
}

@Composable
private fun QuestionThumbnail(
    path: String?,
    onClick: () -> Unit,
    enabled: Boolean,
) {
    val shape = RoundedCornerShape(6.dp)
    val description = stringResource(R.string.tagging_edit_image)
    Box(
        modifier =
            Modifier
                .size(width = 120.dp, height = 112.dp)
                .clip(shape)
                .border(1.dp, AppTheme.colors.line, shape)
                .clickable(enabled, role = Role.Button, onClick = onClick)
                .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        if (path != null) {
            LocalImage(path, Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
        } else {
            Icon(AppIcons.Picture, contentDescription = null, Modifier.size(32.dp), tint = AppTheme.colors.muted)
        }
    }
}

@Composable
internal fun TagRows(
    state: TaggingUiState,
    onOpen: (TagPage) -> Unit,
    enabled: Boolean,
) {
    val tags = state.tags
    val unselected = stringResource(R.string.tagging_unselected)
    val none = stringResource(R.string.tagging_none)

    @Composable
    fun row(
        label: Int,
        value: String?,
        field: InfoField,
        empty: String = unselected,
    ) {
        val page = if (field in TagPage.LESSON.fields) TagPage.LESSON else TagPage.BOOK
        TagRow(stringResource(label), value, empty, field in state.review, enabled) { onOpen(page) }
    }
    row(R.string.tagging_label_subject, tags.subject?.mediumName, InfoField.SUBJECT)
    row(R.string.tagging_label_topic, state.topicName, InfoField.TOPIC)
    row(R.string.tagging_label_type, tags.type?.displayName, InfoField.TYPE)
    row(R.string.tagging_label_difficulty, tags.difficulty?.displayName, InfoField.DIFFICULTY)
    row(R.string.tagging_label_book, state.books.firstOrNull { it.id == tags.bookId }?.name, InfoField.BOOK)
    row(R.string.tagging_label_test, tags.test.ifBlank { null }, InfoField.TEST, none)
    row(R.string.tagging_label_number, tags.questionNumber.ifBlank { null }, InfoField.QUESTION_NUMBER, none)
}

@Composable
private fun TagRow(
    label: String,
    value: String?,
    empty: String,
    needsReview: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val colors = AppTheme.colors
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .bottomLine(colors.line)
                .clickable(enabled, role = Role.Button, onClick = onClick)
                .heightIn(min = 48.dp)
                .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, Modifier.width(104.dp), style = AppTheme.typography.bodyMedium, color = colors.muted)
        FlowRow(
            modifier = Modifier.weight(1f),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalArrangement = Arrangement.spacedBy(4.dp),
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = value ?: empty,
                color = if (value == null) colors.muted else colors.ink,
                fontWeight = if (value == null) FontWeight.Normal else FontWeight.Medium,
            )
            if (needsReview) ReviewBadge()
        }
        Icon(AppIcons.Next, contentDescription = null, modifier = Modifier.size(20.dp), tint = colors.muted)
    }
}

@Composable
internal fun ReviewBadge() {
    Text(
        text = stringResource(R.string.tagging_check),
        style = AppTheme.typography.bodySmall,
        fontWeight = FontWeight.SemiBold,
        color = AppTheme.colors.onHighlight,
        modifier =
            Modifier
                .padding(end = 8.dp)
                .background(AppTheme.colors.highlight, RoundedCornerShape(8.dp))
                .padding(horizontal = 10.dp, vertical = 4.dp),
    )
}

@Composable
internal fun SectionTitle(
    text: String,
    needsReview: Boolean = false,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(top = 14.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(
            text = text,
            style = AppTheme.typography.titleSmall,
            color = AppTheme.colors.ink,
            modifier = Modifier.weight(1f, fill = false).semantics { heading() },
        )
        if (needsReview) ReviewBadge()
    }
}
