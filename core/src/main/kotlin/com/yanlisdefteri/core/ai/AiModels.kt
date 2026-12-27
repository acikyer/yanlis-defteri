package com.yanlisdefteri.core.ai

import com.yanlisdefteri.core.edit.EditRecipe
import com.yanlisdefteri.core.edit.NormPoint
import com.yanlisdefteri.core.edit.NormRect
import com.yanlisdefteri.core.geometry.QuarterTurn
import com.yanlisdefteri.core.model.Difficulty
import com.yanlisdefteri.core.model.QuestionKind
import com.yanlisdefteri.core.model.RetakeReason
import com.yanlisdefteri.core.model.Subject
import com.yanlisdefteri.core.model.TagField

/** Dönüş saat yönünde; null "söylenmedi" demektir; [corners] bu dönüş uygulanmış görüntüde. */
data class EditCommands(
    val quarterTurns: Int? = null,
    val fineRotation: Double = 0.0,
    val shadow: Int? = null,
    val contrast: Int? = null,
    val sharpness: Int? = null,
    val corners: List<NormPoint>? = null,
) {
    /** İlk analiz; [questionBox] için [AiQuestion.box] verilir; ince eğikliği motor kendisi alır. */
    fun applyTo(
        recipe: EditRecipe,
        questionBox: NormRect? = null,
    ): EditRecipe {
        val turns = quarterTurns ?: recipe.quarterTurns
        val fromRecipe = turns - recipe.quarterTurns
        val fromPhoto = turns - (quarterTurns ?: 0)
        // elle çizilen kırpma yapay zekâ kutusuyla ezilmez
        val hint = questionBox?.takeUnless { recipe.cropExact }
        val crop =
            hint?.let { QuarterTurn.box(it, fromPhoto) }
                ?: recipe.crop?.let { QuarterTurn.box(it, fromRecipe) }
        // motor köşe varken kırpmayı yok sayar; köşe yalnız kırpma yoksa yazılır
        val page = corners?.takeIf { crop == null }?.let { QuarterTurn.corners(it, fromPhoto) }
        val kept = recipe.corners?.takeIf { hint == null }?.let { QuarterTurn.corners(it, fromRecipe) }
        return recipe.copy(
            quarterTurns = turns,
            crop = crop,
            corners = page ?: kept,
            shadow = shadow ?: recipe.shadow,
            contrast = contrast ?: recipe.contrast,
            sharpness = sharpness ?: recipe.sharpness,
        )
    }

    /** Kontrol turu: komutlar düzeltilmiş görsele göredir ve reçetenin üstüne eklenir. */
    fun refine(recipe: EditRecipe): EditRecipe {
        val extra = quarterTurns ?: 0
        val standard = EditRecipe()
        // yan yatık görselde ölçülen ince açı çeyrek dönüşten sonra geçerli değildir
        val tilt = if (extra % 2 != 0) 0.0 else (recipe.fineRotation + fineRotation).coerceIn(-MAX_FINE, MAX_FINE)
        return recipe.copy(
            quarterTurns = Math.floorMod(recipe.quarterTurns + extra, QUARTERS),
            fineRotation = tilt,
            crop = recipe.crop?.let { QuarterTurn.box(it, extra) },
            corners = recipe.corners?.let { QuarterTurn.corners(it, extra) },
            shadow = adjusted(recipe.shadow, shadow, standard.shadow),
            contrast = adjusted(recipe.contrast, contrast, standard.contrast),
            sharpness = adjusted(recipe.sharpness, sharpness, standard.sharpness),
        )
    }

    private fun adjusted(
        current: Int,
        level: Int?,
        standard: Int,
    ): Int = if (level == null) current else (current + level - standard).coerceIn(0, MAX_LEVEL)

    private companion object {
        const val QUARTERS = 4
        const val MAX_FINE = 45.0
        const val MAX_LEVEL = 100
    }
}

data class AiQuestion(
    /** Öğrencinin çekmek istediği soru; kenardan giren komşular false. */
    val main: Boolean,
    val number: Int?,
    /** Komutlardaki çeyrek dönüş uygulanmış görüntüde 0..1; geçersiz kutu null. */
    val box: NormRect?,
    val complete: Boolean,
    val missing: String?,
    val visibleOptions: List<String>,
    val subject: Subject?,
    val topicId: String?,
    val kind: QuestionKind?,
    val difficulty: Difficulty?,
    /** Alan başına 0..100. */
    val confidence: Map<TagField, Int>,
) {
    fun isCertain(field: TagField): Boolean = isCertain(field, confidence[field])

    val uncertainFields: Set<TagField> get() = TagField.entries.filterNot(::isCertain).toSet()

    companion object {
        const val CERTAIN_FROM = 70

        // yarı silik numara 75 güvenle yanlış okundu; doğru okunanlar 90 ve üstüydü
        const val NUMBER_CERTAIN_FROM = 90

        fun isCertain(
            field: TagField,
            confidence: Int?,
        ): Boolean = (confidence ?: 0) >= if (field == TagField.NUMBER) NUMBER_CERTAIN_FROM else CERTAIN_FROM
    }
}

data class PhotoAnalysis(
    val questions: List<AiQuestion>,
    val commands: EditCommands,
    val retake: RetakeReason?,
) {
    // ana sorular tamken el ya da kesik kenar yalnız komşu soruyu ilgilendirir
    val blockingRetake: RetakeReason?
        get() = retake.takeUnless { mainQuestionsComplete && (it == RetakeReason.HandCovering || it is RetakeReason.EdgeCut) }

    private val mainQuestionsComplete: Boolean
        get() = questions.filter { it.main }.let { main -> main.isNotEmpty() && main.all { it.complete } }
}

/** [ok] true ise [commands] boştur; değilse [EditCommands.refine] ile uygulanır. */
data class CorrectionCheck(
    val ok: Boolean,
    val commands: EditCommands,
)
