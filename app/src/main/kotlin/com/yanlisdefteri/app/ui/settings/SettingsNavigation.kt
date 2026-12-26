package com.yanlisdefteri.app.ui.settings

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import com.yanlisdefteri.app.R
import com.yanlisdefteri.app.settings.BackupGateway
import com.yanlisdefteri.app.settings.ConnectionStore
import com.yanlisdefteri.app.settings.ConnectionTester
import com.yanlisdefteri.app.settings.ThemePreference
import com.yanlisdefteri.app.ui.navigation.SettingsRoute
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import java.time.Clock
import java.time.LocalDate

private val RestoreTypes = arrayOf("application/zip", "application/x-zip-compressed", "application/octet-stream")

class SettingsDependencies(
    val connectionStore: ConnectionStore,
    val connectionTester: ConnectionTester,
    val themePreference: ThemePreference,
    val backupGateway: BackupGateway,
    val saveScope: CoroutineScope,
    val clock: Clock = Clock.systemDefaultZone(),
)

/** Başka ekranlara giden satırlar. */
class SettingsLinks(
    val onBack: () -> Unit,
    val onOpenLayout: () -> Unit,
    val onOpenGoal: () -> Unit,
    val onOpenReports: () -> Unit,
)

fun NavGraphBuilder.settingsScreen(
    dependencies: SettingsDependencies,
    links: SettingsLinks,
    subtitles: @Composable () -> SettingsSubtitles = { SettingsSubtitles() },
) {
    composable<SettingsRoute> { SettingsDestination(dependencies, links, subtitles()) }
}

@Composable
internal fun SettingsDestination(
    dependencies: SettingsDependencies,
    links: SettingsLinks,
    subtitles: SettingsSubtitles = SettingsSubtitles(),
) {
    val connection =
        viewModel<ConnectionViewModel>(
            factory =
                viewModelFactory {
                    initializer {
                        ConnectionViewModel(
                            dependencies.connectionStore,
                            dependencies.connectionTester,
                            dependencies.saveScope,
                        )
                    }
                },
        )
    val appearance =
        viewModel<AppearanceViewModel>(
            factory =
                viewModelFactory {
                    initializer { AppearanceViewModel(dependencies.themePreference, dependencies.saveScope) }
                },
        )
    val backup =
        viewModel<BackupViewModel>(
            factory = viewModelFactory { initializer { BackupViewModel(dependencies.backupGateway) } },
        )
    SettingsContent(connection, appearance, backup, dependencies.clock, links, subtitles)
}

@Composable
private fun SettingsContent(
    connection: ConnectionViewModel,
    appearance: AppearanceViewModel,
    backup: BackupViewModel,
    clock: Clock,
    links: SettingsLinks,
    subtitles: SettingsSubtitles,
) {
    // Anında toplanmazsa metin alanında imleç geride kalır.
    val connectionState by connection.state.collectAsStateWithLifecycle(context = Dispatchers.Main.immediate)
    val theme by appearance.mode.collectAsStateWithLifecycle()
    val themeSaveFailed by appearance.saveFailed.collectAsStateWithLifecycle()
    val lastBackup by backup.lastBackup.collectAsStateWithLifecycle()
    val backupState by backup.state.collectAsStateWithLifecycle()

    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { connection.flush() }
    DisposableEffect(connection) { onDispose { connection.flush() } }
    // Geri yükleme depoyu değiştirir; eski alanlar üzerine yazılmasın.
    val restored = backupState == BackupUiState.Succeeded(BackupOperation.RESTORE)
    LaunchedEffect(restored) { if (restored) connection.reload() }

    val create =
        rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
            if (uri != null) backup.create(uri)
        }
    val open =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri != null) backup.askRestore(uri)
        }
    val fileName = stringResource(R.string.backup_file_name, LocalDate.now(clock).toString())

    SettingsScreen(
        state = SettingsUiState(connectionState, theme, themeSaveFailed, lastBackup, subtitles),
        actions =
            SettingsActions(
                onBack = links.onBack,
                onUrlChange = connection::onUrlChange,
                onKeyChange = connection::onKeyChange,
                onModelChange = connection::onModelChange,
                onTest = connection::test,
                onThemeSelect = appearance::select,
                onOpenLayout = links.onOpenLayout,
                onOpenGoal = links.onOpenGoal,
                onOpenReports = links.onOpenReports,
                onBackup = {
                    connection.flush()
                    create.launch(fileName)
                },
                onRestore = {
                    connection.flush()
                    open.launch(RestoreTypes)
                },
            ),
    )
    BackupDialogs(backupState, backup::confirmRestore, backup::cancel, backup::dismiss)
}
