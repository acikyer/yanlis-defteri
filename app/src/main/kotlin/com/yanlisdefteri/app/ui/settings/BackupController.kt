package com.yanlisdefteri.app.ui.settings

import android.net.Uri
import com.yanlisdefteri.app.settings.BackupError
import com.yanlisdefteri.app.settings.BackupGateway
import com.yanlisdefteri.app.settings.BackupResult
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

enum class BackupOperation { CREATE, RESTORE }

sealed interface BackupUiState {
    data object Idle : BackupUiState

    data class ConfirmRestore(
        val source: Uri,
    ) : BackupUiState

    data class Running(
        val operation: BackupOperation,
        /** null: toplam bilinmiyor. */
        val progress: Float? = 0f,
    ) : BackupUiState

    /** İptal edilen yedek alma, temizliği bitene kadar burada kalır. */
    data object Cancelling : BackupUiState

    data class Succeeded(
        val operation: BackupOperation,
        val missingFiles: Int = 0,
    ) : BackupUiState

    data class Failed(
        val operation: BackupOperation,
        val error: BackupError,
    ) : BackupUiState
}

/** Ekran kapansa da iş sürsün diye uygulama ömürlüdür; çağrılar ana iş parçacığından yapılır. */
class BackupController(
    private val gateway: BackupGateway,
    private val scope: CoroutineScope,
) {
    private val mutableState = MutableStateFlow<BackupUiState>(BackupUiState.Idle)
    val state: StateFlow<BackupUiState> = mutableState.asStateFlow()

    private var job: Job? = null

    private val busy: Boolean
        get() = mutableState.value.let { it is BackupUiState.Running || it == BackupUiState.Cancelling }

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
        mutableState.value = BackupUiState.Cancelling
        job?.run {
            invokeOnCompletion { mutableState.compareAndSet(BackupUiState.Cancelling, BackupUiState.Idle) }
            cancel()
        }
    }

    fun dismiss() {
        if (!busy) mutableState.value = BackupUiState.Idle
    }

    private fun start(
        operation: BackupOperation,
        work: suspend ((Float?) -> Unit) -> BackupResult,
    ) {
        // Geri yüklemede toplam boyut baştan bilinmez.
        val initial = if (operation == BackupOperation.CREATE) 0f else null
        mutableState.value = BackupUiState.Running(operation, initial)
        job =
            scope.launch {
                val own = coroutineContext
                val result =
                    work { progress ->
                        mutableState.update {
                            // İptal edilen işin geç kalan ilerlemesi yeni duruma yazılmaz.
                            if (own.isActive && it is BackupUiState.Running) it.copy(progress = progress) else it
                        }
                    }
                ensureActive()
                val finished =
                    when (result) {
                        is BackupResult.Success -> BackupUiState.Succeeded(operation, result.missingFiles)
                        is BackupResult.Failure -> BackupUiState.Failed(operation, result.error)
                    }
                // Bu arada iptal edildiyse sonuç yazılmaz.
                mutableState.update { if (it is BackupUiState.Running) finished else it }
            }
    }
}
