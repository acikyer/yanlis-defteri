package com.yanlisdefteri.app.ui.report

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yanlisdefteri.app.R
import com.yanlisdefteri.app.report.summarySentence
import com.yanlisdefteri.app.report.weekRange
import com.yanlisdefteri.app.ui.components.AppButton
import com.yanlisdefteri.app.ui.components.AppIconButton
import com.yanlisdefteri.app.ui.components.BottomActionBar
import com.yanlisdefteri.app.ui.components.EmptyState
import com.yanlisdefteri.app.ui.components.TopHeader
import com.yanlisdefteri.app.ui.components.gridBackground
import com.yanlisdefteri.app.ui.icons.AppIcons
import com.yanlisdefteri.app.ui.theme.AppTheme

@Composable
fun ReportScreen(
    state: ReportUiState,
    actions: ReportActions,
    modifier: Modifier = Modifier,
) {
    val ready = state.content as? ReportContent.Ready
    Column(modifier.fillMaxSize()) {
        TopHeader(
            title = stringResource(R.string.report_title),
            subtitle = ready?.let { weekRange(it.report.weekStart, it.report.weekEnd) },
            onBack = actions.onBack,
        ) {
            if (ready != null) {
                AppIconButton(
                    AppIcons.Share,
                    stringResource(R.string.report_share),
                    actions.onShare,
                    enabled = !state.export.busy,
                )
            }
        }
        when (state.content) {
            ReportContent.Loading -> {
                LoadingMessage()
            }

            ReportContent.Failed -> {
                LoadFailed(actions.onRetry)
            }

            ReportContent.NotFound -> {
                NotFound()
            }

            is ReportContent.Ready -> {
                ReportBody(state.content, actions.onTopicClick, Modifier.weight(1f))
                ExportBar(state.export, actions.onMakePdf)
            }
        }
    }
}

@Composable
private fun NotFound() {
    ScrollingMessage {
        EmptyState(
            icon = AppIcons.Chart,
            title = stringResource(R.string.report_not_found_title),
            message = stringResource(R.string.report_not_found_message),
        )
    }
}

@Composable
private fun ReportBody(
    content: ReportContent.Ready,
    onTopicClick: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val report = content.report
    Column(
        modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(start = 20.dp, end = 20.dp, bottom = 20.dp),
    ) {
        Text(
            text = summarySentence(LocalResources.current, report, content.weeksAgo),
            style = AppTheme.typography.headlineMedium.copy(fontSize = 26.sp),
            color = AppTheme.colors.onHero,
            modifier =
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .gridBackground(AppTheme.colors.hero)
                    .padding(horizontal = 20.dp, vertical = 22.dp),
        )
        ReportComparisons(report, content.weeksAgo)
        WeakTopics(report.weakTopics, onTopicClick)
    }
}

@Composable
private fun ExportBar(
    export: ExportStatus,
    onMakePdf: () -> Unit,
) {
    BottomActionBar {
        val message = if (export.busy) R.string.report_working else export.message
        if (message != null) {
            Text(
                text = export.fileName?.let { stringResource(message, it) } ?: stringResource(message),
                style = AppTheme.typography.bodyMedium,
                color = AppTheme.colors.muted,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite },
            )
        }
        AppButton(
            text = stringResource(R.string.report_make_pdf),
            onClick = onMakePdf,
            modifier = Modifier.fillMaxWidth(),
            icon = AppIcons.Download,
            enabled = !export.busy,
        )
    }
}
