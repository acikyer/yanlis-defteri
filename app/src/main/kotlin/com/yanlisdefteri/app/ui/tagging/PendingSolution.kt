package com.yanlisdefteri.app.ui.tagging

import android.net.Uri
import androidx.lifecycle.SavedStateHandle
import com.yanlisdefteri.data.files.InsufficientSpaceException
import java.io.FileNotFoundException

internal const val SOLUTION_KEY = "tagging_solution"

internal const val SOLUTION_BEFORE_KEY = "tagging_solution_before"

private const val CAMERA = "camera:"
private const val GALLERY = "gallery:"

internal fun SolutionSource.encode(): String =
    when (this) {
        is SolutionSource.CameraFile -> CAMERA + path
        is SolutionSource.Gallery -> GALLERY + uri
    }

/** Eklenmeyi bekleyen fotoğraf; süreç ölse de kaybolmaz. */
internal fun SavedStateHandle.pendingSolution(): SolutionSource? {
    val stored = get<String>(SOLUTION_KEY).orEmpty()
    return when {
        stored.startsWith(CAMERA) -> SolutionSource.CameraFile(stored.removePrefix(CAMERA))
        stored.startsWith(GALLERY) -> SolutionSource.Gallery(Uri.parse(stored.removePrefix(GALLERY)))
        else -> null
    }
}

/** Yeni fotoğraf beklemeye alınırken öncekine ait eski çözüm bilgisi düşer. */
internal fun SavedStateHandle.holdSolution(key: String) {
    if (get<String>(SOLUTION_KEY) != key) remove<String>(SOLUTION_BEFORE_KEY)
    set(SOLUTION_KEY, key)
}

/** Ekleme başlamadan önceki çözüm bir kez okunur; yeniden denemede aynı değer kullanılır. */
internal suspend fun SavedStateHandle.solutionBefore(
    key: String,
    read: suspend () -> String?,
): String? {
    get<String>(SOLUTION_BEFORE_KEY)?.let { return it.ifEmpty { null } }
    val current = read()
    // Okuma sürerken daha yeni bir fotoğraf beklemeye alındıysa onun kaydına yazılmaz.
    if (get<String>(SOLUTION_KEY) == key) set(SOLUTION_BEFORE_KEY, current.orEmpty())
    return current
}

internal fun SolutionSource.failure(cause: Exception): TaggingError {
    val unreadable = cause is SecurityException || cause is FileNotFoundException
    return when {
        cause is MissingPhotoException -> TaggingError.PHOTO_MISSING
        cause is BrokenImageException -> TaggingError.BROKEN_PHOTO
        cause is InsufficientSpaceException -> TaggingError.NO_SPACE
        this is SolutionSource.Gallery && unreadable -> TaggingError.GALLERY
        else -> TaggingError.SOLUTION
    }
}
