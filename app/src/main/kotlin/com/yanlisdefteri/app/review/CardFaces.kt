package com.yanlisdefteri.app.review

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.yanlisdefteri.app.R
import com.yanlisdefteri.app.ui.components.AppButton
import com.yanlisdefteri.app.ui.components.ButtonKind
import com.yanlisdefteri.app.ui.components.QuestionImage
import com.yanlisdefteri.app.ui.icons.AppIcons
import com.yanlisdefteri.app.ui.theme.AppTheme
import java.io.File
import java.time.LocalDate
import java.time.temporal.ChronoUnit

@Composable
internal fun CardFront(
    card: ReviewCard,
    today: LocalDate,
    onShowSolution: () -> Unit,
    modifier: Modifier = Modifier,
) {
    CardFace(
        title = card.topicName,
        subtitle = lastResultText(card.lastResult, today),
        image = card.image,
        imageDescription = stringResource(R.string.review_question_image),
        modifier = modifier,
    ) {
        if (card.solutionImage != null) {
            CardButton(stringResource(R.string.review_solution), AppIcons.Picture, onShowSolution)
        }
    }
}

@Composable
internal fun CardBack(
    card: ReviewCard,
    onShowQuestion: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val file = card.solutionImage ?: return
    val months = stringArrayResource(R.array.review_month_added)
    val date = card.solutionAddedOn
    CardFace(
        title = stringResource(R.string.review_solution_title),
        subtitle =
            if (date == null) {
                card.topicName
            } else {
                stringResource(R.string.review_solution_added, card.topicName, date.dayOfMonth, months[date.monthValue - 1])
            },
        image = file,
        imageDescription = stringResource(R.string.review_solution_image),
        modifier = modifier,
    ) {
        CardButton(stringResource(R.string.review_back_to_question), AppIcons.Undo, onShowQuestion)
    }
}

@Composable
private fun CardFace(
    title: String,
    subtitle: String,
    image: File,
    imageDescription: String,
    modifier: Modifier = Modifier,
    button: @Composable () -> Unit,
) {
    val colors = AppTheme.colors
    Column(
        modifier.background(colors.surface, RoundedCornerShape(18.dp)).padding(22.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        Text(
            text = title,
            modifier = Modifier.semantics { heading() },
            style = AppTheme.typography.titleLarge,
            color = colors.ink,
        )
        Text(subtitle, style = AppTheme.typography.bodyMedium, color = colors.muted)
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth().padding(vertical = 11.dp)) {
            // Kısa soru ortada durur, uzunu kart içinde kayar.
            Column(
                Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).heightIn(min = maxHeight),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                QuestionImage(image.path, imageDescription, Modifier.fillMaxWidth(), maxHeight = Dp.Infinity)
            }
        }
        button()
    }
}

@Composable
private fun CardButton(
    text: String,
    icon: ImageVector,
    onClick: () -> Unit,
) {
    AppButton(text, onClick, Modifier.fillMaxWidth(), ButtonKind.TONAL, icon)
}

@Composable
private fun lastResultText(
    result: LastResult?,
    today: LocalDate,
): String {
    if (result == null) return stringResource(R.string.review_first_time)
    val days = ChronoUnit.DAYS.between(result.date, today).toInt()
    return when {
        days <= 0 -> stringResource(if (result.solved) R.string.review_today_solved else R.string.review_today_failed)
        days == 1 -> stringResource(if (result.solved) R.string.review_yesterday_solved else R.string.review_yesterday_failed)
        else -> stringResource(if (result.solved) R.string.review_days_solved else R.string.review_days_failed, days)
    }
}
