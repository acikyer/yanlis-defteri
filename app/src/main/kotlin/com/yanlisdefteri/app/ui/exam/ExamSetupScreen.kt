package com.yanlisdefteri.app.ui.exam

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.yanlisdefteri.app.R
import com.yanlisdefteri.app.exam.ExamSetupState
import com.yanlisdefteri.app.exam.MAX_MINUTES
import com.yanlisdefteri.app.exam.MIN_MINUTES
import com.yanlisdefteri.app.exam.SECONDS_PER_MINUTE
import com.yanlisdefteri.app.exam.SetupError
import com.yanlisdefteri.app.exam.formatCountdown
import com.yanlisdefteri.app.ui.components.AppButton
import com.yanlisdefteri.app.ui.components.BottomActionBar
import com.yanlisdefteri.app.ui.components.ButtonKind
import com.yanlisdefteri.app.ui.components.ChipGrid
import com.yanlisdefteri.app.ui.components.Stepper
import com.yanlisdefteri.app.ui.components.TopHeader
import com.yanlisdefteri.app.ui.components.bottomLine
import com.yanlisdefteri.app.ui.components.handRing
import com.yanlisdefteri.app.ui.icons.AppIcons
import com.yanlisdefteri.app.ui.theme.AppTheme
import com.yanlisdefteri.core.model.Subject
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale

private const val MINUTE_STEP = 5
private val TURKISH = Locale.forLanguageTag("tr-TR")

@Composable
fun ExamSetupScreen(
    state: ExamSetupState,
    onBack: () -> Unit,
    onSubject: (Subject) -> Unit,
    onCount: (Int) -> Unit,
    onMinutes: (Int) -> Unit,
    onStart: () -> Unit,
    onRetry: () -> Unit,
) {
    Column(Modifier.fillMaxSize()) {
        TopHeader(
            title = stringResource(R.string.exam_setup_title),
            subtitle = stringResource(R.string.exam_setup_subtitle),
            onBack = onBack,
        )
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
            Text(
                text = stringResource(R.string.exam_setup_subject),
                modifier = Modifier.padding(top = 6.dp, bottom = 9.dp).semantics { heading() },
                style = AppTheme.typography.titleSmall,
                color = AppTheme.colors.ink,
            )
            ChipGrid(Subject.entries, { it.shortName }, { it == state.subject }, onSubject)
            // Okunamayan defter boş defter gibi görünmesin.
            if (!state.loading && state.error != SetupError.LOAD) SetupValues(state, onCount, onMinutes)
        }
        SetupBar(state, onStart, onRetry)
    }
}

@Composable
private fun SetupValues(
    state: ExamSetupState,
    onCount: (Int) -> Unit,
    onMinutes: (Int) -> Unit,
) {
    val hasQuestions = state.count > 0
    SettingLine(
        title = stringResource(R.string.exam_setup_count),
        detail = stringResource(R.string.exam_setup_available, state.available),
        modifier = Modifier.padding(top = 16.dp),
    ) {
        Stepper(state.count, onCount, if (hasQuestions) 1..state.available else 0..0)
    }
    SettingLine(
        title = stringResource(R.string.exam_setup_duration),
        detail = if (hasQuestions) perQuestionText(state) else null,
    ) {
        Stepper(
            value = state.minutes,
            onValueChange = onMinutes,
            range = if (hasQuestions) MIN_MINUTES..MAX_MINUTES else 0..0,
            valueText = stringResource(R.string.exam_setup_minutes, state.minutes),
            step = MINUTE_STEP,
        )
    }
    RingTime(formatCountdown(state.minutes.toLong() * SECONDS_PER_MINUTE))
}

@Composable
private fun perQuestionText(state: ExamSetupState): String {
    val ratio = DecimalFormat("0.##", DecimalFormatSymbols(TURKISH)).format(state.minutes.toDouble() / state.count)
    return stringResource(R.string.exam_setup_per_question, ratio)
}

@Composable
private fun SettingLine(
    title: String,
    detail: String?,
    modifier: Modifier = Modifier,
    control: @Composable () -> Unit,
) {
    Row(
        modifier.fillMaxWidth().bottomLine(AppTheme.colors.line).padding(vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = AppTheme.typography.titleMedium, color = AppTheme.colors.ink)
            if (detail != null) {
                Text(detail, style = AppTheme.typography.bodyMedium, color = AppTheme.colors.muted)
            }
        }
        control()
    }
}

@Composable
private fun RingTime(time: String) {
    Column(Modifier.fillMaxWidth().padding(vertical = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = time,
            modifier = Modifier.handRing().padding(horizontal = 26.dp, vertical = 9.dp),
            style = AppTheme.typography.displayLarge,
            autoSize = TextAutoSize.StepBased(minFontSize = 24.sp, maxFontSize = 72.sp),
            lineHeight = 1.4.em,
            fontWeight = FontWeight.Bold,
            color = AppTheme.colors.ink,
            softWrap = false,
            maxLines = 1,
        )
    }
}

@Composable
private fun SetupBar(
    state: ExamSetupState,
    onStart: () -> Unit,
    onRetry: () -> Unit,
) {
    val message =
        when {
            state.error == SetupError.LOAD -> R.string.exam_setup_load_error
            state.error == SetupError.START -> R.string.exam_setup_start_error
            state.error == SetupError.NO_QUESTIONS -> R.string.exam_setup_empty
            !state.loading && state.available == 0 -> R.string.exam_setup_empty
            else -> null
        }
    BottomActionBar {
        if (message != null) {
            Text(
                text = stringResource(message),
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                style = AppTheme.typography.bodyMedium,
                color = if (state.error != null) AppTheme.colors.danger else AppTheme.colors.muted,
            )
        }
        if (state.error == SetupError.LOAD) {
            AppButton(stringResource(R.string.exam_retry), onRetry, Modifier.fillMaxWidth(), ButtonKind.TONAL)
        }
        AppButton(
            text = stringResource(R.string.exam_setup_start),
            onClick = onStart,
            modifier = Modifier.fillMaxWidth(),
            icon = AppIcons.Clock,
            enabled = state.canStart,
        )
    }
}
