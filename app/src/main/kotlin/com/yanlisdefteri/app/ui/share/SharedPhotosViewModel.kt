package com.yanlisdefteri.app.ui.share

import android.net.Uri
import android.util.Log
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import com.yanlisdefteri.app.capture.IntakeSummary
import com.yanlisdefteri.app.capture.PhotoIntake
import com.yanlisdefteri.app.share.SharedContent
import com.yanlisdefteri.app.share.SharedInbox
import com.yanlisdefteri.core.model.Subject
import com.yanlisdefteri.data.db.PhotoSource
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class ImportError { ALL_UNREADABLE, SAVE_FAILED }

data class SharedPhotosUiState(
    val uris: List<Uri> = emptyList(),
    val sourceName: String? = null,
    val subject: Subject? = null,
    val importing: Boolean = false,
    /** Ekrandaki fotoğraflar eklendi; ekran kapanana kadar ikinci dokunuş yeni kayıt açmasın. */
    val imported: Boolean = false,
    val error: ImportError? = null,
    /** Yeni paylaşım gelince bırakılan, okunamayan eski fotoğraf sayısı. */
    val lostUnreadable: Int = 0,
    /** Ekran kapanmadan söylenecek, okunamayan fotoğraf sayısı; [SharedPhotosViewModel.onSkippedShown] sıfırlar. */
    val skippedUnreadable: Int = 0,
    /** İçe aktarma bitince dolar; ekran bir kez işleyip [SharedPhotosViewModel.onImportHandled] çağırır. */
    val finished: IntakeSummary? = null,
)

class SharedPhotosViewModel(
    private val inbox: SharedInbox,
    private val intake: PhotoIntake,
    private val appScope: CoroutineScope,
    savedState: SavedStateHandle,
) : ViewModel() {
    private val pending = PendingShare(savedState)
    private val mutableState = MutableStateFlow(pending.restore())
    val state: StateFlow<SharedPhotosUiState> = mutableState.asStateFlow()

    /** Yalnız ekran görünürken çağrılır; altta kalan ekran yeni paylaşımı tüketmesin. */
    suspend fun takeShared() {
        val busy = mutableState.map { it.importing }.distinctUntilChanged()
        combine(inbox.content, busy) { content, importing -> content.takeUnless { importing } }
            .collect { content -> if (content is SharedContent.Images) show(content) }
    }

    fun onSubjectSelected(subject: Subject?) {
        if (mutableState.value.importing || mutableState.value.imported) return
        pending.saveSubject(subject)
        mutableState.update { it.copy(subject = subject) }
    }

    fun onImport() {
        val current = mutableState.value
        if (current.importing || current.imported || current.uris.isEmpty()) return
        pending.saveError(null)
        mutableState.value = current.copy(importing = true, error = null, lostUnreadable = 0)
        // Ekran kapansa da kopyalama yarıda kalmasın diye uygulama kapsamı kullanılır.
        appScope.launch { import(current.uris, current.subject) }
    }

    fun onImportHandled() {
        mutableState.update { it.copy(finished = null) }
    }

    fun onSkippedShown() {
        mutableState.update { it.copy(skippedUnreadable = 0) }
    }

    private fun show(content: SharedContent.Images) {
        val next = merged(mutableState.value, content)
        pending.save(next)
        mutableState.value = next
        inbox.consume(content)
    }

    // Eklenemeyen fotoğraflar yeni paylaşımla kaybolmaz; hiç okunamayanlar ise yeniden denenemez.
    private fun merged(
        current: SharedPhotosUiState,
        content: SharedContent.Images,
    ): SharedPhotosUiState {
        val fresh =
            SharedPhotosUiState(
                uris = content.uris,
                sourceName = content.sourceName,
                skippedUnreadable = current.skippedUnreadable,
            )
        return when (current.error) {
            null -> {
                fresh
            }

            ImportError.ALL_UNREADABLE -> {
                fresh.copy(subject = current.subject, lostUnreadable = current.uris.size)
            }

            ImportError.SAVE_FAILED -> {
                current.copy(
                    uris = (current.uris + content.uris).distinct(),
                    sourceName = current.sourceName.takeIf { it == content.sourceName },
                )
            }
        }
    }

    @Suppress("TooGenericExceptionCaught") // Veritabanı ve depolama hataları her türden gelebilir; uygulama düşmemeli.
    private suspend fun import(
        uris: List<Uri>,
        subject: Subject?,
    ) {
        try {
            onImportResult(intake.add(uris, PhotoSource.SHARE, subject, requestKey = pending.requestKey))
        } catch (_: SecurityException) {
            fail(ImportError.ALL_UNREADABLE)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w("SharedPhotosViewModel", "Fotoğraflar kaydedilemedi: ${e.javaClass.simpleName}")
            fail(ImportError.SAVE_FAILED)
        }
    }

    private fun onImportResult(summary: IntakeSummary) {
        if (summary.photoIds.isEmpty()) {
            fail(ImportError.ALL_UNREADABLE)
            return
        }
        // Güncellemeden önce silinir; hemen ardından alınan yeni paylaşımın kaydı silinmesin.
        pending.clear()
        // Bu arada yeni paylaşım geldiyse ekran kapanmaz, yenisi gösterilir.
        val superseded = inbox.content.value is SharedContent.Images
        mutableState.update {
            it.copy(
                importing = false,
                imported = true,
                finished = summary.takeUnless { superseded },
                skippedUnreadable = if (superseded) summary.unreadableCount else 0,
            )
        }
    }

    private fun fail(error: ImportError) {
        pending.saveError(error)
        mutableState.update { it.copy(importing = false, error = error) }
    }
}
