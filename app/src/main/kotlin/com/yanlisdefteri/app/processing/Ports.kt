package com.yanlisdefteri.app.processing

import com.yanlisdefteri.core.ai.CorrectionCheck
import com.yanlisdefteri.core.ai.PhotoAnalysis
import com.yanlisdefteri.core.edit.EditRecipe
import com.yanlisdefteri.core.edit.NormRect
import com.yanlisdefteri.core.model.RetakeReason
import com.yanlisdefteri.data.db.PhotoEntity
import com.yanlisdefteri.data.question.QuestionImage

interface PhotoEditor {
    /** Fotoğraf bir kez açılır; açılamayan dosya IOException fırlatır. */
    suspend fun open(photo: PhotoEntity): PhotoSession
}

interface PhotoSession : AutoCloseable {
    suspend fun inspect(): RetakeReason?

    suspend fun quarterTurns(): Int

    /** Motorun önerdiği çerçeveler [turns] uygulanmış görüntüde 0..1; kullanıcınınkiler çevrilmemiştir. */
    suspend fun regions(turns: Int): List<NormRect>

    /** EXIF uygulanmış, çeyrek dönüş uygulanmamış küçük kopya. */
    suspend fun analysisJpeg(): ByteArray

    suspend fun render(recipe: EditRecipe): RenderedQuestion
}

/** Kapatılana dek görüntü belleğinin sahibidir. */
interface RenderedQuestion : AutoCloseable {
    suspend fun checkJpeg(): ByteArray

    suspend fun save(): QuestionImage
}

interface VisionAssistant {
    suspend fun analyze(jpeg: ByteArray): VisionOutcome<PhotoAnalysis>

    suspend fun check(jpeg: ByteArray): VisionOutcome<CorrectionCheck>
}
