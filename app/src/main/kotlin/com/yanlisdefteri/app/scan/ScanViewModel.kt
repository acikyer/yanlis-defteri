package com.yanlisdefteri.app.scan

import android.os.SystemClock
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.yanlisdefteri.core.qr.QrPayload
import com.yanlisdefteri.core.qr.QrScan
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Kod bu kadar süre görünmezse kadrajdan çıkmış sayılır; tek tük okunamayan kare sayılmaz. */
internal const val CODE_LEAVE_MS = 1_000L
internal const val MARKER_HOLD_MS = 300L
internal const val CONFIRMATION_MS = 1_500L

class ScanViewModel(
    private val questions: ScannedQuestions,
    private val now: () -> Long = SystemClock::elapsedRealtime,
) : ViewModel() {
    private val mutableState = MutableStateFlow<ScanState>(ScanState.Searching())
    val state: StateFlow<ScanState> = mutableState.asStateFlow()

    private val mutableMarkers = MutableStateFlow<List<FramePoint>?>(null)
    val markers: StateFlow<List<FramePoint>?> = mutableMarkers.asStateFlow()

    // Kadrajda kaldıkça yeniden işlenmeyecek kodlar ve son görülme anları.
    private val held = mutableMapOf<String, Long>()
    private var noticedContent: String? = null
    private var foundContent: String? = null
    private var markedAt = 0L
    private var lookup: Job? = null
    private var expiry: Job? = null

    /** Ana iş parçacığından çağrılır; ilk kod merkeze en yakın olandır. */
    fun onCodes(codes: List<DetectedCode>) {
        val time = now()
        mark(codes, time)
        codes.filter { it.content in held }.forEach { held[it.content] = time }
        if (mutableState.value is ScanState.Found || lookup?.isActive == true) return
        release(time)
        val nearest = codes.firstOrNull()?.content ?: return
        if (nearest !in held) open(nearest)
    }

    fun answer(solved: Boolean) {
        val found = mutableState.value as? ScanState.Found ?: return
        if (found.saving) return
        mutableState.value = found.copy(saving = true, saveFailed = false)
        viewModelScope.launch {
            // Ekran kapansa da başlayan kayıt yarıda kesilmez.
            val saved = attempt { withContext(NonCancellable) { questions.record(found.question.id, solved) } }
            when (saved.getOrNull()) {
                true -> leave(if (solved) ScanNotice.SOLVED else ScanNotice.UNSOLVED)
                false -> leave(ScanNotice.MISSING_QUESTION)
                null -> mutableState.value = found.copy(saveFailed = true)
            }
        }
    }

    /** Sonuç kaydetmeden aramaya döner; kod kadrajdan çıkmadan yeniden açılmaz. */
    fun dismiss() {
        val found = mutableState.value as? ScanState.Found ?: return
        if (!found.saving) leave()
    }

    private fun mark(
        codes: List<DetectedCode>,
        time: Long,
    ) {
        val shown = mutableState.value is ScanState.Found
        val target = if (shown) codes.firstOrNull { it.content == foundContent } else codes.firstOrNull()
        if (target != null) {
            markedAt = time
            mutableMarkers.value = target.corners
        } else if (time - markedAt >= MARKER_HOLD_MS) {
            mutableMarkers.value = null
        }
    }

    private fun release(time: Long) {
        val gone = held.filterValues { time - it >= CODE_LEAVE_MS }.keys.toSet()
        gone.forEach(held::remove)
        if (noticedContent in gone) {
            noticedContent = null
            show(ScanState.Searching())
        }
    }

    private fun open(content: String) {
        val scan = QrPayload.decode(content)
        if (scan !is QrScan.Question) {
            notice(content, if (scan == QrScan.NewerVersion) ScanNotice.NEWER_VERSION else ScanNotice.FOREIGN_CODE)
            return
        }
        val id = scan.questionId
        lookup =
            viewModelScope.launch {
                val result = attempt { questions.find(id) }
                val question = result.getOrNull()
                when {
                    question != null -> {
                        foundContent = content
                        forgetNotice()
                        show(ScanState.Found(question))
                    }

                    result.isSuccess -> {
                        notice(content, ScanNotice.MISSING_QUESTION)
                    }

                    else -> {
                        notice(content, ScanNotice.LOOKUP_FAILED)
                    }
                }
            }
    }

    private fun notice(
        content: String,
        notice: ScanNotice,
    ) {
        forgetNotice()
        noticedContent = content
        held[content] = now()
        show(ScanState.Searching(notice))
    }

    private fun forgetNotice() {
        noticedContent?.let(held::remove)
        noticedContent = null
    }

    private fun leave(notice: ScanNotice? = null) {
        foundContent?.let { held[it] = now() }
        foundContent = null
        show(ScanState.Searching(notice))
        if (notice == null) return
        expiry =
            viewModelScope.launch {
                delay(CONFIRMATION_MS)
                mutableState.value = ScanState.Searching()
            }
    }

    private fun show(state: ScanState) {
        expiry?.cancel()
        mutableState.value = state
    }
}

@Suppress("TooGenericExceptionCaught") // Depo her türlü hatayı atabilir; hata ekranda gösterilir.
private inline fun <T> attempt(block: () -> T): Result<T> =
    try {
        Result.success(block())
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (failure: Exception) {
        Result.failure(failure)
    }
