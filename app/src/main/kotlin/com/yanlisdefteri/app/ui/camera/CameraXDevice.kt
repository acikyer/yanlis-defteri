package com.yanlisdefteri.app.ui.camera

import android.annotation.SuppressLint
import android.content.Context
import android.util.Log
import android.util.Size
import android.view.MotionEvent
import android.view.OrientationEventListener
import android.view.ScaleGestureDetector
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.CameraState
import androidx.camera.core.FocusMeteringAction
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.core.resolutionselector.AspectRatioStrategy
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.lifecycle.awaitInstance
import androidx.camera.view.PreviewView
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
import com.yanlisdefteri.app.camera.FrameAnalyzer
import com.yanlisdefteri.app.camera.FrameReport
import com.yanlisdefteri.app.camera.LumaPlane
import com.yanlisdefteri.app.camera.surfaceRotationFor
import kotlinx.coroutines.CancellationException
import java.io.File
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

private const val JPEG_QUALITY = 97
private const val ANALYSIS_WIDTH = 640
private const val ANALYSIS_HEIGHT = 480
private const val DEFAULT_LONG_SIDE = 4000

private val fourByThree = AspectRatioStrategy.RATIO_4_3_FALLBACK_AUTO_STRATEGY

class CameraXDevice(
    private val context: Context,
) : CameraDevice {
    private val preview =
        Preview
            .Builder()
            .setResolutionSelector(ResolutionSelector.Builder().setAspectRatioStrategy(fourByThree).build())
            .build()
    private val capture =
        ImageCapture
            .Builder()
            .setCaptureMode(ImageCapture.CAPTURE_MODE_MAXIMIZE_QUALITY)
            .setJpegQuality(JPEG_QUALITY)
            .setResolutionSelector(
                ResolutionSelector
                    .Builder()
                    .setAspectRatioStrategy(fourByThree)
                    .setResolutionStrategy(ResolutionStrategy.HIGHEST_AVAILABLE_STRATEGY)
                    .build(),
            ).build()
    private val analysis =
        ImageAnalysis
            .Builder()
            .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
            .setResolutionSelector(
                ResolutionSelector
                    .Builder()
                    .setAspectRatioStrategy(fourByThree)
                    .setResolutionStrategy(
                        ResolutionStrategy(
                            Size(ANALYSIS_WIDTH, ANALYSIS_HEIGHT),
                            ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER,
                        ),
                    ).build(),
            ).build()
    private val analyzer = FrameAnalyzer()
    private var luma = ByteArray(0)
    private var camera: Camera? by mutableStateOf(null)
    private var executor: ExecutorService? = null

    @Composable
    override fun Preview(
        torchOn: Boolean,
        onStatus: (CameraStatus) -> Unit,
        onFrame: (FrameReport) -> Unit,
        modifier: Modifier,
    ) {
        val owner = LocalLifecycleOwner.current
        val previewView = remember { PreviewView(context).apply { scaleType = PreviewView.ScaleType.FILL_CENTER } }
        val status = rememberUpdatedState(onStatus)
        val frames = rememberUpdatedState(onFrame)
        DisposableEffect(owner) {
            val orientation = orientationListener(previewView)
            orientation.enable()
            onDispose {
                orientation.disable()
                unbind()
            }
        }
        val torch = rememberUpdatedState(torchOn)
        LaunchedEffect(owner) { bind(owner, previewView, { torch.value }, { status.value(it) }, { frames.value(it) }) }
        val bound = camera
        LaunchedEffect(bound, torchOn) { bound?.cameraControl?.enableTorch(torchOn) }
        AndroidView(factory = { previewView.also(::enableGestures) }, modifier = modifier)
    }

    override fun takePhoto(
        target: File,
        onResult: (saved: Boolean) -> Unit,
    ) {
        capture.takePicture(
            ImageCapture.OutputFileOptions.Builder(target).build(),
            ContextCompat.getMainExecutor(context),
            object : ImageCapture.OnImageSavedCallback {
                override fun onImageSaved(outputFileResults: ImageCapture.OutputFileResults) = onResult(true)

                override fun onError(exception: ImageCaptureException) = onResult(false)
            },
        )
    }

    @Suppress("TooGenericExceptionCaught") // CameraX başlatma hataları farklı türlerde gelir; hepsi ekranda gösterilir.
    private suspend fun bind(
        owner: LifecycleOwner,
        previewView: PreviewView,
        torchWanted: () -> Boolean,
        onStatus: (CameraStatus) -> Unit,
        onFrame: (FrameReport) -> Unit,
    ) {
        onStatus(CameraStatus.Starting)
        try {
            val provider = ProcessCameraProvider.awaitInstance(context)
            if (!provider.hasCamera(CameraSelector.DEFAULT_BACK_CAMERA)) {
                onStatus(CameraStatus.Failed(CameraError.MISSING))
                return
            }
            preview.surfaceProvider = previewView.surfaceProvider
            analysis.setAnalyzer(analysisExecutor()) { image -> analyze(image, onFrame) }
            provider.unbindAll()
            val bound = provider.bindToLifecycle(owner, CameraSelector.DEFAULT_BACK_CAMERA, preview, capture, analysis)
            camera = bound
            bound.cameraInfo.cameraState.observe(owner) {
                // Arka plandan dönünce kamera yeniden açılır ve ışık sönük gelir.
                applyTorchOnOpen(it.type, torchWanted(), bound.cameraControl::enableTorch)
                onStatus(statusOf(it, bound.cameraInfo.hasFlashUnit()))
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w("CameraXDevice", "Kamera bağlanamadı", e)
            onStatus(CameraStatus.Failed(CameraError.FAILED))
        }
    }

    private fun analysisExecutor(): ExecutorService =
        executor?.takeUnless { it.isShutdown } ?: Executors.newSingleThreadExecutor().also { executor = it }

    private fun unbind() {
        analysis.clearAnalyzer()
        executor?.shutdown()
        if (camera != null) ProcessCameraProvider.getInstance(context).get().unbind(preview, capture, analysis)
        camera = null
    }

    private fun analyze(
        image: ImageProxy,
        onFrame: (FrameReport) -> Unit,
    ) {
        image.use {
            val plane = it.planes[0]
            val buffer = plane.buffer
            if (luma.size < buffer.remaining()) luma = ByteArray(buffer.remaining())
            buffer.get(luma, 0, buffer.remaining())
            val size = capture.resolutionInfo?.resolution
            val longSide = size?.let { full -> maxOf(full.width, full.height) } ?: DEFAULT_LONG_SIDE
            onFrame(
                analyzer.analyze(
                    LumaPlane(luma, it.width, it.height, plane.rowStride, it.imageInfo.rotationDegrees),
                    longSide,
                ),
            )
        }
    }

    private fun orientationListener(previewView: PreviewView) =
        object : OrientationEventListener(context) {
            override fun onOrientationChanged(orientation: Int) {
                surfaceRotationFor(orientation)?.let { capture.targetRotation = it }
                // 180 derecelik dönüş ekranı yeniden kurmaz; önizleme ve analiz yönü burada tazelenir.
                previewView.display?.let {
                    preview.targetRotation = it.rotation
                    analysis.targetRotation = it.rotation
                }
            }
        }

    @SuppressLint("ClickableViewAccessibility") // Dokunarak odak görsel bir yardımcıdır; kamera zaten kendisi odaklanır.
    private fun enableGestures(previewView: PreviewView) {
        var pinched = false
        val pinch =
            ScaleGestureDetector(
                context,
                object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
                    override fun onScale(detector: ScaleGestureDetector): Boolean {
                        pinched = true
                        zoomBy(detector.scaleFactor)
                        return true
                    }
                },
            )
        previewView.setOnTouchListener { _, event ->
            pinch.onTouchEvent(event)
            if (event.actionMasked == MotionEvent.ACTION_DOWN) pinched = false
            if (event.actionMasked == MotionEvent.ACTION_UP && !pinched) focus(previewView, event.x, event.y)
            true
        }
    }

    private fun zoomBy(factor: Float) {
        val bound = camera ?: return
        val zoom = bound.cameraInfo.zoomState.value ?: return
        val ratio = (zoom.zoomRatio * factor).coerceIn(zoom.minZoomRatio, zoom.maxZoomRatio)
        bound.cameraControl.setZoomRatio(ratio)
    }

    private fun focus(
        previewView: PreviewView,
        x: Float,
        y: Float,
    ) {
        val point = previewView.meteringPointFactory.createPoint(x, y)
        camera?.cameraControl?.startFocusAndMetering(FocusMeteringAction.Builder(point).build())
    }
}

internal fun applyTorchOnOpen(
    type: CameraState.Type,
    wanted: Boolean,
    enable: (Boolean) -> Unit,
) {
    if (type == CameraState.Type.OPEN) enable(wanted)
}

internal fun statusOf(
    state: CameraState,
    hasFlash: Boolean,
): CameraStatus {
    val error = state.error
    return when {
        error != null && error.code in busyCodes -> CameraStatus.Failed(CameraError.IN_USE)
        error != null && error.type == CameraState.ErrorType.CRITICAL -> CameraStatus.Failed(CameraError.FAILED)
        state.type == CameraState.Type.OPEN -> CameraStatus.Ready(hasFlash)
        else -> CameraStatus.Starting
    }
}

private val busyCodes = setOf(CameraState.ERROR_CAMERA_IN_USE, CameraState.ERROR_MAX_CAMERAS_IN_USE)

@Composable
fun rememberCameraXDevice(): CameraDevice {
    val context = LocalContext.current
    return remember(context) { CameraXDevice(context) }
}
