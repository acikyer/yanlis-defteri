package com.yanlisdefteri.app.ui.gallery

import android.net.Uri
import androidx.core.net.toUri
import androidx.lifecycle.SavedStateHandle

private const val SELECTION_KEY = "selection"
private const val PICKED_KEY = "picked"

/** Binder sınırı yüzünden seçim adres yerine sayı dizisi olarak saklanır. */
internal class SelectionStore(
    private val savedState: SavedStateHandle,
) {
    fun picked(): List<GalleryPhoto> =
        savedState
            .get<ArrayList<String>>(PICKED_KEY)
            .orEmpty()
            .mapIndexed { index, uri -> pickedPhoto(index, uri.toUri()) }

    fun selection(): List<Long> = savedState.get<LongArray>(SELECTION_KEY)?.toList().orEmpty()

    fun savePicked(picked: List<GalleryPhoto>) {
        savedState[PICKED_KEY] = ArrayList(picked.map { it.uri.toString() })
    }

    fun saveSelection(selection: List<Long>) {
        savedState[SELECTION_KEY] = selection.toLongArray()
    }
}

internal fun pickedPhoto(
    index: Int,
    uri: Uri,
): GalleryPhoto = GalleryPhoto(-(index + 1L), uri)
