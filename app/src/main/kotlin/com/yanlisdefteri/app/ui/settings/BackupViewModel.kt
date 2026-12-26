package com.yanlisdefteri.app.ui.settings

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import java.time.LocalDate

private const val STOP_TIMEOUT_MILLIS = 5_000L

/** Okunmadan "henüz yok" denmesin diye bilinmeyen ayrı tutulur. */
sealed interface LastBackup {
    data object Unknown : LastBackup

    /** [date] null ise hiç yedek alınmamıştır. */
    data class Known(
        val date: LocalDate?,
    ) : LastBackup
}

/** İşi [controller] yürütür; bu sınıf yalnız ekrana aktarır. */
class BackupViewModel(
    private val controller: BackupController,
    lastBackupDates: Flow<LocalDate?>,
) : ViewModel() {
    val lastBackup: StateFlow<LastBackup> =
        lastBackupDates
            .map<LocalDate?, LastBackup> { LastBackup.Known(it) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), LastBackup.Unknown)

    val state: StateFlow<BackupUiState> = controller.state

    fun create(target: Uri) = controller.create(target)

    fun askRestore(source: Uri) = controller.askRestore(source)

    fun confirmRestore() = controller.confirmRestore()

    fun cancel() = controller.cancel()

    fun dismiss() = controller.dismiss()
}
