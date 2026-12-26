package com.yanlisdefteri.app.capture

import android.net.Uri
import com.yanlisdefteri.core.model.Subject

data class IntakeSummary(
    val photoIds: List<String>,
    val unreadableCount: Int,
)

/** Görselleri uygulama klasörüne kopyalayıp işlem sırasına yazar; dönünce kaynak dosyalar silinebilir. */
interface PhotoIntake {
    /** Aynı [requestKey] ile ikinci çağrı yeni kayıt açmaz, ilk çağrının kimliklerini döndürür. */
    suspend fun add(
        images: List<Uri>,
        subject: Subject? = null,
        replacesPhotoId: String? = null,
        requestKey: String? = null,
    ): IntakeSummary
}
