package com.yanlisdefteri.app.ui.results

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate

private const val STOP_TIMEOUT_MILLIS = 5_000L
private const val LOG_TAG = "Results"

/** Sarı satırın altında gösterilen, defterdeki ilk eşin bilgisi. */
data class DuplicateHint(
    val topicName: String?,
    val addedOn: LocalDate,
)

data class ResultsUiState(
    val loading: Boolean = true,
    val loadError: ResultsError? = null,
    val snapshot: ResultsSnapshot = ResultsSnapshot(),
    val duplicateHint: DuplicateHint? = null,
    val saving: Boolean = false,
    val saved: Boolean = false,
    val busyPhotoIds: Set<String> = emptySet(),
    val actionError: ResultsError? = null,
    val today: LocalDate = LocalDate.now(),
)

private data class Load(
    val snapshot: ResultsSnapshot? = null,
    val error: ResultsError? = null,
)

private data class Actions(
    val saving: Boolean = false,
    val saved: Boolean = false,
    val busyPhotoIds: Set<String> = emptySet(),
    val error: ResultsError? = null,
    val savedIds: Set<String> = emptySet(),
)

@OptIn(ExperimentalCoroutinesApi::class)
class ResultsViewModel(
    private val gateway: ResultsGateway,
    private val today: () -> LocalDate = LocalDate::now,
) : ViewModel() {
    private val actions = MutableStateFlow(Actions())
    private val attempt = MutableStateFlow(0)

    private var startedAttempt = -1

    private val load: StateFlow<Load> =
        attempt
            .flatMapLatest { number ->
                gateway
                    .observe()
                    .map { Load(snapshot = it) }
                    // Yeniden abonelikte liste silinip kaydırma başa dönmesin.
                    .onStart {
                        if (number != startedAttempt) {
                            startedAttempt = number
                            emit(Load())
                        }
                    }.catch { emit(Load(error = ResultsError.of(it))) }
            }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), Load())

    // Akış güncellenene kadar kaydedilmiş taslaklar sayılmaz.
    private val visible: Flow<Load> =
        combine(load, actions.map { it.savedIds }.distinctUntilChanged()) { current, savedIds ->
            val snapshot = current.snapshot
            current.copy(snapshot = snapshot?.copy(drafts = snapshot.drafts.filterNot { it.id in savedIds }))
        }

    private val hint: Flow<DuplicateHint?> =
        visible
            .map { current ->
                current.snapshot
                    ?.drafts
                    ?.firstOrNull { it.duplicateOf != null }
                    ?.id
            }.distinctUntilChanged()
            .flatMapLatest { id -> if (id == null) flowOf(null) else hintFor(id) }

    val state: StateFlow<ResultsUiState> =
        combine(visible, hint, actions) { current, duplicate, action ->
            ResultsUiState(
                loading = current.snapshot == null && current.error == null,
                loadError = current.error,
                snapshot = current.snapshot ?: ResultsSnapshot(),
                duplicateHint = duplicate,
                saving = action.saving,
                saved = action.saved,
                busyPhotoIds = action.busyPhotoIds,
                actionError = action.error,
                today = today(),
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), ResultsUiState(today = today()))

    fun retry() {
        attempt.update { it + 1 }
    }

    fun save(
        ids: List<String>,
        keepDuplicates: Boolean,
    ) {
        val current = actions.value
        val fresh = ids.filterNot { it in current.savedIds }
        if (fresh.isEmpty() || current.saving || current.saved) return
        actions.update { it.copy(saving = true, error = null) }
        perform(
            block = { gateway.saveAll(fresh, keepDuplicates) },
            onSuccess = { it.copy(saving = false, saved = true, savedIds = it.savedIds + fresh) },
            onFailure = { it.copy(saving = false) },
        )
    }

    fun consumeSaved() {
        actions.update { it.copy(saved = false) }
    }

    fun keepAnyway(photoId: String) = onPhoto(photoId) { gateway.keepAnyway(photoId) }

    fun retryPhoto(photoId: String) = onPhoto(photoId) { gateway.retryPhoto(photoId) }

    fun discardPhoto(photoId: String) = onPhoto(photoId) { gateway.discardPhoto(photoId) }

    private fun onPhoto(
        photoId: String,
        block: suspend () -> Unit,
    ) {
        if (photoId in actions.value.busyPhotoIds) return
        actions.update { it.copy(busyPhotoIds = it.busyPhotoIds + photoId, error = null) }
        val release = { action: Actions -> action.copy(busyPhotoIds = action.busyPhotoIds - photoId) }
        perform(block = block, onSuccess = release, onFailure = release)
    }

    private fun perform(
        block: suspend () -> Unit,
        onSuccess: (Actions) -> Actions,
        onFailure: (Actions) -> Actions,
    ) {
        viewModelScope.launch {
            try {
                block()
                actions.update(onSuccess)
            } catch (error: CancellationException) {
                throw error
            } catch (
                @Suppress("TooGenericExceptionCaught") error: Exception,
            ) {
                actions.update { onFailure(it).copy(error = ResultsError.of(error)) }
            }
        }
    }

    private fun hintFor(questionId: String): Flow<DuplicateHint?> =
        gateway
            .observeDuplicate(questionId)
            .map { pair -> pair?.let { DuplicateHint(it.topicName, it.existingAddedOn) } }
            .onStart { emit(null) }
            // Alt satır isteğe bağlıdır; okunamazsa uyarının kendisi yine görünür.
            .catch { error ->
                Log.w(LOG_TAG, "Aynı soru ipucu okunamadı: ${error.javaClass.simpleName}")
                emit(null)
            }

    companion object {
        fun factory(gateway: ResultsGateway): ViewModelProvider.Factory =
            viewModelFactory { initializer { ResultsViewModel(gateway) } }
    }
}
