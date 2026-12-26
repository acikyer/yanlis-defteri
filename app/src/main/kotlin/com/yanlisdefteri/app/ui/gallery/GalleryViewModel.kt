package com.yanlisdefteri.app.ui.gallery

import android.graphics.Bitmap
import android.net.Uri
import android.util.Log
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.yanlisdefteri.app.capture.PhotoIntake
import com.yanlisdefteri.app.gallery.MediaGallery
import com.yanlisdefteri.app.gallery.SharpnessCheck
import com.yanlisdefteri.data.db.PhotoSource
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.IOException

class GalleryViewModel(
    savedState: SavedStateHandle,
    private val gallery: MediaGallery,
    sharpness: SharpnessCheck,
    private val intake: PhotoIntake,
    private val appScope: CoroutineScope,
) : ViewModel() {
    private val store = SelectionStore(savedState)
    private val mutableState = MutableStateFlow(GalleryUiState(picked = store.picked(), selection = store.selection()))
    val state: StateFlow<GalleryUiState> = mutableState.asStateFlow()

    val thumbnail: suspend (Uri, Int) -> Bitmap? = gallery::thumbnail

    private val measurements =
        BlurMeasurements(viewModelScope, sharpness) { key, blurry ->
            mutableState.update { it.copy(measured = it.measured + (key to blurry)) }
        }
    private var loadJob: Job? = null

    init {
        viewModelScope.launch { gallery.changes().collect { reload() } }
        measurements.sync(state.value.selection, emptySet(), ::uriOf)
    }

    fun onAccessChanged(access: GalleryAccess) {
        mutableState.update { it.copy(access = access) }
        if (access != GalleryAccess.NONE) {
            reload()
            return
        }
        loadJob?.cancel()
        mutableState.update { it.copy(photos = emptyList(), loading = false, loadFailed = false) }
        select(state.value.selection.filter { it < 0 })
    }

    fun reload() {
        val access = state.value.access
        if (access == null || access == GalleryAccess.NONE) return
        loadJob?.cancel()
        mutableState.update { it.copy(loading = it.photos.isEmpty(), loadFailed = false) }
        loadJob =
            viewModelScope.launch {
                try {
                    show(gallery.photoIds())
                } catch (_: IOException) {
                    mutableState.update { it.copy(loading = false, loadFailed = true) }
                } catch (_: SecurityException) {
                    mutableState.update { it.copy(loading = false, loadFailed = true) }
                }
            }
    }

    fun toggle(key: Long) {
        if (state.value.importing) return
        val selection = state.value.selection
        select(if (key in selection) selection - key else selection + key)
    }

    fun onPicked(uris: List<Uri>) {
        if (state.value.importing || uris.isEmpty()) return
        val picked = state.value.picked.toMutableList()
        val keys =
            uris.map { uri ->
                picked.firstOrNull { it.uri == uri }?.key
                    ?: pickedPhoto(picked.size, uri).also { picked.add(it) }.key
            }
        store.savePicked(picked)
        mutableState.update { it.copy(picked = picked) }
        select((state.value.selection + keys).distinct())
    }

    @Suppress("TooGenericExceptionCaught") // Veritabanı ve depolama hataları her türden gelebilir; uygulama düşmemeli.
    fun submit() {
        val current = state.value
        if (current.importing || current.selection.isEmpty()) return
        mutableState.update { it.copy(importing = true, failure = null) }
        val uris = current.selection.mapNotNull(::uriOf)
        appScope.launch {
            try {
                val summary = intake.add(uris, PhotoSource.GALLERY)
                if (summary.photoIds.isEmpty()) {
                    fail(GalleryFailure.ALL_UNREADABLE)
                } else {
                    mutableState.update { it.copy(finishedUnreadable = summary.unreadableCount) }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w("GalleryViewModel", "Fotoğraflar eklenemedi: ${e.javaClass.simpleName}")
                fail(GalleryFailure.NOT_SAVED)
            }
        }
    }

    fun onImportHandled() {
        mutableState.update { it.copy(importing = false, finishedUnreadable = null) }
        select(emptyList())
    }

    private fun fail(failure: GalleryFailure) {
        mutableState.update { it.copy(importing = false, failure = failure) }
    }

    private fun show(ids: List<Long>) {
        val photos = ids.map { GalleryPhoto(it, gallery.uriFor(it)) }
        mutableState.update { it.copy(photos = photos, loading = false) }
        val present = ids.toHashSet()
        val selection = state.value.selection
        val kept = selection.filter { it < 0 || it in present }
        if (kept.size != selection.size) select(kept)
    }

    private fun select(selection: List<Long>) {
        store.saveSelection(selection)
        mutableState.update { it.copy(selection = selection, failure = null) }
        measurements.sync(selection, state.value.measured.keys, ::uriOf)
    }

    private fun uriOf(key: Long): Uri? =
        if (key >= 0) {
            gallery.uriFor(key)
        } else {
            state.value.picked
                .getOrNull((-key - 1).toInt())
                ?.uri
        }
}
