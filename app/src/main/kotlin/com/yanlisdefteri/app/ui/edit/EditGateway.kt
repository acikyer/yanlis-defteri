package com.yanlisdefteri.app.ui.edit

/**
 * İptal edilebilir olmalı; hata durumunda istisna fırlatır.
 * Dönen görüntüler ekran boyuna küçültülmüştür (uzun kenar en çok 2048 px).
 */
interface EditGateway {
    /** Soru yoksa null. */
    suspend fun load(questionId: String): EditSource?

    suspend fun preview(
        questionId: String,
        settings: EditSettings,
    ): EditPreview

    /** Ayarları tam çözünürlükte uygulayıp kaydeder. */
    suspend fun apply(
        questionId: String,
        settings: EditSettings,
    )

    /** Fotoğraf yoksa null. */
    suspend fun loadPhoto(photoId: String): CropSource?

    /**
     * Kimlikli çerçeve o soruyu günceller, kimliksiz yeni soru açar, listede olmayan soru silinir.
     * false: fotoğrafın soruları [loadPhoto] sonrasında hazırlanmış; hiçbir şey değişmedi, yeniden yüklenmeli.
     */
    suspend fun split(
        photoId: String,
        frames: List<CropFrame>,
    ): Boolean
}
