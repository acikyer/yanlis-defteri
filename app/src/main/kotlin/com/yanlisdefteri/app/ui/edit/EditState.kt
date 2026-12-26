package com.yanlisdefteri.app.ui.edit

enum class EditTool { ROTATE, SHADOW, SHARPNESS, PEN }

sealed interface EditUiState {
    data object Loading : EditUiState

    data object Missing : EditUiState

    data object Failed : EditUiState

    data class Ready(
        val source: EditSource,
        val settings: EditSettings,
        val tool: EditTool = EditTool.SHADOW,
        val preview: EditPreview? = null,
        val rendering: Boolean = false,
        val previewFailed: Boolean = false,
        val saving: Boolean = false,
        val saveFailed: Boolean = false,
        val confirmDiscard: Boolean = false,
        val done: Boolean = false,
        /** Kayıttan ya da Kırp'tan sonra, ekrana dönülene kadar. */
        val leaving: Boolean = false,
        val cropPhotoId: String? = null,
    ) : EditUiState {
        val locked: Boolean get() = saving || leaving

        val dirty: Boolean get() = settings != source.settings
    }
}

sealed interface EditEvent {
    data class SelectTool(
        val tool: EditTool,
    ) : EditEvent

    data class SetValue(
        val value: Float,
    ) : EditEvent

    data object CommitValue : EditEvent

    data class SetErasePen(
        val erase: Boolean,
    ) : EditEvent

    data object Rotate : EditEvent

    data object ShowOriginal : EditEvent

    data object RestoreAutomatic : EditEvent

    data object Retry : EditEvent

    data object Save : EditEvent

    data object Back : EditEvent

    data object DismissDiscard : EditEvent

    data object Discard : EditEvent

    data object Crop : EditEvent
}
