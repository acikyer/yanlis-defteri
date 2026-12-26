package com.yanlisdefteri.app.capture

import android.net.Uri
import com.yanlisdefteri.core.model.Subject

data class IntakeSummary(
    val photoIds: List<Long>,
    val unreadableCount: Int,
)

/** Görselleri uygulama klasörüne kopyalayıp işlem sırasına yazar; dönünce kaynak dosyalar silinebilir. */
interface PhotoIntake {
    suspend fun add(
        images: List<Uri>,
        subject: Subject? = null,
        replacesPhotoId: Long? = null,
    ): IntakeSummary
}
