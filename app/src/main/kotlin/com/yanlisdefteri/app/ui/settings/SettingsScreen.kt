package com.yanlisdefteri.app.ui.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.yanlisdefteri.app.R
import com.yanlisdefteri.app.settings.ThemeMode
import com.yanlisdefteri.app.ui.components.SegmentedControl
import com.yanlisdefteri.app.ui.components.SettingRow
import com.yanlisdefteri.app.ui.components.TopHeader
import com.yanlisdefteri.app.ui.components.topLine
import com.yanlisdefteri.app.ui.icons.AppIcons
import com.yanlisdefteri.app.ui.theme.AppTheme
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/** A4 düzeni, tekrar hedefi ve karne satırlarının alt yazıları o ekranlardan gelir. */
data class SettingsSubtitles(
    val layout: String? = null,
    val goal: String? = null,
    val reports: String? = null,
)

data class SettingsUiState(
    val connection: ConnectionUiState,
    val theme: ThemeMode = ThemeMode.SYSTEM,
    val themeSaveFailed: Boolean = false,
    val lastBackup: LocalDate? = null,
    val subtitles: SettingsSubtitles = SettingsSubtitles(),
)

data class SettingsActions(
    val onBack: () -> Unit,
    val onUrlChange: (String) -> Unit,
    val onKeyChange: (String) -> Unit,
    val onModelChange: (String) -> Unit,
    val onTest: () -> Unit,
    val onThemeSelect: (ThemeMode) -> Unit,
    val onOpenLayout: () -> Unit,
    val onOpenGoal: () -> Unit,
    val onOpenReports: () -> Unit,
    val onBackup: () -> Unit,
    val onRestore: () -> Unit,
)

@Composable
fun SettingsScreen(
    state: SettingsUiState,
    actions: SettingsActions,
    modifier: Modifier = Modifier,
) {
    Column(modifier.fillMaxSize().imePadding()) {
        TopHeader(stringResource(R.string.settings_title), onBack = actions.onBack)
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
            SectionTitle(stringResource(R.string.settings_ai_title))
            ConnectionSection(state.connection, actions)
            AppearanceSection(state, actions.onThemeSelect)
            SettingRows(state, actions)
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text,
        Modifier.padding(top = 4.dp).semantics { heading() },
        style = AppTheme.typography.titleLarge,
        color = AppTheme.colors.ink,
    )
}

@Composable
private fun AppearanceSection(
    state: SettingsUiState,
    onSelect: (ThemeMode) -> Unit,
) {
    Column(Modifier.padding(bottom = 16.dp)) {
        SectionTitle(stringResource(R.string.settings_appearance))
        SegmentedControl(
            options =
                listOf(
                    stringResource(R.string.settings_theme_system),
                    stringResource(R.string.settings_theme_light),
                    stringResource(R.string.settings_theme_dark),
                ),
            selectedIndex = state.theme.ordinal,
            onSelect = { onSelect(ThemeMode.entries[it]) },
            modifier = Modifier.padding(top = 10.dp),
        )
        if (state.themeSaveFailed) {
            Text(
                stringResource(R.string.settings_theme_save_failed),
                Modifier.padding(top = 6.dp).semantics { liveRegion = LiveRegionMode.Polite },
                style = AppTheme.typography.bodyMedium,
                color = AppTheme.colors.danger,
            )
        }
    }
}

@Composable
private fun SettingRows(
    state: SettingsUiState,
    actions: SettingsActions,
) {
    val backupText =
        state.lastBackup?.let { stringResource(R.string.backup_last, formatDay(it)) }
            ?: stringResource(R.string.backup_never)
    Column(Modifier.fillMaxWidth().topLine(AppTheme.colors.line).padding(bottom = 16.dp)) {
        SettingRow(
            AppIcons.Page,
            stringResource(R.string.settings_row_layout),
            actions.onOpenLayout,
            subtitle = state.subtitles.layout,
        )
        SettingRow(
            AppIcons.Cards,
            stringResource(R.string.settings_row_goal),
            actions.onOpenGoal,
            subtitle = state.subtitles.goal,
        )
        SettingRow(
            AppIcons.Chart,
            stringResource(R.string.settings_row_reports),
            actions.onOpenReports,
            subtitle = state.subtitles.reports,
        )
        SettingRow(AppIcons.Download, stringResource(R.string.settings_row_backup), actions.onBackup, subtitle = backupText)
        SettingRow(
            AppIcons.Undo,
            stringResource(R.string.settings_row_restore),
            actions.onRestore,
            subtitle = stringResource(R.string.backup_choose_file),
        )
    }
}

private fun formatDay(date: LocalDate): String =
    date.format(DateTimeFormatter.ofPattern("d MMMM", Locale.forLanguageTag("tr-TR")))
