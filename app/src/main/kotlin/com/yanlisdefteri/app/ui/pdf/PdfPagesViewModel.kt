package com.yanlisdefteri.app.ui.pdf

import android.graphics.Bitmap
import android.net.Uri
import android.util.Log
import android.util.LruCache
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.yanlisdefteri.app.capture.PhotoIntake
import com.yanlisdefteri.app.pdf.PdfExport
import com.yanlisdefteri.app.pdf.PdfFile
import com.yanlisdefteri.app.pdf.PdfOpenException
import com.yanlisdefteri.app.pdf.PdfPageExporter
import com.yanlisdefteri.app.pdf.PdfProblem
import com.yanlisdefteri.app.pdf.PdfReader
import com.yanlisdefteri.data.db.PhotoSource
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.IOException

private const val SELECTED_KEY = "pages"
private const val PREVIEW_CACHE_KB = 24 * 1024
private const val BYTES_PER_KB = 1024

class PdfPagesViewModel(
    private val savedState: SavedStateHandle,
    private val uri: Uri,
    private val reader: PdfReader,
    private val exporter: PdfPageExporter,
    private val intake: PhotoIntake,
    private val appScope: CoroutineScope,
) : ViewModel() {
    private val mutableState =
        MutableStateFlow(PdfPagesUiState(selected = savedState.get<IntArray>(SELECTED_KEY)?.toSet().orEmpty()))
    val state: StateFlow<PdfPagesUiState> = mutableState.asStateFlow()

    private var file: PdfFile? = null
    private val previews =
        object : LruCache<String, Bitmap>(PREVIEW_CACHE_KB) {
            override fun sizeOf(
                key: String,
                value: Bitmap,
            ): Int = value.byteCount / BYTES_PER_KB
        }

    init {
        viewModelScope.launch { load() }
    }

    @Suppress("TooGenericExceptionCaught") // Sağlayıcı hataları her türden gelebilir; ekranda gösterilir.
    private suspend fun load() {
        try {
            val opened = reader.open(uri)
            file = opened
            mutableState.update { current ->
                current.copy(
                    loading = false,
                    name = opened.name,
                    pageCount = opened.pageCount,
                    selected = current.selected.filter { it < opened.pageCount }.toSet(),
                )
            }
        } catch (error: PdfOpenException) {
            mutableState.update { it.copy(loading = false, problem = error.problem) }
        } catch (error: CancellationException) {
            throw error
        } catch (error: RuntimeException) {
            log(error)
            mutableState.update { it.copy(loading = false, problem = PdfProblem.MISSING) }
        }
    }

    fun toggle(page: Int) {
        if (state.value.import != PdfImport.Idle) return
        val selected = state.value.selected
        select(if (page in selected) selected - page else selected + page)
    }

    @Suppress("TooGenericExceptionCaught") // Önizlemesi çizilemeyen sayfa hücresinde belirtilir.
    suspend fun preview(
        page: Int,
        widthPx: Int,
    ): Bitmap? {
        val key = "$page@$widthPx"
        val pdf = file ?: return null
        return previews.get(key)
            ?: try {
                pdf.preview(page, widthPx).also { previews.put(key, it) }
            } catch (error: IOException) {
                log(error)
            } catch (error: CancellationException) {
                throw error
            } catch (error: RuntimeException) {
                log(error)
            }
    }

    fun submit() {
        val pdf = file ?: return
        val current = state.value
        if (current.import != PdfImport.Idle || current.selected.isEmpty()) return
        val pages = current.selected.sorted()
        mutableState.update { it.copy(import = PdfImport.Preparing(1, pages.size), failure = null) }
        viewModelScope.launch {
            val export = prepare(pdf, pages) ?: return@launch
            add(export)
        }
    }

    fun onImportHandled() {
        mutableState.update { it.copy(import = PdfImport.Idle) }
        select(emptySet())
    }

    override fun onCleared() {
        val pdf = file ?: return
        appScope.launch { pdf.close() }
    }

    @Suppress("TooGenericExceptionCaught") // Sayfa yazılamazsa nedeni ne olursa olsun kullanıcıya söylenir.
    private suspend fun prepare(
        pdf: PdfFile,
        pages: List<Int>,
    ): PdfExport? =
        try {
            exporter.export(pdf, pages) { current ->
                mutableState.update { it.copy(import = PdfImport.Preparing(current, pages.size)) }
            }
        } catch (error: IOException) {
            log(error)
            fail(PdfFailure.NOT_PREPARED)
        } catch (error: CancellationException) {
            throw error
        } catch (error: RuntimeException) {
            log(error)
            fail(PdfFailure.NOT_PREPARED)
        }

    // Sıraya yazma ekran kapansa da yarım kalmaz; dosyalar ancak o bitince silinir.
    @Suppress("TooGenericExceptionCaught") // Veritabanı ve sağlayıcı hataları kullanıcıya gösterilir.
    private fun add(export: PdfExport) {
        mutableState.update { it.copy(import = PdfImport.Adding) }
        appScope.launch {
            try {
                val summary = intake.add(export.images.map { Uri.fromFile(it) }, PhotoSource.PDF)
                if (summary.photoIds.isEmpty()) {
                    fail(PdfFailure.ALL_UNREADABLE)
                } else {
                    mutableState.update { it.copy(import = PdfImport.Finished(summary.unreadableCount)) }
                }
            } catch (error: IOException) {
                log(error)
                fail(PdfFailure.NOT_PREPARED)
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                log(error)
                fail(PdfFailure.NOT_PREPARED)
            } finally {
                export.delete()
            }
        }
    }

    private fun fail(failure: PdfFailure): Nothing? {
        mutableState.update { it.copy(import = PdfImport.Idle, failure = failure) }
        return null
    }

    private fun select(selected: Set<Int>) {
        savedState[SELECTED_KEY] = selected.toIntArray()
        mutableState.update { it.copy(selected = selected, failure = null) }
    }
}

// Adres kişisel veri taşıyabildiği için yalnız hata türü yazılır.
private fun log(error: Exception): Nothing? {
    Log.w("PdfPagesViewModel", "PDF işlemi başarısız: ${error.javaClass.simpleName}")
    return null
}
