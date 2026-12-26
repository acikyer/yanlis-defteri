package com.yanlisdefteri.app.ui.edit

import androidx.compose.ui.graphics.ImageBitmap

enum class CropDialog { DISCARD, DELETE_QUESTIONS }

sealed interface CropUiState {
    data object Loading : CropUiState

    data object Missing : CropUiState

    data object Failed : CropUiState

    data class Ready(
        val photo: ImageBitmap,
        val original: List<CropFrame>,
        val draft: CropDraft,
        val dialog: CropDialog? = null,
        val saving: Boolean = false,
        val saveFailed: Boolean = false,
        val done: Boolean = false,
        val finished: Boolean = false,
        /** Sorular bu arada değiştiği için eski taslak atıldı. */
        val stale: Boolean = false,
    ) : CropUiState {
        val locked: Boolean get() = saving || finished

        // Açılışta eklenen varsayılan çerçeve kullanıcı değişikliği sayılmaz.
        val dirty: Boolean
            get() = !finished && draft.toFrames().toSet() != CropDraft.of(original, null).toFrames().toSet()

        /** Kaydedilince silinecek soru sayısı. */
        val removedQuestions: Int
            get() = (original.mapNotNull { it.questionId } - draft.frames.mapNotNull { it.questionId }.toSet()).size
    }
}

sealed interface CropEvent {
    /** Çerçeve işlemleri taslağı yeni taslağa çevirir. */
    data class Edit(
        val change: (CropDraft) -> CropDraft,
    ) : CropEvent

    data object Undo : CropEvent

    data object Split : CropEvent

    data object ConfirmDelete : CropEvent

    data object Close : CropEvent

    data object DismissDialog : CropEvent

    data object Discard : CropEvent

    data object Retry : CropEvent
}
