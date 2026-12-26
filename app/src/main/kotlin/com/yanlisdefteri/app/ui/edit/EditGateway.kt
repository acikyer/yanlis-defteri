package com.yanlisdefteri.app.ui.edit

/**
 * İptal edilebilir olmalı; hata durumunda istisna fırlatır.
 * Dönen görüntüler ekran boyuna küçültülmüştür (uzun kenar en çok 2048 px).
 */
interface EditGateway {
    /** Soru yoksa null. */
    suspend fun load(questionId: Long): EditSource?

    suspend fun preview(
        questionId: Long,
        settings: EditSettings,
    ): EditPreview

    /** Ayarları tam çözünürlükte uygulayıp kaydeder. */
    suspend fun apply(
        questionId: Long,
        settings: EditSettings,
    )

    /** Fotoğraf yoksa null. */
    suspend fun loadPhoto(photoId: Long): CropSource?

    /** Kimlikli çerçeve o soruyu günceller, kimliksiz yeni soru açar, listede olmayan soru silinir. */
    suspend fun split(
        photoId: Long,
        frames: List<CropFrame>,
    )
}
