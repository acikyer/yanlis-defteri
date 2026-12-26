package com.yanlisdefteri.app.review

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.yanlisdefteri.app.R
import com.yanlisdefteri.app.ui.components.AppButton
import com.yanlisdefteri.app.ui.components.BottomActionBar
import com.yanlisdefteri.app.ui.components.ButtonKind
import com.yanlisdefteri.app.ui.components.CheckboxRow
import com.yanlisdefteri.app.ui.components.EmptyState
import com.yanlisdefteri.app.ui.components.Stepper
import com.yanlisdefteri.app.ui.components.TopHeader
import com.yanlisdefteri.app.ui.components.ValueRow
import com.yanlisdefteri.app.ui.components.bottomLine
import com.yanlisdefteri.app.ui.components.topLine
import com.yanlisdefteri.app.ui.icons.AppIcons
import com.yanlisdefteri.app.ui.theme.AppTheme
import com.yanlisdefteri.core.review.ReviewSchedule
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

private val TIME_FORMAT = DateTimeFormatter.ofPattern("HH.mm", Locale.forLanguageTag("tr-TR"))

data class ReviewSettingsActions(
    val onBack: () -> Unit,
    val onGoal: (Int) -> Unit,
    val onReminderToggle: (Boolean) -> Unit,
    val onTime: (LocalTime) -> Unit,
    val onOpenNotificationSettings: () -> Unit,
    val onSave: () -> Unit,
    val onRetry: () -> Unit,
)

@Composable
fun ReviewSettingsScreen(
    state: ReviewSettingsState,
    intervalDays: List<Int>,
    notificationBlocked: Boolean,
    actions: ReviewSettingsActions,
    modifier: Modifier = Modifier,
) {
    Column(modifier.fillMaxSize()) {
        TopHeader(stringResource(R.string.review_settings_title), onBack = actions.onBack)
        when (state) {
            ReviewSettingsState.Loading -> {
                Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            }

            ReviewSettingsState.LoadError -> {
                LoadFailed(actions.onRetry, Modifier.weight(1f))
            }

            is ReviewSettingsState.Editing -> {
                Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
                    GoalRow(state.draft.dailyGoal, actions.onGoal)
                    ReminderRows(state.draft, notificationBlocked, actions)
                    Schedule(intervalDays)
                }
                SaveBar(state, actions.onSave)
            }
        }
    }
}

@Composable
private fun LoadFailed(
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(modifier.fillMaxWidth().verticalScroll(rememberScrollState()), contentAlignment = Alignment.Center) {
        EmptyState(
            icon = AppIcons.Bell,
            title = stringResource(R.string.review_settings_error_title),
            message = stringResource(R.string.review_settings_error_message),
        ) {
            AppButton(stringResource(R.string.review_retry), onRetry, Modifier.fillMaxWidth())
        }
    }
}

@Composable
private fun GoalRow(
    goal: Int,
    onGoal: (Int) -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().bottomLine(AppTheme.colors.line).padding(top = 8.dp, bottom = 20.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(R.string.review_goal_label),
            modifier = Modifier.weight(1f),
            style = AppTheme.typography.titleMedium,
            color = AppTheme.colors.ink,
        )
        Stepper(goal, onGoal, GOAL_RANGE, valueText = stringResource(R.string.review_goal_value, goal))
    }
}

@Composable
private fun ReminderRows(
    draft: ReviewSettings,
    blocked: Boolean,
    actions: ReviewSettingsActions,
) {
    var picking by rememberSaveable { mutableStateOf(false) }
    CheckboxRow(
        title = stringResource(R.string.review_reminder_toggle),
        checked = draft.reminderEnabled,
        onCheckedChange = actions.onReminderToggle,
        subtitle = stringResource(R.string.review_reminder_hint),
    )
    if (blocked) {
        Column(Modifier.padding(vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = stringResource(R.string.review_reminder_blocked),
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .background(AppTheme.colors.warningSurface, RoundedCornerShape(12.dp))
                        .padding(12.dp),
                style = AppTheme.typography.bodyMedium,
                color = AppTheme.colors.ink,
            )
            AppButton(
                text = stringResource(R.string.review_open_settings),
                onClick = actions.onOpenNotificationSettings,
                modifier = Modifier.fillMaxWidth(),
                kind = ButtonKind.TONAL,
            )
        }
    }
    ValueRow(
        label = stringResource(R.string.review_time_label),
        value = draft.reminderTime.format(TIME_FORMAT),
        onClick = { picking = true },
        enabled = draft.reminderEnabled,
    )
    if (picking) {
        ReminderTimeDialog(
            initial = draft.reminderTime,
            onConfirm = {
                actions.onTime(it)
                picking = false
            },
            onDismiss = { picking = false },
        )
    }
}

@Composable
private fun Schedule(intervalDays: List<Int>) {
    val colors = AppTheme.colors
    Text(
        text = stringResource(R.string.review_schedule_title),
        modifier = Modifier.padding(top = 30.dp, bottom = 14.dp).semantics { heading() },
        style = AppTheme.typography.titleLarge,
        color = colors.ink,
    )
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        intervalDays.forEach { days ->
            Column(
                Modifier.weight(1f).background(colors.tint, RoundedCornerShape(12.dp)).padding(vertical = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(days.toString(), style = AppTheme.typography.headlineSmall, color = colors.accent)
                Text(stringResource(R.string.review_day_unit), style = AppTheme.typography.bodySmall, color = colors.muted)
            }
        }
    }
    Text(
        text = stringResource(R.string.review_schedule_rule),
        modifier = Modifier.padding(top = 14.dp),
        style = AppTheme.typography.bodyMedium,
        color = colors.ink,
    )
    Row(
        Modifier
            .fillMaxWidth()
            .padding(top = 30.dp)
            .topLine(colors.line)
            .padding(vertical = 20.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row {
            repeat(ReviewSchedule.LEARNED_STREAK) {
                Icon(AppIcons.Check, contentDescription = null, modifier = Modifier.size(26.dp), tint = colors.success)
            }
        }
        Text(
            text = stringResource(R.string.review_learned_rule, ReviewSchedule.LEARNED_STREAK),
            modifier = Modifier.weight(1f),
            style = AppTheme.typography.bodyMedium,
            color = colors.ink,
        )
    }
}

@Composable
private fun SaveBar(
    state: ReviewSettingsState.Editing,
    onSave: () -> Unit,
) {
    BottomActionBar {
        val error =
            when {
                state.saveFailed -> R.string.review_settings_save_failed
                state.reminderFailed -> R.string.review_settings_reminder_failed
                else -> null
            }
        if (error != null) {
            Text(
                text = stringResource(error),
                modifier = Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite },
                style = AppTheme.typography.bodyMedium,
                color = AppTheme.colors.danger,
                textAlign = TextAlign.Center,
            )
        }
        AppButton(
            text = stringResource(R.string.review_save),
            onClick = onSave,
            modifier = Modifier.fillMaxWidth(),
            icon = AppIcons.Check,
            enabled = !state.saving,
        )
    }
}
