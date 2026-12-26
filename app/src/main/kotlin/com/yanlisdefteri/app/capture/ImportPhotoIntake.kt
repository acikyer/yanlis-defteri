package com.yanlisdefteri.app.capture

import android.net.Uri
import android.util.Log
import com.yanlisdefteri.app.processing.intake.ImportService
import com.yanlisdefteri.core.model.Subject
import com.yanlisdefteri.data.db.PhotoSource
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException

private const val TAG = "ImportPhotoIntake"

/** Ekleme ekranlarını [ImportService]'e bağlar; anahtarlı istekleri yalnız bir kez sıraya alır. */
class ImportPhotoIntake(
    private val importer: () -> ImportService,
    ledgerFile: File,
    private val io: CoroutineDispatcher = Dispatchers.IO,
) : PhotoIntake {
    private val ledger = IntakeLedger(ledgerFile)
    private val keyed = Mutex()

    // Diske yazılamayan anahtar bu süreç boyunca burada tutulur.
    private val unwritten = mutableMapOf<String, IntakeSummary>()

    override suspend fun add(
        images: List<Uri>,
        source: PhotoSource,
        subject: Subject?,
        replacesPhotoId: String?,
        requestKey: String?,
    ): IntakeSummary {
        if (requestKey == null) return import(images, source, subject, replacesPhotoId)
        return keyed.withLock {
            // Sıraya giren fotoğrafın anahtarı iptal yüzünden yazılmadan kalmasın.
            withContext(NonCancellable + io) {
                unwritten[requestKey]
                    ?: ledger.find(requestKey)
                    ?: import(images, source, subject, replacesPhotoId).also { remember(requestKey, it) }
            }
        }
    }

    private suspend fun import(
        images: List<Uri>,
        source: PhotoSource,
        subject: Subject?,
        replacesPhotoId: String?,
    ): IntakeSummary {
        // İşlem hattı ilk kullanımda kurulur; kurulum ana iş parçacığında olmasın.
        val service = withContext(io) { importer() }
        val summary = service.importImages(images, subject, source, replacesPhotoId)
        return IntakeSummary(summary.photoIds, summary.unreadableCount)
    }

    private fun remember(
        key: String,
        summary: IntakeSummary,
    ) {
        if (summary.photoIds.isEmpty()) return
        try {
            ledger.put(key, summary)
        } catch (e: IOException) {
            // Fotoğraf sıraya girdi; hata dönmek aynı çekimi ikinci kez ekletir.
            Log.w(TAG, "İstek anahtarı yazılamadı", e)
            unwritten[key] = summary
        }
    }
}
