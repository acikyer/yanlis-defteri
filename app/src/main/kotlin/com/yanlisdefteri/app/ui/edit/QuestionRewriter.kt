package com.yanlisdefteri.app.ui.edit

import com.yanlisdefteri.core.edit.EditRecipe
import com.yanlisdefteri.data.db.QuestionEntity
import com.yanlisdefteri.data.files.FileStore
import com.yanlisdefteri.data.question.QuestionImage
import com.yanlisdefteri.data.question.QuestionRepository
import com.yanlisdefteri.imaging.ImagingEngine
import com.yanlisdefteri.imaging.PhotoInput

/** Tam çözünürlükte çizip kayda geçirir. */
internal class QuestionRewriter(
    private val questions: QuestionRepository,
    private val files: FileStore,
    private val imaging: ImagingEngine,
    private val opener: PhotoOpener,
    private val writer: QuestionImageWriter,
    private val automatic: AutomaticRecipes,
) {
    suspend fun <T> withFullPhoto(
        originalPath: String,
        block: suspend (PhotoInput) -> T,
    ): T {
        val photo = opener.open(originalPath, null)
        return try {
            block(photo)
        } finally {
            photo.bgr.release()
        }
    }

    suspend fun replace(
        question: QuestionEntity,
        photo: PhotoInput,
        recipe: EditRecipe,
    ) {
        automatic.remember(question, questions)
        val image = imaging.render(photo, recipe, question.sourceDpi)
        val written =
            try {
                writer.write(image, recipe)
            } finally {
                image.image.release()
            }
        var stored = false
        try {
            stored = questions.replaceImage(question.id, written)
            check(stored) { "Soru silinmiş" }
        } finally {
            if (!stored) discard(question.id, written)
        }
    }

    /** Kayda geçmemiş dosyaları siler; kayıt yazıldıktan sonra çıkan hata yeni dosyalara dokunmaz. */
    private suspend fun discard(
        questionId: String,
        written: QuestionImage,
    ) {
        if (questions.get(questionId)?.imageFile != written.imageFile) {
            files.delete(listOf(written.imageFile, written.thumbFile))
        }
    }
}
