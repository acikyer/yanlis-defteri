package com.yanlisdefteri.app.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.yanlisdefteri.app.R
import com.yanlisdefteri.app.ui.components.handRing
import com.yanlisdefteri.app.ui.theme.AppTheme

// Kâğıt iki temada da beyazdır; üstündeki çizgiler bu yüzden tema rengi almaz.
private const val PAPER_INK_ARGB = 0xFF9CA2BF
private val PaperInk = Color(PAPER_INK_ARGB)
private const val PAPER_TILT = -4f
private const val MIDDLE_LINE = 0.85f
private const val SHORT_LINE = 0.6f

@Composable
internal fun HomeWelcome() {
    Column(
        modifier = Modifier.fillMaxWidth().padding(top = 18.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        PaperDrawing()
        Text(
            text = stringResource(R.string.home_welcome_title),
            style = AppTheme.typography.headlineSmall,
            color = AppTheme.colors.ink,
            textAlign = TextAlign.Center,
            modifier = Modifier.semantics { heading() },
        )
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            listOf(R.string.home_step_capture, R.string.home_step_tag, R.string.home_step_print)
                .forEachIndexed { index, step -> WelcomeStep(index + 1, stringResource(step)) }
        }
    }
}

@Composable
private fun PaperDrawing() {
    Column(
        modifier =
            Modifier
                .rotate(PAPER_TILT)
                .shadow(8.dp, RoundedCornerShape(4.dp))
                .background(Color.White, RoundedCornerShape(4.dp))
                .border(1.dp, AppTheme.colors.line, RoundedCornerShape(4.dp))
                .width(148.dp)
                .padding(14.dp)
                .clearAndSetSemantics {},
        verticalArrangement = Arrangement.spacedBy(9.dp),
    ) {
        PaperLine(1f)
        PaperLine(MIDDLE_LINE)
        PaperLine(SHORT_LINE)
        repeat(2) { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                AnswerOption(circled = false)
                AnswerOption(circled = row == 1)
            }
        }
    }
}

@Composable
private fun PaperLine(fraction: Float) {
    Box(Modifier.fillMaxWidth(fraction).height(5.dp).background(PaperInk, CircleShape))
}

@Composable
private fun AnswerOption(circled: Boolean) {
    val ring = if (circled) Modifier.handRing(strokeWidth = 2.5.dp) else Modifier
    Row(
        modifier = Modifier.width(50.dp).then(ring).padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Box(Modifier.size(8.dp).border(1.5.dp, PaperInk, CircleShape))
        Box(Modifier.width(20.dp).height(5.dp).background(PaperInk, CircleShape))
    }
}

@Composable
private fun WelcomeStep(
    number: Int,
    text: String,
) {
    Row(
        modifier = Modifier.fillMaxWidth().semantics(mergeDescendants = true) {},
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Box(Modifier.size(36.dp).background(AppTheme.colors.tint, CircleShape), contentAlignment = Alignment.Center) {
            Text(number.toString(), style = AppTheme.typography.titleSmall, color = AppTheme.colors.onTint)
        }
        Text(text, Modifier.weight(1f), color = AppTheme.colors.ink)
    }
}
