package com.yanlisdefteri.app.ui.settings

import android.content.ActivityNotFoundException
import android.util.Log
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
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
import com.yanlisdefteri.app.SystemZoneClock
import com.yanlisdefteri.app.settings.BackupGateway
import com.yanlisdefteri.app.settings.ConnectionStore
import com.yanlisdefteri.app.settings.ConnectionTester
import com.yanlisdefteri.app.settings.ThemePreference
import com.yanlisdefteri.app.ui.navigation.PICK_BACKUP_KEY
import com.yanlisdefteri.app.ui.navigation.SettingsRoute
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import java.time.Clock
import java.time.LocalDate

private val RestoreTypes = arrayOf("application/zip", "application/x-zip-compressed", "application/octet-stream")

/** Uygulamada tek örnek olmalı: yazma sırası ve süren yedek işi bunda yaşar. */
class SettingsDependencies(
    val connectionStore: ConnectionStore,
    val connectionTester: ConnectionTester,
    val themePreference: ThemePreference,
    val backupGateway: BackupGateway,
    saveScope: CoroutineScope,
    val clock: Clock = SystemZoneClock(),
    val localHttpAllowed: Boolean = false,
) {
    internal val connectionWrites = WriteQueue(saveScope)
    internal val themeWrites = WriteQueue(saveScope)
    val backupController = BackupController(backupGateway, saveScope)
}

/** Başka ekranlara giden satırlar. */
class SettingsLinks(
    val onBack: () -> Unit,
    val onOpenGoal: () -> Unit,
    val onOpenReports: () -> Unit,
    val onOpenLayout: () -> Unit,
)

internal class BackupPick(
    val requested: Boolean,
    val onStarted: () -> Unit,
)

// İstek seçici açılmadan silinir; ekran yeniden kurulunca ikinci seçici açılmaz.
@Composable
private fun PickBackupOnce(
    pick: BackupPick,
    open: () -> Unit,
) {
    LaunchedEffect(pick.requested) {
        if (pick.requested) {
            pick.onStarted()
            open()
        }
    }
}

fun NavGraphBuilder.settingsScreen(
    dependencies: SettingsDependencies,
    links: SettingsLinks,
    subtitles: @Composable () -> SettingsSubtitles = { SettingsSubtitles() },
) {
    composable<SettingsRoute> { entry ->
        val pick by entry.savedStateHandle.getStateFlow(PICK_BACKUP_KEY, false).collectAsStateWithLifecycle()
        val request = BackupPick(pick) { entry.savedStateHandle[PICK_BACKUP_KEY] = false }
        SettingsDestination(dependencies, links, subtitles(), request)
    }
}

@Composable
internal fun SettingsDestination(
    dependencies: SettingsDependencies,
    links: SettingsLinks,
    subtitles: SettingsSubtitles = SettingsSubtitles(),
    pick: BackupPick = BackupPick(false) {},
) {
    val connection =
        viewModel<ConnectionViewModel>(
            factory =
                viewModelFactory {
                    initializer {
                        ConnectionViewModel(
                            dependencies.connectionStore,
                            dependencies.connectionTester,
                            dependencies.connectionWrites,
                            dependencies.localHttpAllowed,
                        )
                    }
                },
        )
    val appearance =
        viewModel<AppearanceViewModel>(
            factory =
                viewModelFactory {
                    initializer { AppearanceViewModel(dependencies.themePreference, dependencies.themeWrites) }
                },
        )
    val backup =
        viewModel<BackupViewModel>(
            factory =
                viewModelFactory {
                    initializer {
                        BackupViewModel(dependencies.backupController, dependencies.backupGateway.lastBackup)
                    }
                },
        )
    SettingsContent(connection, appearance, backup, dependencies.clock, links, subtitles, pick)
}

@Composable
private fun SettingsContent(
    connection: ConnectionViewModel,
    appearance: AppearanceViewModel,
    backup: BackupViewModel,
    clock: Clock,
    links: SettingsLinks,
    subtitles: SettingsSubtitles,
    pick: BackupPick,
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

    var fileAppMissing by rememberSaveable { mutableStateOf(false) }
    val create =
        rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
            if (uri != null) backup.create(uri)
        }
    val open =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri != null) backup.askRestore(uri)
        }
    val fileName = stringResource(R.string.backup_file_name, LocalDate.now(clock).toString())

    // Seçici açacak uygulama olmayan cihazda çökmek yerine söylenir.
    fun pickFile(launch: () -> Unit) {
        connection.flush()
        fileAppMissing =
            try {
                launch()
                false
            } catch (error: ActivityNotFoundException) {
                Log.w("Settings", "Dosya seçici açılamadı", error)
                true
            }
    }

    PickBackupOnce(pick) { pickFile { open.launch(RestoreTypes) } }

    SettingsScreen(
        state =
            SettingsUiState(
                connectionState,
                theme,
                themeSaveFailed,
                lastBackup,
                subtitles,
                today = LocalDate.now(clock),
                fileAppMissing = fileAppMissing,
            ),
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
                onBackup = { pickFile { create.launch(fileName) } },
                onRestore = { pickFile { open.launch(RestoreTypes) } },
                onReload = connection::reload,
            ),
    )
    BackupDialogs(backupState, backup::confirmRestore, backup::cancel, backup::dismiss)
}
