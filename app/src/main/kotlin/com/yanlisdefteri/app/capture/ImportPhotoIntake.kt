package com.yanlisdefteri.app.capture

import android.net.Uri
import com.yanlisdefteri.app.processing.intake.ImportService
import com.yanlisdefteri.core.model.Subject
import com.yanlisdefteri.data.db.PhotoSource
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Ekleme ekranlarını [ImportService]'e bağlar. */
class ImportPhotoIntake(
    private val importer: () -> ImportService,
    private val io: CoroutineDispatcher = Dispatchers.IO,
) : PhotoIntake {
    override suspend fun add(
        images: List<Uri>,
        source: PhotoSource,
        subject: Subject?,
        replacesPhotoId: String?,
        requestKey: String?,
    ): IntakeSummary {
        // İşlem hattı ilk kullanımda kurulur; kurulum ana iş parçacığında olmasın.
        val service = withContext(io) { importer() }
        val summary = service.importImages(images, subject, source, replacesPhotoId, requestKey)
        return IntakeSummary(summary.photoIds, summary.unreadableCount)
    }
}
