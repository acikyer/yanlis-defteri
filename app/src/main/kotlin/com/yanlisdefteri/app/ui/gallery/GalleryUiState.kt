package com.yanlisdefteri.app.ui.gallery

import android.net.Uri

enum class GalleryAccess { FULL, PARTIAL, NONE }

enum class GalleryFailure { ALL_UNREADABLE, NOT_SAVED }

/** [key] MediaStore kimliğidir; sistem galerisinden gelenlerde negatiftir. */
data class GalleryPhoto(
    val key: Long,
    val uri: Uri,
)

data class GalleryUiState(
    val access: GalleryAccess? = null,
    val loading: Boolean = false,
    val loadFailed: Boolean = false,
    val photos: List<GalleryPhoto> = emptyList(),
    val picked: List<GalleryPhoto> = emptyList(),
    val selection: List<Long> = emptyList(),
    val measured: Map<Long, Boolean> = emptyMap(),
    val importing: Boolean = false,
    val failure: GalleryFailure? = null,
    /** Ekleme bitince okunamayan fotoğraf sayısıyla dolar. */
    val finishedUnreadable: Int? = null,
) {
    val items: List<GalleryPhoto> by lazy { if (picked.isEmpty()) photos else picked + photos }
    val numbers: Map<Long, Int> by lazy { selection.withIndex().associate { it.value to it.index + 1 } }
    val measuring: Boolean by lazy { selection.any { it !in measured } }
    val blurryCount: Int by lazy { selection.count { measured[it] == true } }
}
