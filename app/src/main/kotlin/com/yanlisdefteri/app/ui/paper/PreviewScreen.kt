package com.yanlisdefteri.app.ui.paper

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.yanlisdefteri.app.R
import com.yanlisdefteri.app.paper.PdfPageRenderer
import com.yanlisdefteri.app.ui.components.TopHeader
import com.yanlisdefteri.app.ui.theme.AppTheme

private const val PANEL_SHARE = 0.6f

@Composable
fun PreviewScreen(
    state: PreviewState,
    renderer: PdfPageRenderer,
    actions: PreviewActions,
    modifier: Modifier = Modifier,
) {
    val pageCount = (state.content as? PreviewContent.Ready)?.pdf?.pageCount ?: 0
    val pager = rememberPagerState { pageCount }
    Column(modifier.fillMaxSize()) {
        TopHeader(stringResource(R.string.paper_preview_title), onBack = actions.onBack) {
            if (pageCount > 0) {
                Text(
                    text = stringResource(R.string.paper_page_of, pager.currentPage + 1, pageCount),
                    modifier = Modifier.padding(end = 10.dp),
                    style = AppTheme.typography.bodyMedium,
                    color = AppTheme.colors.muted,
                )
            }
        }
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
            if (maxWidth > maxHeight) {
                val panelWidth = maxWidth / 2
                Row {
                    PreviewArea(state, pager, renderer, actions, Modifier.weight(1f).fillMaxHeight())
                    PreviewPanel(state, actions, Modifier.width(panelWidth))
                }
            } else {
                val panelLimit = maxHeight * PANEL_SHARE
                Column {
                    PreviewArea(state, pager, renderer, actions, Modifier.weight(1f).fillMaxWidth())
                    PreviewPanel(state, actions, Modifier.heightIn(max = panelLimit))
                }
            }
        }
    }
}
