package com.yanlisdefteri.app.ui.paper

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.yanlisdefteri.app.R
import com.yanlisdefteri.app.ui.components.AppButton
import com.yanlisdefteri.app.ui.components.AppIconButton
import com.yanlisdefteri.app.ui.components.BottomActionBar
import com.yanlisdefteri.app.ui.components.ButtonKind
import com.yanlisdefteri.app.ui.components.CheckboxRow
import com.yanlisdefteri.app.ui.components.EmptyState
import com.yanlisdefteri.app.ui.components.TopHeader
import com.yanlisdefteri.app.ui.icons.AppIcons
import com.yanlisdefteri.app.ui.theme.AppTheme
import com.yanlisdefteri.core.sheet.SheetLayout

@Composable
fun A4Screen(
    state: A4State,
    actions: A4Actions,
    modifier: Modifier = Modifier,
) {
    val scroll = rememberScrollState()
    val reorder = rememberReorderState(scroll)
    reorder.edgeSize = with(LocalDensity.current) { 56.dp.toPx() }
    Column(modifier.fillMaxSize()) {
        TopHeader(
            title = stringResource(R.string.paper_title),
            subtitle = stringResource(R.string.paper_selected_count, state.items.size),
        ) {
            AppIconButton(AppIcons.Settings, stringResource(R.string.paper_open_settings), actions.onOpenSettings)
        }
        Column(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .onGloballyPositioned { reorder.viewport = it.boundsInWindow() }
                .verticalScroll(scroll)
                .padding(horizontal = 20.dp, vertical = 4.dp),
        ) {
            SectionTitle(stringResource(R.string.paper_layout), Modifier.padding(bottom = 10.dp))
            TemplateCards(state.layout, actions.onSelectLayout)
            OrderHeader(actions.onAddQuestions)
            OrderContent(state, reorder, actions)
            CheckboxRow(
                title = stringResource(R.string.paper_add_qr),
                checked = state.showQrCode,
                onCheckedChange = actions.onQrCodeChange,
            )
            if (state.saveFailed) {
                Notice(stringResource(R.string.paper_save_failed), Modifier.padding(vertical = 8.dp), error = true)
            }
        }
        BottomActionBar {
            AppButton(
                text = stringResource(R.string.paper_preview_action),
                onClick = actions.onPreview,
                modifier = Modifier.fillMaxWidth(),
                enabled = !state.loading && !state.settingsUnreadable && state.items.isNotEmpty(),
            )
        }
    }
}

@Composable
private fun SectionTitle(
    text: String,
    modifier: Modifier = Modifier,
) {
    Text(
        text = text,
        modifier = modifier.semantics { heading() },
        style = AppTheme.typography.titleLarge,
        color = AppTheme.colors.ink,
    )
}

@Composable
private fun OrderHeader(onAddQuestions: () -> Unit) {
    FlowRow(
        modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        SectionTitle(stringResource(R.string.paper_order))
        TextButton(onClick = onAddQuestions) {
            Icon(AppIcons.Plus, contentDescription = null, modifier = Modifier.padding(end = 6.dp).size(20.dp))
            Text(stringResource(R.string.paper_add_question), style = AppTheme.typography.titleSmall)
        }
    }
}

@Composable
private fun OrderContent(
    state: A4State,
    reorder: ReorderState,
    actions: A4Actions,
) {
    state.items.forEachIndexed { index, item ->
        key(item.id) { OrderRow(item, RowPosition(index, state.items.size), reorder, actions) }
    }
    when {
        state.loadFailed -> {
            ReadFailure(stringResource(R.string.paper_load_failed), actions.onRetry)
        }

        state.settingsUnreadable -> {
            ReadFailure(stringResource(R.string.paper_settings_unreadable), actions.onRetry)
        }

        state.loading -> {
            val loading = stringResource(R.string.paper_loading)
            CircularProgressIndicator(Modifier.padding(16.dp).semantics { contentDescription = loading })
        }

        state.items.isEmpty() -> {
            EmptyState(
                icon = AppIcons.Page,
                title = stringResource(R.string.paper_empty_title),
                message = stringResource(R.string.paper_empty_message),
                modifier = Modifier.padding(vertical = 20.dp),
            )
        }
    }
}
