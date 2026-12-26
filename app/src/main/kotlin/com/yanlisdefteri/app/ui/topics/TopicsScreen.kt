package com.yanlisdefteri.app.ui.topics

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.yanlisdefteri.app.R
import com.yanlisdefteri.app.ui.components.AppIconButton
import com.yanlisdefteri.app.ui.components.SegmentedControl
import com.yanlisdefteri.app.ui.components.TopHeader
import com.yanlisdefteri.app.ui.icons.AppIcons
import com.yanlisdefteri.app.ui.notebook.NotebookError
import com.yanlisdefteri.app.ui.notebook.NotebookLoading
import com.yanlisdefteri.core.model.Subject

private const val MAP_TAB = 0
private const val BOOKS_TAB = 1

@Composable
fun TopicsScreen(
    state: TopicsUiState,
    onOpenTopic: (String) -> Unit,
    onOpenBook: (bookName: String, testName: String?) -> Unit,
    onOpenRanking: () -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var tab by rememberSaveable { mutableIntStateOf(MAP_TAB) }
    var subject by rememberSaveable { mutableStateOf(Subject.MATH) }
    var expandedBooks by rememberSaveable { mutableStateOf(emptyList<String>()) }
    Column(modifier.fillMaxSize()) {
        TopHeader(stringResource(R.string.topics_title)) {
            if (tab == MAP_TAB) {
                AppIconButton(AppIcons.List, stringResource(R.string.topics_show_list), onOpenRanking)
            }
        }
        SegmentedControl(
            options = listOf(stringResource(R.string.topics_tab_map), stringResource(R.string.topics_tab_books)),
            selectedIndex = tab,
            onSelect = { tab = it },
            modifier = Modifier.padding(start = 20.dp, end = 20.dp, bottom = 12.dp),
        )
        when (state) {
            TopicsUiState.Loading -> {
                NotebookLoading()
            }

            TopicsUiState.Failed -> {
                NotebookError(onRetry)
            }

            is TopicsUiState.Content -> {
                if (tab == BOOKS_TAB) {
                    BooksTab(state.books, expandedBooks, { expandedBooks = expandedBooks + it }, onOpenBook)
                } else {
                    TopicMapTab(state, subject, { subject = it }, onOpenTopic)
                }
            }
        }
    }
}
