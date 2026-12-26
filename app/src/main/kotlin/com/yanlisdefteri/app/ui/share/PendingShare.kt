package com.yanlisdefteri.app.ui.share

import android.net.Uri
import androidx.lifecycle.SavedStateHandle
import com.yanlisdefteri.core.model.Subject
import java.util.UUID

private const val KEY_URIS = "share.uris"
private const val KEY_SOURCE = "share.source"
private const val KEY_SUBJECT = "share.subject"
private const val KEY_REQUEST = "share.request"
private const val KEY_ERROR = "share.error"

/** Henüz içe aktarılmamış paylaşımı süreç ölümüne karşı saklar. */
internal class PendingShare(
    private val handle: SavedStateHandle,
) {
    /** Geri yüklenen paylaşım yeniden aktarılırsa fotoğraflar ikinci kez eklenmesin. */
    val requestKey: String? get() = handle[KEY_REQUEST]

    fun restore() =
        SharedPhotosUiState(
            uris = handle.get<ArrayList<Uri>>(KEY_URIS).orEmpty(),
            sourceName = handle[KEY_SOURCE],
            subject = handle.get<String>(KEY_SUBJECT)?.let(Subject::valueOf),
            error = handle.get<String>(KEY_ERROR)?.let(ImportError::valueOf),
        )

    fun save(state: SharedPhotosUiState) {
        handle[KEY_URIS] = ArrayList(state.uris)
        handle[KEY_SOURCE] = state.sourceName
        handle[KEY_REQUEST] = UUID.randomUUID().toString()
        saveSubject(state.subject)
        saveError(state.error)
    }

    fun saveSubject(subject: Subject?) {
        handle[KEY_SUBJECT] = subject?.name
    }

    // Süreç ölse de yeni paylaşım eski fotoğraflara ne olacağını bilsin.
    fun saveError(error: ImportError?) {
        handle[KEY_ERROR] = error?.name
    }

    fun clear() {
        listOf(KEY_URIS, KEY_SOURCE, KEY_SUBJECT, KEY_REQUEST, KEY_ERROR).forEach { handle.remove<Any>(it) }
    }
}
