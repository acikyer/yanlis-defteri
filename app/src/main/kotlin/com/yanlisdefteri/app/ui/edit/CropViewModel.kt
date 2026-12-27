package com.yanlisdefteri.app.ui.edit

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

private const val DRAFT_KEY = "edit_crop_draft"

/** [questions]: taslak başlarken fotoğrafta olan sorular; değiştiyse taslak geçersizdir. */
@Serializable
private data class SavedDraft(
    val questions: Set<String>,
    val draft: CropDraft,
)

private fun questionsOf(frames: List<CropFrame>) = frames.mapNotNull { it.questionId }.toSet()

private fun SavedStateHandle.store(state: CropUiState.Ready) {
    this[DRAFT_KEY] = Json.encodeToString(SavedDraft(questionsOf(state.original), state.draft))
}

class CropViewModel(
    private val gateway: EditGateway,
    private val photoId: String,
    private val questionId: String?,
    private val saved: SavedStateHandle,
) : ViewModel() {
    private val mutableState = MutableStateFlow<CropUiState>(CropUiState.Loading)
    val state: StateFlow<CropUiState> = mutableState.asStateFlow()

    init {
        load()
    }

    fun onEvent(event: CropEvent) {
        when (event) {
            is CropEvent.Edit -> edit(event.change)
            CropEvent.Undo -> edit(CropDraft::undo)
            CropEvent.Split -> requestSplit()
            CropEvent.ConfirmDelete -> split()
            CropEvent.Close -> update { it.copy(dialog = if (it.dirty && !it.saving) CropDialog.DISCARD else null) }
            CropEvent.DismissDialog -> update { it.copy(dialog = null) }
            CropEvent.Discard -> discard()
            CropEvent.Retry -> load()
        }
    }

    /** Kesimden sonra ekrana dönülürse soruların yeni kimlikleri alınır. */
    fun onResume() {
        val current = mutableState.value as? CropUiState.Ready ?: return
        if (current.finished && !current.done) load()
    }

    fun consumeDone() = update { it.copy(done = false) }

    private fun load(stale: Boolean = false) {
        mutableState.value = CropUiState.Loading
        viewModelScope.launch {
            attempt { gateway.loadPhoto(photoId) }.fold(
                onSuccess = { source -> mutableState.value = source?.let { ready(it, stale) } ?: CropUiState.Missing },
                onFailure = { mutableState.value = CropUiState.Failed },
            )
        }
    }

    private fun ready(
        source: CropSource,
        stale: Boolean,
    ): CropUiState.Ready {
        val kept = saved.get<String>(DRAFT_KEY)?.let { Json.decodeFromString<SavedDraft>(it) }
        val draft = kept?.takeIf { it.questions == questionsOf(source.frames) }?.draft
        val outdated = kept != null && draft == null
        if (outdated) saved[DRAFT_KEY] = null
        return CropUiState.Ready(
            photo = source.photo,
            original = source.frames,
            draft = draft ?: CropDraft.of(source.frames, questionId),
            stale = stale || outdated,
        )
    }

    private fun edit(change: (CropDraft) -> CropDraft) {
        val current = (mutableState.value as? CropUiState.Ready)?.takeUnless { it.locked } ?: return
        val draft = change(current.draft)
        update { it.copy(draft = draft, saveFailed = false, stale = false) }
        // Sürüklerken her harekette yazılmaz; bırakınca yazılır.
        if (draft.dragOrigin == null) saved.store(current.copy(draft = draft))
    }

    private fun requestSplit() {
        val current = mutableState.value as? CropUiState.Ready ?: return
        if (current.removedQuestions > 0) update { it.copy(dialog = CropDialog.DELETE_QUESTIONS) } else split()
    }

    private fun split() {
        val current = (mutableState.value as? CropUiState.Ready)?.takeUnless { it.locked } ?: return
        update { it.copy(saving = true, saveFailed = false, stale = false, dialog = null) }
        // Kayıt sırasında süreç ölürse aynı taslak geri gelip soruları ikinci kez eklemesin.
        saved[DRAFT_KEY] = null
        viewModelScope.launch {
            attempt { gateway.split(photoId, current.draft.toFrames()) }.fold(
                onSuccess = { applied ->
                    if (applied) {
                        update { it.copy(saving = false, finished = true, done = true) }
                    } else {
                        load(stale = true)
                    }
                },
                onFailure = {
                    saved.store(current)
                    update { it.copy(saving = false, saveFailed = true) }
                },
            )
        }
    }

    private fun discard() {
        saved[DRAFT_KEY] = null
        update { it.copy(dialog = null) }
    }

    private fun update(transform: (CropUiState.Ready) -> CropUiState.Ready) {
        mutableState.update { if (it is CropUiState.Ready) transform(it) else it }
    }

    companion object {
        fun factory(
            gateway: EditGateway,
            photoId: String,
            questionId: String?,
        ): ViewModelProvider.Factory =
            viewModelFactory {
                initializer { CropViewModel(gateway, photoId, questionId, createSavedStateHandle()) }
            }
    }
}
