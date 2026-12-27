package com.yanlisdefteri.app.ui.results

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.yanlisdefteri.app.R
import com.yanlisdefteri.app.ui.components.LocalImage
import com.yanlisdefteri.app.ui.icons.AppIcons
import com.yanlisdefteri.app.ui.theme.AppTheme
import java.time.LocalDate

private const val MAX_COLUMNS = 4
private const val MIN_COLUMNS = 2
private val minCellWidth = 72.dp
private val cellGap = 10.dp

internal fun gridColumns(
    width: Dp,
    fontScale: Float,
): Int = ((width + cellGap) / (minCellWidth * fontScale + cellGap)).toInt().coerceIn(MIN_COLUMNS, MAX_COLUMNS)

internal fun LazyListScope.questionGrid(
    drafts: List<DraftQuestion>,
    columns: Int,
    enabled: Boolean,
    onEdit: (String) -> Unit,
) {
    val rows = drafts.withIndex().chunked(columns)
    items(rows.size, key = { "questions-${rows[it].first().value.id}" }) { index ->
        Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(cellGap)) {
            rows[index].forEach { (position, draft) ->
                key(draft.id) {
                    QuestionCell(position + 1, draft, enabled, { onEdit(draft.id) }, Modifier.weight(1f))
                }
            }
            repeat(columns - rows[index].size) { Spacer(Modifier.weight(1f)) }
        }
    }
}

@Composable
private fun QuestionCell(
    number: Int,
    draft: DraftQuestion,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val topic =
        draft.topicName
            ?: stringResource(if (draft.labelPending) R.string.results_label_pending else R.string.results_no_topic)
    val label = stringResource(R.string.results_question_label, number, topic)
    val check = stringResource(R.string.tagging_check).takeIf { draft.needsCheck }
    val quality = stringResource(R.string.results_low_quality).takeIf { draft.lowQuality }
    val warnings = listOfNotNull(check, quality).joinToString()
    val shape = RoundedCornerShape(6.dp)
    Column(
        modifier
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .semantics(mergeDescendants = true) {
                contentDescription = label
                if (warnings.isNotEmpty()) stateDescription = warnings
            },
    ) {
        Column(Modifier.clearAndSetSemantics {}) {
            LocalImage(
                path = draft.imagePath,
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .aspectRatio(THUMB_RATIO)
                        .clip(shape)
                        .border(1.dp, AppTheme.colors.line, shape),
            )
            Text(
                text = topic,
                style = AppTheme.typography.bodySmall,
                color = AppTheme.colors.ink,
                modifier = Modifier.padding(top = 5.dp),
            )
            CellWarnings(check, quality)
        }
    }
}

@Composable
private fun CellWarnings(
    check: String?,
    quality: String?,
) {
    if (check != null) {
        Text(
            check,
            style = AppTheme.typography.bodySmall,
            color = AppTheme.colors.onHighlight,
            fontWeight = FontWeight.SemiBold,
            modifier =
                Modifier
                    .background(AppTheme.colors.highlight, RoundedCornerShape(6.dp))
                    .padding(horizontal = 4.dp),
        )
    }
    if (quality != null) {
        Text(
            quality,
            style = AppTheme.typography.bodySmall,
            color = AppTheme.colors.danger,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

private const val THUMB_RATIO = 80f / 92f

@Composable
internal fun DuplicateRow(
    count: Int,
    kind: TwinKind,
    hint: DuplicateHint?,
    today: LocalDate,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val added = hint?.let { addedText(LocalResources.current, it.addedOn, today) }
    DuplicateBanner(
        title = stringResource(kind.row, count),
        subtitle = added?.let { day -> hint.topicName?.let { stringResource(R.string.results_duplicate_hint, it, day) } ?: day },
        enabled = enabled,
        onClick = onClick,
        modifier = Modifier.padding(top = 18.dp),
    )
}

/** Aynı soru uyarısının sarı satırı; Soru bilgisi ekranı da bunu kullanır. */
@Composable
internal fun DuplicateBanner(
    title: String,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
) {
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(AppTheme.colors.warningSurface)
                .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
                .heightIn(min = 60.dp)
                .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = AppTheme.typography.titleMedium, color = AppTheme.colors.ink)
            if (subtitle != null) {
                Text(subtitle, style = AppTheme.typography.bodyMedium, color = AppTheme.colors.ink)
            }
        }
        Icon(AppIcons.Next, contentDescription = null, modifier = Modifier.size(20.dp), tint = AppTheme.colors.ink)
    }
}
