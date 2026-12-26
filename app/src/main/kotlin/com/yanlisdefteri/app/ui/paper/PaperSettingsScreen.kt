package com.yanlisdefteri.app.ui.paper

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.yanlisdefteri.app.R
import com.yanlisdefteri.app.paper.PaperSettings
import com.yanlisdefteri.app.ui.components.AppButton
import com.yanlisdefteri.app.ui.components.AppTextField
import com.yanlisdefteri.app.ui.components.BottomActionBar
import com.yanlisdefteri.app.ui.components.ButtonKind
import com.yanlisdefteri.app.ui.components.CheckboxRow
import com.yanlisdefteri.app.ui.components.Stepper
import com.yanlisdefteri.app.ui.components.TopHeader
import com.yanlisdefteri.app.ui.components.bottomLine
import com.yanlisdefteri.app.ui.icons.AppIcons
import com.yanlisdefteri.app.ui.theme.AppTheme

@Composable
fun PaperSettingsScreen(
    state: PaperSettingsState,
    actions: PaperSettingsActions,
    modifier: Modifier = Modifier,
) {
    Column(modifier.fillMaxSize()) {
        TopHeader(stringResource(R.string.paper_settings_title), onBack = actions.onBack)
        Column(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(start = 20.dp, end = 20.dp, bottom = 12.dp),
        ) {
            state.settings?.let { SettingsForm(state, it, actions) }
            if (state.loadFailed) ReadFailure(stringResource(R.string.paper_settings_unreadable), actions.onRetry)
        }
        BottomActionBar {
            if (state.saveFailed) Notice(stringResource(R.string.paper_save_failed), error = true)
            AppButton(
                text = stringResource(R.string.paper_save),
                onClick = actions.onSave,
                modifier = Modifier.fillMaxWidth(),
                icon = AppIcons.Check,
                enabled = state.settings != null && !state.saving && !state.importingLogo,
            )
        }
    }
}

@Composable
private fun SettingsForm(
    state: PaperSettingsState,
    settings: PaperSettings,
    actions: PaperSettingsActions,
) {
    val automatic = state.automaticTitle.ifEmpty { stringResource(R.string.paper_title_placeholder) }
    HeaderPreview(settings, state.title.ifBlank { automatic }, state.date)
    AppTextField(
        value = state.title,
        onValueChange = actions.onTitleChange,
        label = stringResource(R.string.paper_field_title),
        modifier = Modifier.padding(top = 12.dp),
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
        placeholder = automatic,
    )
    LogoRow(state, settings, actions)
    CheckboxRow(stringResource(R.string.paper_show_date), settings.showDate, { on ->
        actions.onChange { it.copy(showDate = on) }
    })
    CheckboxRow(stringResource(R.string.paper_show_name), settings.showName, { on ->
        actions.onChange { it.copy(showName = on) }
    })
    CheckboxRow(stringResource(R.string.paper_show_page_number), settings.showPageNumber, { on ->
        actions.onChange { it.copy(showPageNumber = on) }
    })
    CheckboxRow(stringResource(R.string.paper_show_source), settings.showSource, { on ->
        actions.onChange { it.copy(showSource = on) }
    })
    MillimetreRow(stringResource(R.string.paper_gap), settings.gapMm, PaperSettings.GAP_RANGE) { value ->
        actions.onChange { it.copy(gapMm = value) }
    }
    MillimetreRow(stringResource(R.string.paper_margin), settings.marginMm, PaperSettings.MARGIN_RANGE) { value ->
        actions.onChange { it.copy(marginMm = value) }
    }
}

@Composable
private fun LogoRow(
    state: PaperSettingsState,
    settings: PaperSettings,
    actions: PaperSettingsActions,
) {
    Column(
        Modifier
            .fillMaxWidth()
            .bottomLine(AppTheme.colors.line)
            .heightIn(min = 62.dp)
            .padding(vertical = 8.dp),
    ) {
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.paper_logo), color = AppTheme.colors.ink)
                Text(
                    stringResource(R.string.paper_logo_hint),
                    style = AppTheme.typography.bodyMedium,
                    color = AppTheme.colors.muted,
                )
            }
            if (settings.logo != null) {
                AppButton(stringResource(R.string.paper_logo_remove), actions.onRemoveLogo, kind = ButtonKind.OUTLINED)
            }
            AppButton(
                text = stringResource(R.string.paper_logo_change),
                onClick = actions.onPickLogo,
                kind = ButtonKind.TONAL,
                icon = AppIcons.Picture,
                enabled = !state.importingLogo,
            )
        }
        if (state.importingLogo) Notice(stringResource(R.string.paper_logo_importing))
        if (state.logoFailed) Notice(stringResource(R.string.paper_logo_failed), error = true)
    }
}

@Composable
private fun MillimetreRow(
    label: String,
    value: Int,
    range: IntRange,
    onChange: (Int) -> Unit,
) {
    // İki sayaçtaki "Azalt" ve "Artır" düğmeleri ekran okuyucuda grup adıyla ayrılır.
    FlowRow(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(top = 10.dp)
                .semantics {
                    isTraversalGroup = true
                    contentDescription = label
                },
        horizontalArrangement = Arrangement.SpaceBetween,
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, Modifier.padding(end = 8.dp), color = AppTheme.colors.ink)
        Stepper(value, onChange, range, valueText = stringResource(R.string.paper_millimetres, value))
    }
}
