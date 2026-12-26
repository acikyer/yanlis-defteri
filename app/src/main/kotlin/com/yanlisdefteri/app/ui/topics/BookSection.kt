package com.yanlisdefteri.app.ui.topics

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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

@Composable
internal fun BookSection(
    book: BookSummary,
    expanded: Boolean,
    onExpand: () -> Unit,
    onOpenBook: (bookName: String, testName: String?) -> Unit,
) {
    Column(Modifier.fillMaxWidth().bottomLine(AppTheme.colors.line).padding(vertical = 12.dp)) {
        BookHeader(book) { onOpenBook(book.name, null) }
        val shown = if (expanded) book.tests else book.tests.take(VISIBLE_TESTS)
        val highest = book.tests.firstOrNull()?.count ?: 0
        val names = book.tests.map { it.name }
        shown.forEachIndexed { index, test ->
            TestRow(test, showsAsTestNumber(test.name, names), test.count.toFloat() / highest, index == 0) {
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

@Composable
private fun BookHeader(
    book: BookSummary,
    onClick: () -> Unit,
) {
    val colors = AppTheme.colors
    val total = stringResource(R.string.topics_book_total, book.total)
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .clickable(role = Role.Button, onClick = onClick)
                .semantics {
                    heading()
                    stateDescription = total
                }.heightIn(min = 58.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        BookCover(colors.bookCover(book.name))
        Column(Modifier.weight(1f)) {
            Text(book.name, style = AppTheme.typography.titleMedium, color = colors.ink)
            if (book.subjects.isNotEmpty()) {
                Text(
                    book.subjects.joinToString { it.displayName },
                    style = AppTheme.typography.bodyMedium,
                    color = colors.muted,
                )
            }
        }
        Text(
            book.total.toString(),
            Modifier.clearAndSetSemantics {},
            style = AppTheme.typography.headlineMedium,
            color = colors.ink,
        )
    }
}

@Composable
private fun BookCover(color: Color) {
    Box(
        Modifier
            .size(44.dp, 58.dp)
            .clip(RoundedCornerShape(topStart = 4.dp, topEnd = 8.dp, bottomEnd = 8.dp, bottomStart = 4.dp))
            .background(color)
            .drawBehind { drawRect(Color.Black.copy(alpha = SPINE_ALPHA), size = Size(6.dp.toPx(), size.height)) },
    )
}

@Composable
private fun TestRow(
    test: TestCount,
    numbered: Boolean,
    fraction: Float,
    highlighted: Boolean,
    onClick: () -> Unit,
) {
    val colors = AppTheme.colors
    val label = if (numbered) stringResource(R.string.topics_test_number, test.name) else test.name
    val total = stringResource(R.string.topics_book_total, test.count)
    // Büyük yazıda etiket sütunu da genişler; sözcük ortadan bölünmez.
    val labelWeight = LocalDensity.current.fontScale
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .clickable(role = Role.Button, onClick = onClick)
                .semantics { stateDescription = total }
                .heightIn(min = 48.dp)
                .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(label, Modifier.weight(labelWeight), style = AppTheme.typography.bodyMedium, color = colors.ink)
        TopicBar(fraction, highlighted, Modifier.weight(BAR_WEIGHT))
        Text(
            test.count.toString(),
            Modifier.widthIn(min = 24.dp).clearAndSetSemantics {},
            style = AppTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
            color = colors.ink,
            textAlign = TextAlign.End,
        )
    }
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
