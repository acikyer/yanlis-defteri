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

/**
 * [regions] EXIF uygulanmış ama çeyrek dönüş UYGULANMAMIŞ fotoğrafın 0..1 koordinatlarındadır;
 * alan taraf kendi yönüne `QuarterTurn.box(region, turns)` ile çevirir.
 */
interface PhotoRequeue {
    /** Sorusu olmayan fotoğrafı bu çerçevelerle yeniden işler; yapamazsa false. */
    suspend fun reprocess(
        photoId: String,
        regions: List<NormRect>,
    ): Boolean

    /**
     * Var olan sorulara dokunmadan yeni soru çerçeveleri ekler; fotoğraf DONE durumundan çıkmalıdır.
     * Ya hep ya hiç: hata fırlatırsa hiçbir çerçeve eklenmemiştir.
     */
    suspend fun addRegions(
        photoId: String,
        regions: List<NormRect>,
    )
}
