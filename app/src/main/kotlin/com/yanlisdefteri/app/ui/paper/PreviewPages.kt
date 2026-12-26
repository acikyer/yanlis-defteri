package com.yanlisdefteri.app.ui.paper

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.yanlisdefteri.app.R
import com.yanlisdefteri.app.paper.PdfPageRenderer
import com.yanlisdefteri.app.ui.components.AppButton
import com.yanlisdefteri.app.ui.components.ButtonKind
import com.yanlisdefteri.app.ui.components.EmptyState
import com.yanlisdefteri.app.ui.icons.AppIcons
import com.yanlisdefteri.app.ui.theme.AppTheme

/** Başlığın altındaki alan: sayfalar ya da üretimin durumu. */
@Composable
internal fun PreviewArea(
    state: PreviewState,
    pager: PagerState,
    renderer: PdfPageRenderer,
    actions: PreviewActions,
    modifier: Modifier = Modifier,
) {
    Box(modifier.background(AppTheme.colors.tint), contentAlignment = Alignment.Center) {
        when (val content = state.content) {
            is PreviewContent.Ready -> {
                Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.End) {
                    GreyToggle(state.grey, actions.onToggleGrey)
                    key(content.generation) { Pages(content, pager, renderer, state.grey, Modifier.weight(1f)) }
                }
            }

            PreviewContent.Making -> {
                Making()
            }

            is PreviewContent.Failed -> {
                Failed(content.broken, actions.onRetry)
            }

            PreviewContent.Empty -> {
                EmptyState(
                    icon = AppIcons.Page,
                    title = stringResource(R.string.paper_nothing_title),
                    message = stringResource(R.string.paper_nothing_message),
                )
            }
        }
    }
}

@Composable
private fun Pages(
    content: PreviewContent.Ready,
    pager: PagerState,
    renderer: PdfPageRenderer,
    grey: Boolean,
    modifier: Modifier,
) {
    var zoomed by remember { mutableStateOf(false) }
    HorizontalPager(
        state = pager,
        modifier = modifier.fillMaxSize(),
        beyondViewportPageCount = 1,
        userScrollEnabled = !zoomed,
    ) { index ->
        val zoom = remember { ZoomState() }
        val current = pager.currentPage == index
        LaunchedEffect(current, zoom.zoomed) {
            if (current) zoomed = zoom.zoomed else zoom.reset()
        }
        val label = stringResource(R.string.paper_page_of, index + 1, content.pdf.pageCount)
        ZoomablePage(
            page = PageSpec(content.pdf.file, index, label, grey),
            renderer = renderer,
            zoom = zoom,
            modifier = Modifier.padding(start = 22.dp, end = 22.dp, top = 4.dp, bottom = 16.dp),
        )
    }
}

@Composable
private fun GreyToggle(
    grey: Boolean,
    onToggle: () -> Unit,
) {
    val colors = AppTheme.colors
    Box(
        modifier =
            Modifier
                .padding(top = 4.dp, end = 12.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(if (grey) colors.brand else colors.surface)
                .toggleable(value = grey, role = Role.Switch) { onToggle() }
                .heightIn(min = 44.dp)
                .padding(horizontal = 14.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = stringResource(R.string.paper_grey),
            style = AppTheme.typography.bodyMedium,
            color = if (grey) colors.onBrand else colors.ink,
        )
    }
}

@Composable
private fun Making() {
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        CircularProgressIndicator()
        Notice(stringResource(R.string.paper_making))
    }
}

@Composable
private fun Failed(
    broken: BrokenImage?,
    onRetry: () -> Unit,
) {
    val reason =
        when (broken) {
            null -> stringResource(R.string.paper_make_failed)
            BrokenImage.Logo -> stringResource(R.string.paper_broken_logo)
            is BrokenImage.Question -> stringResource(R.string.paper_broken_question, broken.number, broken.topic)
        }
    Column(
        modifier = Modifier.verticalScroll(rememberScrollState()).padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Notice(reason, error = true)
        AppButton(stringResource(R.string.paper_retry), onRetry, kind = ButtonKind.OUTLINED)
    }
}
