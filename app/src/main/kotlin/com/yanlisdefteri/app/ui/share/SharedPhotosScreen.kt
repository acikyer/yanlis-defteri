package com.yanlisdefteri.app.ui.share

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import com.yanlisdefteri.app.R
import com.yanlisdefteri.app.share.ablativeSuffix
import com.yanlisdefteri.app.ui.components.AppButton
import com.yanlisdefteri.app.ui.components.BottomActionBar
import com.yanlisdefteri.app.ui.components.Chip
import com.yanlisdefteri.app.ui.components.EmptyState
import com.yanlisdefteri.app.ui.components.TopHeader
import com.yanlisdefteri.app.ui.icons.AppIcons
import com.yanlisdefteri.app.ui.system.showLongToast
import com.yanlisdefteri.app.ui.theme.AppTheme
import com.yanlisdefteri.core.model.Subject

@Composable
fun SharedPhotosScreen(
    viewModel: SharedPhotosViewModel,
    onBack: () -> Unit,
    onImported: () -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val resources = LocalResources.current
    val owner = LocalLifecycleOwner.current
    LaunchedEffect(viewModel, owner) {
        owner.repeatOnLifecycle(Lifecycle.State.RESUMED) { viewModel.takeShared() }
    }
    val sayUnreadable: (Int) -> Unit = { count ->
        if (count > 0) showLongToast(context, resources.getString(R.string.share_some_unreadable, count))
    }
    LaunchedEffect(state.skippedUnreadable) {
        if (state.skippedUnreadable == 0) return@LaunchedEffect
        sayUnreadable(state.skippedUnreadable)
        viewModel.onSkippedShown()
    }
    LaunchedEffect(state.finished) {
        val summary = state.finished ?: return@LaunchedEffect
        sayUnreadable(summary.unreadableCount)
        viewModel.onImportHandled()
        onImported()
    }
    SharedPhotosContent(state, onBack, viewModel::onSubjectSelected, viewModel::onImport)
}

@Composable
fun SharedPhotosContent(
    state: SharedPhotosUiState,
    onBack: () -> Unit,
    onSubjectSelected: (Subject?) -> Unit,
    onImport: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier.fillMaxSize()) {
        if (state.uris.isEmpty()) {
            TopHeader(title = stringResource(R.string.share_header), onBack = onBack)
            EmptyState(
                icon = AppIcons.Picture,
                title = stringResource(R.string.share_empty_title),
                message = stringResource(R.string.share_empty_message),
                modifier = Modifier.padding(top = 48.dp),
            )
        } else {
            TopHeader(
                title = stringResource(R.string.share_title, state.uris.size),
                subtitle = sourceText(state.sourceName),
                onBack = onBack,
            )
            PhotosBody(state, onSubjectSelected, Modifier.weight(1f))
            ImportBar(state, onImport)
        }
    }
}

@Composable
private fun sourceText(sourceName: String?): String {
    val suffix = sourceName?.let(::ablativeSuffix)
    return if (sourceName == null || suffix == null) {
        stringResource(R.string.share_source_unknown)
    } else {
        stringResource(R.string.share_source, sourceName, suffix)
    }
}

@Composable
private fun PhotosBody(
    state: SharedPhotosUiState,
    onSubjectSelected: (Subject?) -> Unit,
    modifier: Modifier,
) {
    Column(modifier.verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 8.dp)) {
        PhotoFan(state.uris)
        Text(
            text = stringResource(R.string.share_subject_title),
            style = AppTheme.typography.titleMedium,
            color = AppTheme.colors.ink,
            modifier = Modifier.padding(top = 22.dp, bottom = 8.dp).semantics { heading() },
        )
        FlowRow(Modifier.fillMaxWidth().selectableGroup(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Chip(stringResource(R.string.share_subject_auto), state.subject == null, { onSubjectSelected(null) })
            Subject.entries.forEach { subject ->
                Chip(subject.shortName, state.subject == subject, { onSubjectSelected(subject) })
            }
        }
        Text(
            text = stringResource(R.string.share_hint),
            style = AppTheme.typography.bodyMedium,
            color = AppTheme.colors.muted,
            modifier = Modifier.padding(top = 14.dp, bottom = 12.dp),
        )
    }
}

@Composable
private fun ImportBar(
    state: SharedPhotosUiState,
    onImport: () -> Unit,
) {
    BottomActionBar {
        if (state.lostUnreadable > 0) {
            Text(
                text = stringResource(R.string.share_previous_unreadable, state.lostUnreadable),
                style = AppTheme.typography.bodyMedium,
                color = AppTheme.colors.danger,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            )
        }
        val error = state.error
        if (error != null) {
            val text =
                when (error) {
                    ImportError.ALL_UNREADABLE -> R.string.share_all_unreadable
                    ImportError.SAVE_FAILED -> R.string.share_save_failed
                }
            Text(
                text = stringResource(text),
                style = AppTheme.typography.bodyMedium,
                color = AppTheme.colors.danger,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            )
        }
        AppButton(
            text = stringResource(R.string.share_import, state.uris.size),
            onClick = onImport,
            modifier = Modifier.fillMaxWidth(),
            enabled = !state.importing && !state.imported,
        )
    }
}
