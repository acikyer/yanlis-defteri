package com.yanlisdefteri.app.ui.home

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.yanlisdefteri.app.R
import com.yanlisdefteri.app.ui.components.handRing
import com.yanlisdefteri.app.ui.icons.AppIcons
import com.yanlisdefteri.app.ui.theme.AppTheme

@Composable
internal fun HomeContent(
    summary: HomeSummary,
    dismissFailed: Boolean,
    actions: HomeActions,
) {
    val hasQuestions = summary.savedCount > 0
    Column(Modifier.padding(start = 20.dp, end = 20.dp, top = 6.dp, bottom = 16.dp)) {
        summary.corruptCopy?.let {
            CorruptDatabaseNotice(it, summary.restoredAfterCorruption, dismissFailed, actions)
        }
        summary.processing
            ?.takeIf { it.done < it.total }
            ?.let { ProcessingRow(it, actions.onOpenQueue) }
        if (summary.draftCount > 0) {
            HomeRow(
                title = stringResource(R.string.home_drafts_ready, summary.draftCount),
                subtitle = stringResource(R.string.home_drafts_hint),
                leading = { RowIcon(AppIcons.Check, AppTheme.colors.accent) },
                onClick = actions.onOpenResults,
            )
        }
        if (hasQuestions) {
            A4Button(summary.savedCount, actions.onMakeA4)
            ReviewRow(summary, actions.onReview)
            summary.repeatedMistake?.let { RepeatedRow(it, actions.onOpenTopic) }
            HomeRow(
                title = stringResource(R.string.home_exam),
                subtitle = stringResource(R.string.home_exam_hint),
                leading = { RowIcon(AppIcons.Clock, AppTheme.colors.accent) },
                onClick = actions.onStartExam,
            )
        } else {
            HomeWelcome()
        }
    }
}

@Composable
private fun ReviewRow(
    summary: HomeSummary,
    onReview: () -> Unit,
) {
    if (summary.dueToday <= 0) {
        val title = if (summary.doneToday > 0) R.string.home_review_finished else R.string.home_review_none
        HomeRow(
            title = stringResource(title),
            leading = { RowIcon(AppIcons.Check, AppTheme.colors.success) },
            onClick = null,
        )
        return
    }
    val progress =
        if (summary.doneToday > 0) {
            stringResource(R.string.home_review_progress, summary.dailyGoal, summary.doneToday)
        } else {
            stringResource(R.string.home_review_not_started, summary.dailyGoal)
        }
    HomeRow(
        title = stringResource(R.string.home_review),
        subtitle = progress,
        leading = {
            Text(
                text = summary.dueToday.toString(),
                style = AppTheme.typography.displaySmall,
                color = AppTheme.colors.ink,
                // Büyük yazıda sayı kesilmesin diye halka içerikle büyür.
                modifier =
                    Modifier
                        .defaultMinSize(minWidth = 62.dp, minHeight = 46.dp)
                        .handRing()
                        .padding(start = 14.dp, end = 14.dp, top = 3.dp)
                        .wrapContentSize(),
                maxLines = 1,
                softWrap = false,
            )
        },
        onClick = onReview,
    )
}

@Composable
private fun RepeatedRow(
    mistake: RepeatedMistake,
    onOpenTopic: (String) -> Unit,
) {
    HomeRow(
        title = stringResource(R.string.home_repeated, mistake.topicName, mistake.count),
        subtitle = stringResource(R.string.home_repeated_hint),
        leading = {
            Icon(AppIcons.Bell, contentDescription = null, modifier = Modifier.size(28.dp), tint = AppTheme.colors.danger)
        },
        onClick = { onOpenTopic(mistake.topicId) },
    )
}
