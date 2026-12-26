package com.yanlisdefteri.app.ui.edit

import com.yanlisdefteri.core.edit.EditRecipe
import com.yanlisdefteri.core.edit.NormRect
import com.yanlisdefteri.data.question.QuestionImage
import com.yanlisdefteri.imaging.PhotoInput
import com.yanlisdefteri.imaging.ProcessedImage

fun interface PhotoLookup {
    /** Depodaki göreli orijinal dosya yolu; fotoğraf yoksa null. */
    suspend fun originalFile(photoId: String): String?
}

fun interface PhotoOpener {
    /** [originalPath] mutlak yoldur. EXIF uygulanmış görüntü; [maxEdge] verilirse küçültülür. Mat'ı çağıran bırakır. */
    suspend fun open(
        originalPath: String,
        maxEdge: Int?,
    ): PhotoInput
}

fun interface QuestionImageWriter {
    /** Soru ve küçük resim dosyalarını yazar; [image] çağıranındır, saklanmaz. */
    suspend fun write(
        image: ProcessedImage,
        recipe: EditRecipe,
    ): QuestionImage
}

/** [regions] EXIF uygulanmış, çeyrek dönüşsüz 0..1 koordinattır; [turns] kullanıcının ekranda gördüğü yöndür. */
interface PhotoRequeue {
    /** Sorusu olmayan fotoğrafı bu çerçevelerle yeniden işler; yapamazsa false. */
    suspend fun reprocess(
        photoId: String,
        regions: List<NormRect>,
        turns: Int,
    ): Boolean

    /** Eski sorulara dokunmadan ekler; ya hep ya hiç: hatada çerçeve eklenmez. */
    suspend fun addRegions(
        photoId: String,
        regions: List<NormRect>,
        turns: Int,
    )
}
