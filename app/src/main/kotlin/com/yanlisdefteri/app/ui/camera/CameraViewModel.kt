package com.yanlisdefteri.app.ui.camera

import androidx.compose.ui.graphics.ImageBitmap
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.yanlisdefteri.app.camera.FrameReport
import com.yanlisdefteri.app.camera.HintStabilizer
import com.yanlisdefteri.app.capture.CaptureOutbox
import com.yanlisdefteri.app.capture.FailedShot
import com.yanlisdefteri.app.capture.IntakeFailure
import com.yanlisdefteri.app.capture.OutboxState
import com.yanlisdefteri.app.capture.PendingShot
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

/** Çekimlerin sıraya yazılması [outbox] işidir; ekran yalnız durumunu izler. */
@Suppress("TooManyFunctions") // İşlevlerin çoğu ekranın ayrı bir olayıdır; dosya işleri CaptureOutbox ve ExitGate'tedir.
class CameraViewModel(
    private val savedState: SavedStateHandle,
    private val route: CameraRoute,
    private val outbox: CaptureOutbox,
    private val appScope: CoroutineScope,
    private val singleShotDir: File,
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
    private val taking = mutableMapOf<File, PendingShot>()
    private val session = mutableSetOf<String>()
    private var seen = emptySet<FailedShot>()
    private var errorFromOutbox = false
    private var leaveAnyway = false
    private val thumbnails =
        LatestThumbnail(appScope, ioDispatcher, loadThumbnail) { image -> mutableState.update { it.copy(thumbnail = image) } }
    private val exits =
        ExitGate(viewModelScope, onTimeout = { mutableState.update { it.copy(capturing = false) } }, onReady = ::leave)

    init {
        if (mode != CameraMode.SINGLE_SHOT) {
            viewModelScope.launch { outbox.state.collect(::onOutbox) }
            outbox.resume()
        }
    }

    /** Çekimin yazılacağı dosyayı verir; çekim sürerken ya da klasör açılamazsa null döner. */
    fun startCapture(): File? {
        val current = mutableState.value
        if (current.capturing || current.locked) return null
        val file = if (mode == CameraMode.SINGLE_SHOT) singleShotFile() else queuedFile()
        if (file == null) {
            showError(CaptureError.STORAGE)
        } else {
            mutableState.update { it.copy(capturing = true) }
        }
        return file
    }

    fun onCaptureFailed(file: File) {
        val shot = taking.remove(file)
        if (shot != null) outbox.abandon(shot) else appScope.launch(ioDispatcher) { file.delete() }
        showError(CaptureError.CAPTURE)
        exits.open()
    }

    fun onPhotoSaved(file: File) {
        if (mode == CameraMode.SINGLE_SHOT) {
            // Kapatma beklerken gelen kare kaybolmasın diye yine teslim edilir.
            exits.clear()
            mutableState.update {
                it.copy(capturing = false, locked = true, error = null, outcome = CameraOutcome.Captured(file.absolutePath))
            }
            return
        }
        val shot = taking.remove(file) ?: return
        if (mode == CameraMode.RETAKE) queueRetake(shot) else queueNext(shot)
    }

    /** Çekim sürüyorsa kare kaybolmasın diye bitmesi beklenir. */
    fun requestExit(exit: CameraExit) {
        exits.request(exit, busy = mutableState.value.capturing)
    }

    /** Eklenemeyen fotoğraflar silinmez; telefonda kalır ve sonra yeniden denenir. */
    fun closeAnyway() {
        leaveAnyway = true
        mutableState.update { it.copy(exitWarningCount = 0) }
        exits.open()
    }

    fun retry() {
        exits.clear()
        mutableState.update { it.copy(exitWarningCount = 0) }
        val ids = relevant(outbox.state.value.failed).map { it.id }
        if (ids.isEmpty()) return
        if (mode == CameraMode.RETAKE) session.addAll(ids)
        mutableState.update { it.copy(error = null, canRetry = false, locked = mode == CameraMode.RETAKE) }
        outbox.retry()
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

    private fun singleShotFile(): File? {
        val usable = singleShotDir.mkdirs() || singleShotDir.isDirectory
        return File(singleShotDir, "capture-${UUID.randomUUID()}.jpg").takeIf { usable }
    }

    private fun queuedFile(): File? = outbox.open(route.retakePhotoId)?.also { taking[it.file] = it }?.file

    private fun queueRetake(shot: PendingShot) {
        session.clear()
        session.add(shot.id)
        mutableState.update { it.copy(capturing = false, locked = true, error = null, canRetry = false) }
        if (!outbox.commit(shot)) {
            session.clear()
            showError(CaptureError.STORAGE)
            mutableState.update { it.copy(locked = false) }
        }
    }

    private fun queueNext(shot: PendingShot) {
        session.add(shot.id)
        mutableState.update {
            val hasFailed = relevant(outbox.state.value.failed).isNotEmpty()
            it.copy(capturing = false, error = it.error.takeIf { hasFailed })
        }
        if (outbox.commit(shot) { thumbnails.show(it) }) {
            val count = mutableState.value.count + 1
            savedState[COUNT_KEY] = count
            mutableState.update { it.copy(count = count) }
        } else {
            showError(CaptureError.STORAGE)
        }
        exits.open()
    }

    private fun showError(error: CaptureError) {
        errorFromOutbox = false
        val canRetry = relevant(outbox.state.value.failed).isNotEmpty()
        mutableState.update { it.copy(capturing = false, error = error, canRetry = canRetry) }
    }

    private fun onOutbox(current: OutboxState) {
        val failed = relevant(current.failed)
        val fresh = failed.lastOrNull { it !in seen }
        seen = failed.toSet()
        val cleared = failed.isEmpty() && errorFromOutbox
        if (fresh != null) errorFromOutbox = true
        val warned = mutableState.value.exitWarningCount > 0
        mutableState.update {
            val error = fresh?.failure?.toCaptureError() ?: it.error.takeUnless { cleared }
            it.copy(error = error, canRetry = failed.isNotEmpty(), exitWarningCount = if (warned) failed.size else 0)
        }
        if (mode == CameraMode.RETAKE) onRetakeProgress(current.added, failed)
        val resolved = warned && failed.isEmpty()
        if (resolved || (fresh != null && !mutableState.value.capturing)) exits.open()
    }

    private fun onRetakeProgress(
        added: Set<String>,
        failed: List<FailedShot>,
    ) {
        if (session.any { it in added }) {
            session.clear()
            exits.clear()
            mutableState.update { it.copy(locked = true, outcome = CameraOutcome.Finished) }
        } else if (session.isNotEmpty()) {
            val waiting = session.any { id -> failed.none { it.id == id } }
            mutableState.update { it.copy(locked = waiting) }
        }
    }

    // Yeniden çekim ekranı yalnız kendi fotoğrafının hatalarını gösterir.
    private fun relevant(failed: List<FailedShot>): List<FailedShot> =
        when (mode) {
            CameraMode.NORMAL -> failed
            CameraMode.RETAKE -> failed.filter { it.replacesPhotoId == route.retakePhotoId }
            CameraMode.SINGLE_SHOT -> emptyList()
        }

    /** Eklenemeyen fotoğraf varsa hemen çıkmaz, kullanıcıya söyler. */
    private fun leave(exit: CameraExit): Boolean {
        val failed = relevant(outbox.state.value.failed)
        val leaving = failed.isEmpty() || leaveAnyway
        mutableState.update {
            val done = exit == CameraExit.DONE && it.count > failed.count { shot -> shot.id in session }
            val outcome = if (done) CameraOutcome.Finished else CameraOutcome.Closed
            if (leaving) it.copy(outcome = it.outcome ?: outcome) else it.copy(exitWarningCount = failed.size)
        }
        return leaving
    }

    private fun IntakeFailure.toCaptureError(): CaptureError =
        when (this) {
            IntakeFailure.STORAGE -> CaptureError.STORAGE
            IntakeFailure.UNREADABLE -> CaptureError.UNREADABLE
            IntakeFailure.ADD -> CaptureError.ADD
        }
}
