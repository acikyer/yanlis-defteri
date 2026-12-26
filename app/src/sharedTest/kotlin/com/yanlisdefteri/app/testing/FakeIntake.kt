package com.yanlisdefteri.app.testing

import android.net.Uri
import com.yanlisdefteri.app.capture.IntakeSummary
import com.yanlisdefteri.app.capture.PhotoIntake
import com.yanlisdefteri.core.model.Subject
import com.yanlisdefteri.data.db.PhotoSource
import kotlinx.coroutines.CompletableDeferred
import java.io.File
import java.util.concurrent.CopyOnWriteArrayList

class FakeIntake : PhotoIntake {
    /** [contents] dosya adreslerinin çağrı anındaki içeriğidir; dosya sonradan silinebilir. */
    data class Call(
        val images: List<Uri>,
        val subject: Subject?,
        val replacesPhotoId: String?,
        val contents: List<String>,
        val requestKey: String? = null,
        val source: PhotoSource? = null,
    ) {
        val file: File get() = File(requireNotNull(images.single().path))
        val bytes: String get() = contents.single()
    }

    val calls = CopyOnWriteArrayList<Call>()

    /** Doluysa ekleme bu tamamlanana kadar bekler. */
    var gate: CompletableDeferred<Unit>? = null
    var failure: Exception? = null
    var unreadable = 0

    override suspend fun add(
        images: List<Uri>,
        source: PhotoSource,
        subject: Subject?,
        replacesPhotoId: String?,
        requestKey: String?,
    ): IntakeSummary {
        val contents =
            images.filter { it.scheme == "file" }.map { uri ->
                File(requireNotNull(uri.path)).takeIf { it.exists() }?.readText().orEmpty()
            }
        calls.add(Call(images, subject, replacesPhotoId, contents, requestKey, source))
        gate?.await()
        failure?.let { throw it }
        val added = (images.size - unreadable).coerceAtLeast(0)
        return IntakeSummary(List(added) { "photo-${it + 1}" }, unreadable)
    }
}
