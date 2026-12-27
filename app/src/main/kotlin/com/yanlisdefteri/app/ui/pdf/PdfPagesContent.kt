package com.yanlisdefteri.app.ui.pdf

import android.graphics.Bitmap
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.yanlisdefteri.app.R
import com.yanlisdefteri.app.pdf.PdfProblem
import com.yanlisdefteri.app.ui.components.AppButton
import com.yanlisdefteri.app.ui.components.BottomActionBar
import com.yanlisdefteri.app.ui.components.EmptyState
import com.yanlisdefteri.app.ui.components.ProgressBar
import com.yanlisdefteri.app.ui.components.TopHeader
import com.yanlisdefteri.app.ui.components.WideGridCells
import com.yanlisdefteri.app.ui.icons.AppIcons
import com.yanlisdefteri.app.ui.theme.AppTheme

private const val COLUMNS = 2

// Yaygın yatay telefonlarda hücre dikeydekinden küçük çıkmasın; 640 dp genişlikte 193 dp eder.
private val WIDE_CELL = 230.dp

@Composable
fun PdfPagesContent(
    state: PdfPagesUiState,
    loadPreview: suspend (Int, Int) -> Bitmap?,
    onBack: () -> Unit,
    onPickAnother: () -> Unit,
    onToggle: (Int) -> Unit,
    onSubmit: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier.fillMaxSize()) {
        val ready = !state.loading && state.problem == null
        TopHeader(
            title = stringResource(R.string.pdf_title),
            subtitle = if (ready) stringResource(R.string.pdf_subtitle, state.name, state.pageCount) else null,
            onBack = onBack,
        )
        when {
            state.loading -> {
                Loading()
            }

            state.problem != null -> {
                Problem(state.problem, onPickAnother)
            }

            else -> {
                Pages(state, loadPreview, onToggle)
                SubmitBar(state, onSubmit)
            }
        }
    }
}

@Composable
private fun ColumnScope.Loading() {
    Column(
        Modifier.weight(1f).fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
    ) {
        CircularProgressIndicator()
        Text(stringResource(R.string.pdf_loading), color = AppTheme.colors.muted)
    }
}

@Composable
private fun ColumnScope.Problem(
    problem: PdfProblem,
    onPickAnother: () -> Unit,
) {
    val message =
        when (problem) {
            PdfProblem.ENCRYPTED -> R.string.pdf_error_encrypted
            PdfProblem.CORRUPT -> R.string.pdf_error_corrupt
            PdfProblem.EMPTY -> R.string.pdf_error_empty
            PdfProblem.MISSING -> R.string.pdf_error_missing
        }
    Box(Modifier.weight(1f).verticalScroll(rememberScrollState()), contentAlignment = Alignment.Center) {
        EmptyState(
            icon = AppIcons.Page,
            title = stringResource(R.string.pdf_error_title),
            message = stringResource(message),
            modifier = Modifier.padding(vertical = 32.dp),
        ) {
            AppButton(stringResource(R.string.pdf_pick_another), onPickAnother, Modifier.fillMaxWidth())
        }
    }
}

@Composable
private fun ColumnScope.Pages(
    state: PdfPagesUiState,
    loadPreview: suspend (Int, Int) -> Bitmap?,
    onToggle: (Int) -> Unit,
) {
    LazyVerticalGrid(
        columns = WideGridCells(COLUMNS, WIDE_CELL),
        modifier = Modifier.weight(1f).fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item(key = "instruction", span = { GridItemSpan(maxLineSpan) }) {
            Text(stringResource(R.string.pdf_instruction), color = AppTheme.colors.ink)
        }
        items(state.pageCount, key = { it }) { page ->
            PdfPageCell(
                page = page,
                selected = page in state.selected,
                enabled = state.import == PdfImport.Idle,
                loadPreview = loadPreview,
                onToggle = { onToggle(page) },
            )
        }
    }
}

@Composable
private fun SubmitBar(
    state: PdfPagesUiState,
    onSubmit: () -> Unit,
) {
    BottomActionBar {
        state.failure?.let { failure ->
            val message =
                when (failure) {
                    PdfFailure.NOT_PREPARED -> R.string.pdf_export_failed
                    PdfFailure.ALL_UNREADABLE -> R.string.pdf_all_unreadable
                }
            Text(stringResource(message), color = AppTheme.colors.danger)
        }
        ImportProgress(state.import)
        AppButton(
            text = stringResource(R.string.pdf_submit, state.selected.size),
            onClick = onSubmit,
            modifier = Modifier.fillMaxWidth(),
            icon = AppIcons.Crop,
            enabled = state.selected.isNotEmpty() && state.import == PdfImport.Idle,
        )
    }
}

@Composable
private fun ImportProgress(import: PdfImport) {
    val announce = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
    when (import) {
        is PdfImport.Preparing -> {
            Text(stringResource(R.string.pdf_preparing, import.current, import.total), announce, AppTheme.colors.ink)
            ProgressBar((import.current - 1).toFloat() / import.total)
        }

        PdfImport.Adding -> {
            Text(stringResource(R.string.pdf_adding), announce, AppTheme.colors.ink)
            LinearProgressIndicator(Modifier.fillMaxWidth())
        }

        PdfImport.Idle, is PdfImport.Finished -> {
            Unit
        }
    }
}
