package com.yanlisdefteri.app.ui.tagging

import android.net.Uri
import androidx.lifecycle.SavedStateHandle
import java.io.FileNotFoundException

internal const val SOLUTION_KEY = "tagging_solution"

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

internal fun SolutionSource.failure(cause: Exception): TaggingError {
    val unreadable = cause is SecurityException || cause is FileNotFoundException
    return if (this is SolutionSource.Gallery && unreadable) TaggingError.GALLERY else TaggingError.SOLUTION
}
