package com.yanlisdefteri.app.ui.exam

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.yanlisdefteri.app.R
import com.yanlisdefteri.app.exam.ExamError
import com.yanlisdefteri.app.exam.ExamUiState
import com.yanlisdefteri.app.exam.SECONDS_PER_MINUTE
import com.yanlisdefteri.app.exam.formatCountdown
import com.yanlisdefteri.app.ui.components.AppButton
import com.yanlisdefteri.app.ui.components.BottomActionBar
import com.yanlisdefteri.app.ui.components.ButtonKind
import com.yanlisdefteri.app.ui.components.ConfirmDialog
import com.yanlisdefteri.app.ui.components.QuestionImage
import com.yanlisdefteri.app.ui.components.StatusBarIcons
import com.yanlisdefteri.app.ui.components.gridBackground
import com.yanlisdefteri.app.ui.icons.AppIcons
import com.yanlisdefteri.app.ui.theme.AppTheme

private const val PASSED_ALPHA = 0.27f

@Composable
fun ExamSolvingScreen(
    state: ExamUiState.Solving,
    onSelect: (Int) -> Unit,
    onFinish: () -> Unit,
) {
    var askFinish by rememberSaveable { mutableStateOf(false) }
    KeepScreenOn()
    StatusBarIcons(darkIcons = false)
    Column(Modifier.fillMaxSize()) {
        CountdownHeader(state, onFinish = { askFinish = true })
        NumberStrip(state.questions.size, state.position, onSelect)
        // Yeni soruya geçince görsel baştan görünür.
        key(state.position) { QuestionBody(state, Modifier.weight(1f)) }
        SolvingBar(state, onSelect)
    }
    if (askFinish) {
        ConfirmDialog(
            title = stringResource(R.string.exam_finish_title),
            message = stringResource(R.string.exam_finish_message),
            confirmText = stringResource(R.string.exam_finish_confirm),
            dismissText = stringResource(R.string.exam_continue),
            onConfirm = {
                askFinish = false
                onFinish()
            },
            onDismiss = { askFinish = false },
        )
    }
}

@Composable
private fun KeepScreenOn() {
    val view = LocalView.current
    DisposableEffect(view) {
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = false }
    }
}

@Composable
private fun CountdownHeader(
    state: ExamUiState.Solving,
    onFinish: () -> Unit,
) {
    val colors = AppTheme.colors
    Column(
        Modifier
            .fillMaxWidth()
            .gridBackground(colors.hero)
            .statusBarsPadding()
            .padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                text = stringResource(R.string.exam_subject_title, state.subject.shortName),
                modifier = Modifier.weight(1f).semantics { heading() },
                style = AppTheme.typography.titleMedium,
                color = colors.onHero,
            )
            AppButton(stringResource(R.string.exam_finish), onFinish, kind = ButtonKind.SECONDARY)
        }
        Countdown(state.remainingSeconds, state.totalMinutes)
    }
}

/** Ekran okuyucu her saniye konuşmasın diye adı yalnız dakika değişince değişir. */
@Composable
private fun Countdown(
    seconds: Long,
    totalMinutes: Int,
) {
    val minutes = (seconds / SECONDS_PER_MINUTE).toInt()
    val spoken =
        if (minutes == 0) {
            stringResource(R.string.exam_time_left_last_minute, totalMinutes)
        } else {
            stringResource(R.string.exam_time_left_spoken, minutes, totalMinutes)
        }
    Column(Modifier.semantics { contentDescription = spoken }) {
        Text(
            text = formatCountdown(seconds),
            modifier = Modifier.semantics { hideFromAccessibility() },
            style = AppTheme.typography.displayLarge.copy(fontFeatureSettings = "tnum"),
            autoSize = TextAutoSize.StepBased(minFontSize = 24.sp, maxFontSize = 64.sp),
            lineHeight = 1.1.em,
            color = AppTheme.colors.onHero,
            softWrap = false,
            maxLines = 1,
        )
        Text(
            stringResource(R.string.exam_time_left, totalMinutes),
            modifier = Modifier.semantics { hideFromAccessibility() },
            style = AppTheme.typography.titleSmall,
            color = AppTheme.colors.onHero,
        )
    }
}

@Composable
private fun NumberStrip(
    count: Int,
    position: Int,
    onSelect: (Int) -> Unit,
) {
    val list = rememberLazyListState()
    LaunchedEffect(position) {
        val visible = list.layoutInfo.visibleItemsInfo
        val width = list.layoutInfo.viewportSize.width
        val shown = visible.any { it.index == position && it.offset >= 0 && it.offset + it.size <= width }
        if (!shown) list.scrollToItem((position - 2).coerceAtLeast(0))
    }
    LazyRow(
        state = list,
        modifier = Modifier.fillMaxWidth().padding(start = 18.dp, end = 18.dp, top = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        items(count) { index -> NumberCell(index, position, onSelect) }
    }
}

@Composable
private fun NumberCell(
    index: Int,
    position: Int,
    onSelect: (Int) -> Unit,
) {
    val colors = AppTheme.colors
    val selected = index == position
    val name = stringResource(R.string.exam_question_number, index + 1)
    Box(
        Modifier
            .size(48.dp)
            .selectable(selected = selected) { onSelect(index) }
            .semantics { contentDescription = name },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .widthIn(min = 42.dp)
                .height(36.dp)
                .background(cellColor(index, position), RoundedCornerShape(10.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = (index + 1).toString(),
                modifier = Modifier.clearAndSetSemantics {},
                style = TextStyle(fontFamily = AppTheme.typography.titleSmall.fontFamily, fontSize = 14.sp),
                color = if (selected) colors.onBrand else colors.onTint,
            )
        }
    }
}

@Composable
private fun cellColor(
    index: Int,
    position: Int,
): Color {
    val colors = AppTheme.colors
    return when {
        index == position -> colors.brand
        index < position -> colors.accent.copy(alpha = PASSED_ALPHA).compositeOver(colors.background)
        else -> colors.tint
    }
}

@Composable
private fun QuestionBody(
    state: ExamUiState.Solving,
    modifier: Modifier = Modifier,
) {
    val number = state.position + 1
    Column(
        modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = stringResource(R.string.exam_question_title, number),
            modifier = Modifier.semantics { heading() },
            style = AppTheme.typography.titleLarge,
            color = AppTheme.colors.ink,
        )
        QuestionImage(
            path = state.questions[state.position].image.path,
            contentDescription = stringResource(R.string.exam_question_image, number),
            modifier = Modifier.fillMaxWidth(),
            maxHeight = Dp.Infinity,
        )
        Text(stringResource(R.string.exam_hint), style = AppTheme.typography.bodyMedium, color = AppTheme.colors.muted)
    }
}

@Composable
private fun SolvingBar(
    state: ExamUiState.Solving,
    onSelect: (Int) -> Unit,
) {
    BottomActionBar {
        if (state.error == ExamError.STORE) ExamErrorText(stringResource(R.string.exam_store_error))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            AppButton(
                text = stringResource(R.string.exam_previous),
                onClick = { onSelect(state.position - 1) },
                // Sabit oran büyük yazıda "Önceki"yi ikiye bölüyor.
                modifier = Modifier.widthIn(min = 130.dp),
                kind = ButtonKind.TONAL,
                icon = AppIcons.Back,
                enabled = state.position > 0,
            )
            AppButton(
                text = stringResource(R.string.exam_next),
                onClick = { onSelect(state.position + 1) },
                modifier = Modifier.weight(1f),
                enabled = state.position < state.questions.lastIndex,
            )
        }
    }
}
