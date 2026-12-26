package com.yanlisdefteri.app.ui.camera

import android.net.Uri
import android.util.Log
import androidx.compose.ui.graphics.ImageBitmap
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import com.yanlisdefteri.app.camera.FrameReport
import com.yanlisdefteri.app.camera.HintStabilizer
import com.yanlisdefteri.app.capture.PhotoIntake
import com.yanlisdefteri.app.ui.navigation.CameraRoute
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.util.UUID

private const val TAG = "CameraViewModel"
private const val COUNT_KEY = "camera_count"
private const val TORCH_KEY = "camera_torch"

/** [appScope] ekran kapansa da süren eklemelerin yarıda kalmaması için ViewModel'den uzun ömürlüdür. */
class CameraViewModel(
    private val savedState: SavedStateHandle,
    private val route: CameraRoute,
    private val intake: PhotoIntake,
    private val appScope: CoroutineScope,
    private val captureDir: File,
    private val loadThumbnail: suspend (File) -> ImageBitmap?,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) : ViewModel() {
    private val mode =
        when {
            route.retakePhotoId != null -> CameraMode.RETAKE
            route.singleShot -> CameraMode.SINGLE_SHOT
            else -> CameraMode.NORMAL
        }
    private val mutableState =
        MutableStateFlow(
            CameraUiState(mode = mode, count = savedState[COUNT_KEY] ?: 0, torchOn = savedState[TORCH_KEY] ?: false),
        )
    val state: StateFlow<CameraUiState> = mutableState.asStateFlow()

    private val mutableFrame = MutableStateFlow<FrameReport?>(null)
    val frame: StateFlow<FrameReport?> = mutableFrame.asStateFlow()

    private val stabilizer = HintStabilizer()
    private val failed = ArrayDeque<File>()
    private var lastAdd: Job? = null
    private var latestShot = 0

    /** Çekimin yazılacağı dosyayı verir; çekim sürerken ya da klasör açılamazsa null döner. */
    fun startCapture(): File? {
        val current = mutableState.value
        if (current.capturing || current.locked) return null
        val usable = captureDir.isDirectory || captureDir.mkdirs()
        mutableState.update {
            if (usable) it.copy(capturing = true) else it.copy(error = CaptureError.STORAGE, canRetry = failed.isNotEmpty())
        }
        return File(captureDir, "capture-${UUID.randomUUID()}.jpg").takeIf { usable }
    }

    fun onCaptureFailed(file: File) {
        appScope.launch(ioDispatcher) { file.delete() }
        mutableState.update { it.copy(capturing = false, error = CaptureError.CAPTURE, canRetry = failed.isNotEmpty()) }
    }

    fun onPhotoSaved(file: File) {
        when (mode) {
            CameraMode.SINGLE_SHOT -> {
                mutableState.update {
                    it.copy(capturing = false, locked = true, error = null, outcome = CameraOutcome.Captured(file.absolutePath))
                }
            }

            CameraMode.RETAKE -> {
                // Yeni çekim, eklenemeyen eskisinin yerine geçer.
                val old = failed.toList()
                failed.clear()
                appScope.launch(ioDispatcher) { old.forEach { it.delete() } }
                mutableState.update { it.copy(capturing = false, locked = true, error = null, canRetry = false) }
                enqueue(file)
            }

            CameraMode.NORMAL -> {
                val count = mutableState.value.count + 1
                savedState[COUNT_KEY] = count
                mutableState.update {
                    it.copy(capturing = false, count = count, error = it.error.takeIf { failed.isNotEmpty() })
                }
                enqueue(file, showThumbnail(file))
            }
        }
    }

    fun retry() {
        val files = failed.toList()
        if (files.isEmpty()) return
        failed.clear()
        mutableState.update { it.copy(error = null, canRetry = false, locked = mode == CameraMode.RETAKE) }
        files.forEach { enqueue(it) }
    }

    fun toggleTorch() {
        val on = !mutableState.value.torchOn
        savedState[TORCH_KEY] = on
        mutableState.update { it.copy(torchOn = on) }
    }

    fun onFrame(
        report: FrameReport,
        nowMillis: Long,
    ) {
        mutableFrame.value = report
        val hint = stabilizer.update(report.hint, nowMillis)
        mutableState.update { it.copy(hint = hint) }
    }

    fun onOutcomeHandled() {
        mutableState.update { it.copy(outcome = null) }
    }

    /** Her ekleme bir öncekini bekler; böylece sorular çekildikleri sırayla kaydolur. */
    private fun enqueue(
        file: File,
        thumbnail: Job? = null,
    ) {
        val previous = lastAdd
        lastAdd =
            appScope.launch(Dispatchers.Main.immediate) {
                thumbnail?.join()
                previous?.join()
                add(file)
            }
    }

    /** Yavaş çözülen eski bir görsel son çekiminkinin üstüne yazmaz. */
    private fun showThumbnail(file: File): Job {
        val shot = ++latestShot
        return appScope.launch(Dispatchers.Main.immediate) {
            val image = withContext(ioDispatcher) { loadThumbnail(file) }
            if (image != null && shot == latestShot) mutableState.update { it.copy(thumbnail = image) }
        }
    }

    @Suppress("TooGenericExceptionCaught") // Veritabanı hataları dahil her hata kullanıcıya gösterilip yeniden denenmeli.
    private suspend fun add(file: File) {
        val error =
            try {
                val summary = intake.add(listOf(Uri.fromFile(file)), replacesPhotoId = route.retakePhotoId)
                if (summary.unreadableCount > 0 || summary.photoIds.isEmpty()) CaptureError.UNREADABLE else null
            } catch (e: IOException) {
                Log.w(TAG, "Fotoğraf kopyalanamadı", e)
                CaptureError.STORAGE
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Fotoğraf sıraya eklenemedi", e)
                CaptureError.ADD
            }
        if (error != null) {
            failed.addLast(file)
            mutableState.update { it.copy(error = error, canRetry = true, locked = false) }
            return
        }
        withContext(ioDispatcher) { file.delete() }
        if (mode == CameraMode.RETAKE) mutableState.update { it.copy(outcome = CameraOutcome.Finished) }
    }
}
