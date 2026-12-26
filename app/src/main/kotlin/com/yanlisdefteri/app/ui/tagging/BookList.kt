package com.yanlisdefteri.app.ui.tagging

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.yanlisdefteri.app.R
import com.yanlisdefteri.app.ui.components.bottomLine
import com.yanlisdefteri.app.ui.icons.AppIcons
import com.yanlisdefteri.app.ui.theme.AppTheme

private const val PURPLE_COVER = 0xFF8A2F6B
private const val SPINE_ALPHA = 0.22f

@Composable
fun BookList(
    books: List<BookOption>,
    selectedId: Long?,
    onSelect: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier.fillMaxWidth()) {
        books.forEach { book ->
            BookRow(book, book.id == selectedId) { onSelect(book.id) }
        }
    }
}

@Composable
private fun BookRow(
    book: BookOption,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .bottomLine(AppTheme.colors.line)
                .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
                .heightIn(min = 72.dp)
                .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        BookCover(book.id)
        Column(Modifier.weight(1f)) {
            Text(
                text = book.name,
                color = AppTheme.colors.ink,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            )
            val subtitle =
                if (book.lastUsed) {
                    stringResource(R.string.tagging_book_last_used)
                } else {
                    book.subject?.let { subjectLabel(it) }
                }
            if (subtitle != null) {
                Text(subtitle, style = AppTheme.typography.bodyMedium, color = AppTheme.colors.muted)
            }
        }
        if (selected) {
            Icon(AppIcons.Check, contentDescription = null, modifier = Modifier.size(24.dp), tint = AppTheme.colors.accent)
        }
    }
}

@Composable
private fun BookCover(bookId: Long) {
    val colors = listOf(AppTheme.colors.brand, Color(PURPLE_COVER), AppTheme.colors.successFill)
    Box(
        Modifier
            .size(width = 36.dp, height = 48.dp)
            .clip(RoundedCornerShape(topStart = 4.dp, topEnd = 7.dp, bottomEnd = 7.dp, bottomStart = 4.dp))
            .background(colors[(bookId - 1).mod(colors.size)]),
    ) {
        Box(Modifier.width(5.dp).fillMaxHeight().background(Color.Black.copy(alpha = SPINE_ALPHA)))
    }
}
