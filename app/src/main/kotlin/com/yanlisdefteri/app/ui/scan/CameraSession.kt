package com.yanlisdefteri.app.ui.scan

import android.content.Context
import android.hardware.display.DisplayManager
import android.util.Log
import android.view.View
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.CameraState
import androidx.camera.core.FocusMeteringAction
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.core.SurfaceOrientedMeteringPointFactory
import androidx.camera.core.TorchState
import androidx.camera.core.UseCaseGroup
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.yanlisdefteri.app.scan.DetectedCode
import com.yanlisdefteri.app.scan.FrameCrop
import com.yanlisdefteri.app.scan.FramePoint
import com.yanlisdefteri.app.scan.LuminanceFrame
import com.yanlisdefteri.app.scan.QrFrameReader
import java.util.concurrent.ExecutionException
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

private const val TAG = "CameraSession"
private const val FOCUS_HOLD_SECONDS = 3L
private const val MIDDLE = 0.5f

internal fun interface PreviewTarget {
    fun attach(previewView: PreviewView)
}

/** Önizleme, kod okuma ve flaş; yaşam döngüsüne bağlıdır. */
internal class CameraSession(
    private val context: Context,
    private val owner: LifecycleOwner,
    private val onCodes: (List<DetectedCode>) -> Unit,
    private val onFailure: () -> Unit,
) : PreviewTarget {
    /** Flaş yoksa null. */
    var torchOn by mutableStateOf<Boolean?>(null)
        private set

    private val mainExecutor = ContextCompat.getMainExecutor(context)
    private val analysisExecutor = Executors.newSingleThreadExecutor()
    private val reader = QrFrameReader()
    private var provider: ProcessCameraProvider? = null
    private var camera: Camera? = null
    private var useCases: Pair<Preview, ImageAnalysis>? = null
    private var view: PreviewView? = null
    private var boundRotation = 0
    private var closed = false

    private val layoutListener =
        View.OnLayoutChangeListener { _, left, top, right, bottom, oldLeft, oldTop, oldRight, oldBottom ->
            if (right - left != oldRight - oldLeft || bottom - top != oldBottom - oldTop) bind()
        }

    // Ters yataya dönüş yerleşimi değiştirmez; yön ayrıca izlenir.
    private val displayListener =
        object : DisplayManager.DisplayListener {
            override fun onDisplayChanged(displayId: Int) {
                val rotation = view?.display?.rotation ?: return
                if (rotation != boundRotation) bind()
            }

            override fun onDisplayAdded(displayId: Int) = Unit

            override fun onDisplayRemoved(displayId: Int) = Unit
        }

    override fun attach(previewView: PreviewView) {
        view = previewView
        previewView.addOnLayoutChangeListener(layoutListener)
        context.getSystemService(DisplayManager::class.java).registerDisplayListener(displayListener, null)
        val future = ProcessCameraProvider.getInstance(context)
        future.addListener({
            try {
                provider = future.get()
                bind()
            } catch (failure: ExecutionException) {
                fail(failure)
            }
        }, mainExecutor)
    }

    fun toggleTorch() {
        val on = torchOn ?: return
        camera?.cameraControl?.enableTorch(!on)
    }

    fun close() {
        closed = true
        view?.removeOnLayoutChangeListener(layoutListener)
        context.getSystemService(DisplayManager::class.java).unregisterDisplayListener(displayListener)
        unbind()
        analysisExecutor.shutdown()
    }

    private fun unbind() {
        val (preview, analysis) = useCases ?: return
        camera?.cameraInfo?.torchState?.removeObservers(owner)
        camera?.cameraInfo?.cameraState?.removeObservers(owner)
        analysis.clearAnalyzer()
        provider?.unbind(preview, analysis)
        useCases = null
        camera = null
        torchOn = null
    }

    private fun bind() {
        val cameras = provider
        val previewView = view
        // Görünüm henüz ölçülmediyse viewPort null olur; yerleşim dinleyicisi yeniden çağırır.
        val viewPort = previewView?.viewPort
        if (closed || cameras == null) return
        if (previewView == null || viewPort == null) return
        unbind()
        try {
            val selector = selectCamera(cameras)
            boundRotation = previewView.display.rotation
            val preview = Preview.Builder().setTargetRotation(boundRotation).build()
            preview.surfaceProvider = previewView.surfaceProvider
            val analysis = analysis(boundRotation, selector == CameraSelector.DEFAULT_FRONT_CAMERA)
            val group =
                UseCaseGroup
                    .Builder()
                    .setViewPort(viewPort)
                    .addUseCase(preview)
                    .addUseCase(analysis)
                    .build()
            val bound = cameras.bindToLifecycle(owner, selector, group)
            useCases = preview to analysis
            camera = bound
            observe(bound)
            bound.aimAtCentre()
        } catch (failure: IllegalStateException) {
            fail(failure)
        } catch (failure: IllegalArgumentException) {
            fail(failure)
        }
    }

    private fun selectCamera(cameras: ProcessCameraProvider): CameraSelector =
        if (cameras.hasCamera(CameraSelector.DEFAULT_BACK_CAMERA)) {
            CameraSelector.DEFAULT_BACK_CAMERA
        } else {
            CameraSelector.DEFAULT_FRONT_CAMERA
        }

    private fun analysis(
        rotation: Int,
        mirrored: Boolean,
    ): ImageAnalysis {
        val analysis =
            ImageAnalysis
                .Builder()
                .setTargetRotation(rotation)
                .setResolutionSelector(analysisResolution())
                .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                .build()
        analysis.setAnalyzer(analysisExecutor) { image -> analyze(image, mirrored) }
        return analysis
    }

    private fun analyze(
        image: ImageProxy,
        mirrored: Boolean,
    ) {
        val codes = image.use { reader.read(it.toLuminanceFrame()) }
        val shown = if (mirrored) codes.map { it.mirrored() } else codes
        mainExecutor.execute { if (!closed) onCodes(shown) }
    }

    private fun observe(bound: Camera) {
        val info = bound.cameraInfo
        if (info.hasFlashUnit()) {
            info.torchState.observe(owner) { torchOn = it == TorchState.ON }
        }
        info.cameraState.observe(owner) { state ->
            val error = state.error
            if (error?.type == CameraState.ErrorType.CRITICAL) {
                Log.w(TAG, "Kamera hatası ${error.code}", error.cause)
                onFailure()
            }
        }
    }

    private fun fail(failure: Exception) {
        Log.w(TAG, "Kamera açılamadı", failure)
        onFailure()
    }
}

private fun Camera.aimAtCentre() {
    val maximum = cameraInfo.zoomState.value?.maxZoomRatio ?: 1f
    cameraControl.setZoomRatio(defaultZoom(maximum))
    val centre = SurfaceOrientedMeteringPointFactory(1f, 1f).createPoint(MIDDLE, MIDDLE)
    // Süre dolunca kamera sürekli odaklamaya döner.
    val action = FocusMeteringAction.Builder(centre).setAutoCancelDuration(FOCUS_HOLD_SECONDS, TimeUnit.SECONDS).build()
    cameraControl.startFocusAndMetering(action)
}

private fun ImageProxy.toLuminanceFrame(): LuminanceFrame {
    val plane = planes[0]
    val data = ByteArray(plane.buffer.remaining())
    plane.buffer.get(data)
    val visible = cropRect
    return LuminanceFrame(
        data = data,
        width = width,
        height = height,
        rowStride = plane.rowStride,
        rotationDegrees = imageInfo.rotationDegrees,
        crop = FrameCrop(visible.left, visible.top, visible.width(), visible.height()),
    )
}

/** Ön kamera önizlemesi aynalıdır. */
internal fun DetectedCode.mirrored(): DetectedCode = copy(corners = corners.map { FramePoint(1f - it.x, it.y) })

@Composable
internal fun rememberCameraSession(
    attempt: Int,
    onCodes: (List<DetectedCode>) -> Unit,
    onFailure: () -> Unit,
): CameraSession {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    val codes by rememberUpdatedState(onCodes)
    val failure by rememberUpdatedState(onFailure)
    val session = remember(context, owner, attempt) { CameraSession(context, owner, { codes(it) }, { failure() }) }
    DisposableEffect(session) { onDispose { session.close() } }
    return session
}

@Composable
internal fun CameraPreview(
    session: PreviewTarget,
    modifier: Modifier = Modifier,
) {
    // factory yalnız bir kez çalışır; yeni oturum ancak yeni görünümle bağlanır.
    key(session) {
        AndroidView(
            modifier = modifier,
            factory = { context ->
                PreviewView(context).also {
                    // SurfaceView üstündeki Compose katmanlarıyla ve ekran geçişinde sorun çıkarır.
                    it.implementationMode = PreviewView.ImplementationMode.COMPATIBLE
                    it.scaleType = PreviewView.ScaleType.FILL_CENTER
                    session.attach(it)
                }
            },
        )
    }
}
