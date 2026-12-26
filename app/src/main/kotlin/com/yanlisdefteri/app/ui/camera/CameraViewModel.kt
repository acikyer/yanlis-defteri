package com.yanlisdefteri.app.ui.camera

import androidx.compose.ui.graphics.ImageBitmap
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.yanlisdefteri.app.camera.FrameReport
import com.yanlisdefteri.app.camera.HintStabilizer
import com.yanlisdefteri.app.capture.PhotoIntake
import com.yanlisdefteri.app.ui.navigation.CameraRoute
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File
import java.util.UUID

private const val COUNT_KEY = "camera_count"
private const val TORCH_KEY = "camera_torch"

/** [appScope] ekran kapansa da süren eklemelerin yarıda kalmaması için ViewModel'den uzun ömürlüdür. */
@Suppress("TooManyFunctions") // İşlevlerin çoğu ekranın ayrı bir olayıdır; dosya işleri CaptureWorkers ve ExitGate'tedir.
class CameraViewModel(
    private val savedState: SavedStateHandle,
    private val route: CameraRoute,
    intake: PhotoIntake,
    private val appScope: CoroutineScope,
    private val captureDir: File,
    loadThumbnail: suspend (File) -> ImageBitmap?,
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
    private val adder = CaptureAdder(intake, appScope, ioDispatcher, route.retakePhotoId)
    private val thumbnails =
        LatestThumbnail(appScope, ioDispatcher, loadThumbnail) { image -> mutableState.update { it.copy(thumbnail = image) } }
    private val exits =
        ExitGate(viewModelScope, onTimeout = { mutableState.update { it.copy(capturing = false) } }, onReady = ::leave)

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
        exits.open()
    }

    fun onPhotoSaved(file: File) {
        when (mode) {
            CameraMode.SINGLE_SHOT -> {
                // Kapatma beklerken gelen kare kaybolmasın diye yine teslim edilir.
                exits.clear()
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
                adder.enqueue(file) { onAdded(file, it) }
            }

            CameraMode.NORMAL -> {
                val count = mutableState.value.count + 1
                savedState[COUNT_KEY] = count
                mutableState.update {
                    it.copy(capturing = false, count = count, error = it.error.takeIf { failed.isNotEmpty() })
                }
                adder.enqueue(file, thumbnails.show(file)) { onAdded(file, it) }
                exits.open()
            }
        }
    }

    /** Çekim sürüyorsa kare kaybolmasın diye bitmesi beklenir. */
    fun requestExit(exit: CameraExit) {
        exits.request(exit, busy = mutableState.value.capturing)
    }

    fun discardAndExit() {
        val files = failed.toList()
        failed.clear()
        appScope.launch(ioDispatcher) { files.forEach { it.delete() } }
        val count = (mutableState.value.count - files.size).coerceAtLeast(0)
        savedState[COUNT_KEY] = count
        mutableState.update { it.copy(count = count, discardCount = 0, error = null, canRetry = false) }
        exits.open()
    }

    fun retry() {
        exits.clear()
        mutableState.update { it.copy(discardCount = 0) }
        val files = failed.toList()
        if (files.isEmpty()) return
        failed.clear()
        mutableState.update { it.copy(error = null, canRetry = false, locked = mode == CameraMode.RETAKE) }
        files.forEach { file -> adder.enqueue(file) { onAdded(file, it) } }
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

    /** Eklenemeyen fotoğraf varsa çıkmaz, silme onayı ister. */
    private fun leave(exit: CameraExit): Boolean {
        val leaving = failed.isEmpty()
        mutableState.update {
            val done = exit == CameraExit.DONE && it.count > 0
            val outcome = if (done) CameraOutcome.Finished else CameraOutcome.Closed
            if (leaving) it.copy(outcome = it.outcome ?: outcome) else it.copy(discardCount = failed.size)
        }
        return leaving
    }

    private fun onAdded(
        file: File,
        error: CaptureError?,
    ) {
        if (error != null) {
            failed.addLast(file)
            mutableState.update { it.copy(error = error, canRetry = true, locked = false) }
            if (!mutableState.value.capturing) exits.open()
        } else if (mode == CameraMode.RETAKE) {
            exits.clear()
            mutableState.update { it.copy(outcome = CameraOutcome.Finished) }
        }
    }
}
