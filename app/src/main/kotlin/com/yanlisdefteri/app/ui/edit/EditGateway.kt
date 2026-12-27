package com.yanlisdefteri.app.ui.edit

/** İptal edilebilir, hatada istisna fırlatır; dönen görüntülerin uzun kenarı en çok 2048 px. */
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

    /** Kimlikli çerçeve günceller, kimliksiz ekler, eksik olan silinir; false: bayat, hiçbir şey yazılmadı. */
    suspend fun split(
        photoId: String,
        frames: List<CropFrame>,
    ): Boolean
}
