package com.yanlisdefteri.app.ui.camera

import android.net.Uri
import android.util.Log
import androidx.compose.ui.graphics.ImageBitmap
import com.yanlisdefteri.app.capture.PhotoIntake
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException

private const val TAG = "CaptureWorkers"

/** Çekimleri sıraya yazar; her ekleme bir öncekini bekler, böylece sorular çekildikleri sırayla kaydolur. */
internal class CaptureAdder(
    private val intake: PhotoIntake,
    private val scope: CoroutineScope,
    private val ioDispatcher: CoroutineDispatcher,
    private val replacesPhotoId: Long?,
) {
    private var last: Job? = null

    /** [onResult] ana iş parçacığında çağrılır; başarılıysa hata null olur ve dosya silinmiştir. */
    fun enqueue(
        file: File,
        after: Job? = null,
        onResult: (CaptureError?) -> Unit,
    ) {
        val previous = last
        last =
            scope.launch(Dispatchers.Main.immediate) {
                after?.join()
                previous?.join()
                val error = add(file)
                if (error == null) withContext(ioDispatcher) { file.delete() }
                onResult(error)
            }
    }

    @Suppress("TooGenericExceptionCaught") // Veritabanı hataları dahil her hata kullanıcıya gösterilip yeniden denenmeli.
    private suspend fun add(file: File): CaptureError? =
        try {
            val summary = intake.add(listOf(Uri.fromFile(file)), replacesPhotoId = replacesPhotoId)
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
}

/** Yavaş çözülen eski bir görsel son çekiminkinin üstüne yazmaz. */
internal class LatestThumbnail(
    private val scope: CoroutineScope,
    private val ioDispatcher: CoroutineDispatcher,
    private val load: suspend (File) -> ImageBitmap?,
    private val onImage: (ImageBitmap) -> Unit,
) {
    private var latestShot = 0

    fun show(file: File): Job {
        val shot = ++latestShot
        return scope.launch(Dispatchers.Main.immediate) {
            val image = withContext(ioDispatcher) { load(file) }
            if (image != null && shot == latestShot) onImage(image)
        }
    }
}
