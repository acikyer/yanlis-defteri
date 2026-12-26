package com.yanlisdefteri.app.ui.settings

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.yanlisdefteri.app.settings.BackupError
import com.yanlisdefteri.app.settings.BackupGateway
import com.yanlisdefteri.app.settings.BackupResult
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.time.LocalDate

private const val STOP_TIMEOUT_MILLIS = 5_000L

enum class BackupOperation { CREATE, RESTORE }

sealed interface BackupUiState {
    data object Idle : BackupUiState

    data class ConfirmRestore(
        val source: Uri,
    ) : BackupUiState

    data class Running(
        val operation: BackupOperation,
        val progress: Float = 0f,
    ) : BackupUiState

    data class Succeeded(
        val operation: BackupOperation,
    ) : BackupUiState

    data class Failed(
        val operation: BackupOperation,
        val error: BackupError,
    ) : BackupUiState
}

class BackupViewModel(
    private val gateway: BackupGateway,
) : ViewModel() {
    val lastBackup: StateFlow<LocalDate?> =
        gateway.lastBackup.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), null)

    private val mutableState = MutableStateFlow<BackupUiState>(BackupUiState.Idle)
    val state: StateFlow<BackupUiState> = mutableState.asStateFlow()

    private var job: Job? = null

    private val busy: Boolean get() = mutableState.value is BackupUiState.Running

    fun create(target: Uri) {
        if (!busy) start(BackupOperation.CREATE) { gateway.create(target, it) }
    }

    fun askRestore(source: Uri) {
        if (!busy) mutableState.value = BackupUiState.ConfirmRestore(source)
    }

    fun confirmRestore() {
        val pending = mutableState.value as? BackupUiState.ConfirmRestore ?: return
        start(BackupOperation.RESTORE) { gateway.restore(pending.source, it) }
    }

    /** Yalnız yedek alma iptal edilebilir; geri yükleme yarıda kesilmez. */
    fun cancel() {
        val running = mutableState.value as? BackupUiState.Running ?: return
        if (running.operation != BackupOperation.CREATE) return
        job?.cancel()
        mutableState.value = BackupUiState.Idle
    }

    fun dismiss() {
        if (!busy) mutableState.value = BackupUiState.Idle
    }

    private fun start(
        operation: BackupOperation,
        work: suspend ((Float) -> Unit) -> BackupResult,
    ) {
        mutableState.value = BackupUiState.Running(operation)
        job =
            viewModelScope.launch {
                val own = coroutineContext
                val result =
                    work { progress ->
                        mutableState.update {
                            // İptal edilen işin geç kalan ilerlemesi yeni duruma yazılmaz.
                            if (own.isActive && it is BackupUiState.Running) it.copy(progress = progress) else it
                        }
                    }
                ensureActive()
                mutableState.value =
                    when (result) {
                        BackupResult.Success -> BackupUiState.Succeeded(operation)
                        is BackupResult.Failure -> BackupUiState.Failed(operation, result.error)
                    }
            }
    }
}
