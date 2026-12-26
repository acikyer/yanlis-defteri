package com.yanlisdefteri.app.ui.topics

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.yanlisdefteri.app.R
import com.yanlisdefteri.app.ui.components.bottomLine
import com.yanlisdefteri.app.ui.theme.AppTheme

private const val VISIBLE_TESTS = 5
private const val BAR_WEIGHT = 2.8f
private const val SPINE_ALPHA = 0.22f
private val COVER_WIDTH = 44.dp
private val COVER_HEIGHT = 58.dp
private val HEADER_GAP = 14.dp
private val ROW_GAP = 10.dp
private val COUNT_MIN_WIDTH = 24.dp

@Composable
internal fun BookSection(
    book: BookSummary,
    expanded: Boolean,
    onExpand: () -> Unit,
    onOpenBook: (bookName: String, testName: String?) -> Unit,
) {
    BoxWithConstraints(Modifier.fillMaxWidth().bottomLine(AppTheme.colors.line).padding(vertical = 12.dp)) {
        val rowWidth = constraints.maxWidth
        val shown = if (expanded) book.tests else book.tests.take(VISIBLE_TESTS)
        val highest = book.tests.firstOrNull()?.count ?: 0
        val names = book.tests.map { it.name }
        val labels =
            shown.map {
                if (showsAsTestNumber(it.name, names)) stringResource(R.string.topics_test_number, it.name) else it.name
            }
        val stacked = !labelsFitColumn(labels, shown.map { it.count.toString() }, rowWidth)
        Column {
            BookHeader(book, rowWidth) { onOpenBook(book.name, null) }
            shown.forEachIndexed { index, test ->
                TestRow(labels[index], test.count, test.count.toFloat() / highest, index == 0, stacked) {
                    onOpenBook(book.name, test.name)
                }
            }
            if (shown.size < book.tests.size) {
                TextButton(onClick = onExpand, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text(stringResource(R.string.topics_show_all_tests, book.tests.size), style = AppTheme.typography.titleSmall)
                }
            }
            if (book.withoutTest > 0) MissingTestRow(book.withoutTest)
        }
    }
}

// Büyük yazıda etiket sütunu da genişler.
@Composable
private fun labelWeight(): Float = LocalDensity.current.fontScale

@Composable
private fun labelsFitColumn(
    labels: List<String>,
    counts: List<String>,
    rowWidth: Int,
): Boolean {
    val style = AppTheme.typography.bodyMedium
    val widest = rememberWidestWord(labels, style)
    val count = rememberWidestWord(counts, style.copy(fontWeight = FontWeight.SemiBold))
    val weight = labelWeight()
    return with(LocalDensity.current) {
        val shared = rowWidth - 2 * ROW_GAP.roundToPx() - maxOf(count, COUNT_MIN_WIDTH.roundToPx())
        widest <= shared * weight / (weight + BAR_WEIGHT)
    }
}

@Composable
private fun BookHeader(
    book: BookSummary,
    rowWidth: Int,
    onClick: () -> Unit,
) {
    val colors = AppTheme.colors
    val total = stringResource(R.string.topics_book_total, book.total)
    val subjects = book.subjects.joinToString { it.displayName }
    val widest =
        maxOf(
            rememberWidestWord(listOf(book.name), AppTheme.typography.titleMedium),
            rememberWidestWord(listOf(subjects), AppTheme.typography.bodyMedium),
        )
    val count = rememberWidestWord(listOf(book.total.toString()), AppTheme.typography.headlineMedium)
    val stacked =
        with(LocalDensity.current) {
            widest > rowWidth - COVER_WIDTH.roundToPx() - 2 * HEADER_GAP.roundToPx() - count
        }
    val modifier =
        Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .semantics {
                heading()
                stateDescription = total
            }.heightIn(min = COVER_HEIGHT)
    val title: @Composable (Modifier) -> Unit = { titleModifier ->
        Column(titleModifier) {
            Text(book.name, style = AppTheme.typography.titleMedium, color = colors.ink)
            if (subjects.isNotEmpty()) {
                Text(subjects, style = AppTheme.typography.bodyMedium, color = colors.muted)
            }
        }
    }
    val number: @Composable () -> Unit = {
        Text(
            book.total.toString(),
            Modifier.clearAndSetSemantics {},
            style = AppTheme.typography.headlineMedium,
            color = colors.ink,
        )
    }
    if (stacked) {
        Column(modifier) {
            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                BookCover(colors.bookCover(book.name))
                number()
            }
            title(Modifier.fillMaxWidth())
        }
    } else {
        Row(modifier, Arrangement.spacedBy(HEADER_GAP), Alignment.CenterVertically) {
            BookCover(colors.bookCover(book.name))
            title(Modifier.weight(1f))
            number()
        }
    }
}

@Composable
private fun BookCover(color: Color) {
    Box(
        Modifier
            .size(COVER_WIDTH, COVER_HEIGHT)
            .clip(RoundedCornerShape(topStart = 4.dp, topEnd = 8.dp, bottomEnd = 8.dp, bottomStart = 4.dp))
            .background(color)
            .drawBehind { drawRect(Color.Black.copy(alpha = SPINE_ALPHA), size = Size(6.dp.toPx(), size.height)) },
    )
}

@Composable
private fun TestRow(
    label: String,
    count: Int,
    fraction: Float,
    highlighted: Boolean,
    stacked: Boolean,
    onClick: () -> Unit,
) {
    val total = stringResource(R.string.topics_book_total, count)
    val modifier =
        Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { stateDescription = total }
            .heightIn(min = 48.dp)
            .padding(vertical = 4.dp)
    if (stacked) {
        Column(modifier, verticalArrangement = Arrangement.Center) {
            TestLabel(label)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(ROW_GAP)) {
                TopicBar(fraction, highlighted, Modifier.weight(1f))
                TestTotal(count)
            }
        }
    } else {
        Row(modifier, Arrangement.spacedBy(ROW_GAP), Alignment.CenterVertically) {
            TestLabel(label, Modifier.weight(labelWeight()))
            TopicBar(fraction, highlighted, Modifier.weight(BAR_WEIGHT))
            TestTotal(count)
        }
    }
}

@Composable
private fun TestLabel(
    label: String,
    modifier: Modifier = Modifier,
) {
    Text(label, modifier, style = AppTheme.typography.bodyMedium, color = AppTheme.colors.ink)
}

@Composable
private fun TestTotal(count: Int) {
    Text(
        count.toString(),
        Modifier.widthIn(min = COUNT_MIN_WIDTH).clearAndSetSemantics {},
        style = AppTheme.typography.bodyMedium,
        fontWeight = FontWeight.SemiBold,
        color = AppTheme.colors.ink,
        textAlign = TextAlign.End,
    )
}

@Composable
private fun MissingTestRow(count: Int) {
    val colors = AppTheme.colors
    Row(
        modifier = Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}.heightIn(min = 40.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(
            stringResource(R.string.topics_test_missing),
            Modifier.weight(1f),
            style = AppTheme.typography.bodyMedium,
            color = colors.muted,
        )
        Text(count.toString(), style = AppTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = colors.muted)
    }
}
