package com.yanlisdefteri.app.ui.topics

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.yanlisdefteri.app.R
import com.yanlisdefteri.app.ui.components.EmptyState
import com.yanlisdefteri.app.ui.icons.AppIcons

@Composable
internal fun BooksTab(
    books: List<BookSummary>,
    expanded: List<String>,
    onExpand: (String) -> Unit,
    onOpenBook: (bookName: String, testName: String?) -> Unit,
) {
    if (books.isEmpty()) {
        Box(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), contentAlignment = Alignment.Center) {
            EmptyState(
                icon = AppIcons.Book,
                title = stringResource(R.string.topics_books_empty_title),
                message = stringResource(R.string.topics_books_empty_message),
                modifier = Modifier.padding(vertical = 48.dp),
            )
        }
        return
    }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(horizontal = 20.dp)) {
        items(books, key = { it.name }) { book ->
            BookSection(book, book.name in expanded, { onExpand(book.name) }, onOpenBook)
        }
    }
}
