package com.yanlisdefteri.app.processing

import com.yanlisdefteri.core.ai.AiQuestion
import com.yanlisdefteri.core.ai.EditCommands
import com.yanlisdefteri.core.ai.PhotoAnalysis
import com.yanlisdefteri.core.edit.EditRecipe
import com.yanlisdefteri.core.edit.NormRect
import com.yanlisdefteri.core.geometry.QuarterTurn
import com.yanlisdefteri.data.db.PhotoEntity

private const val MIN_OVERLAP = 0.3
private const val LARGE_FRAME = 0.8

/** İşlenecek reçete; [question] etiketlerin geldiği yapay zekâ kaydıdır, [check] bütün etiketleri onaya bırakır. */
internal data class PlannedQuestion(
    val recipe: EditRecipe,
    val question: AiQuestion?,
    val check: Boolean = false,
)

// Kullanıcının çizmediği, neredeyse bütün kareyi kaplayan çerçeve soruyu ayıramamış olabilir.
internal val EditRecipe.unsureFrame: Boolean
    get() = !cropExact && crop?.let { area(it) >= LARGE_FRAME } == true

/** Kullanıcının zorladığı ya da çerçevesini çizdiği fotoğraf yeniden çekime düşmez. */
internal val PhotoEntity.mustKeep: Boolean
    get() = forceKeep || regions != null

/** Boş liste "soru bulunamadı" demektir. */
internal suspend fun planQuestions(
    session: PhotoSession,
    photo: PhotoEntity,
    analysis: PhotoAnalysis?,
): List<PlannedQuestion> {
    val regions = photo.regions.orEmpty()
    if (regions.isNotEmpty()) {
        val turns = photo.regionTurns ?: session.quarterTurns()
        return fromUserRegions(EditRecipe(quarterTurns = turns), regions, analysis)
    }
    val base = EditRecipe(quarterTurns = session.quarterTurns())
    val boxed =
        analysis?.questions.orEmpty().mapNotNull { question ->
            val box = question.box.takeIf { question.main }
            box?.let { PlannedQuestion(checkNotNull(analysis).commands.applyTo(base, it), question) }
        }
    return boxed.ifEmpty { fromEngineRegions(session, photo, base, analysis) }
}

private suspend fun fromEngineRegions(
    session: PhotoSession,
    photo: PhotoEntity,
    base: EditRecipe,
    analysis: PhotoAnalysis?,
): List<PlannedQuestion> {
    val whole = analysis?.commands?.applyTo(base) ?: base
    val frames = session.regions(whole.quarterTurns)
    if (frames.isEmpty()) {
        return if (photo.mustKeep) listOf(PlannedQuestion(whole, null)) else emptyList()
    }
    // Kutusuz tek ana soru, motorun tek çerçevesiyle aynı sorudur.
    val unboxed =
        analysis
            ?.questions
            .orEmpty()
            .singleOrNull { it.main }
            .takeIf { frames.size == 1 }
    return frames.map {
        val recipe = whole.copy(crop = it, corners = null)
        PlannedQuestion(recipe, unboxed, check = recipe.unsureFrame)
    }
}

private fun fromUserRegions(
    base: EditRecipe,
    regions: List<NormRect>,
    analysis: PhotoAnalysis?,
): List<PlannedQuestion> {
    // Kullanıcı çerçevesi çevrilmemiş fotoğraftadır; reçete ve eşleme [base] yönündeki düzlemi kullanır.
    val commands = analysis?.commands ?: EditCommands()
    val toEngine = base.quarterTurns - (commands.quarterTurns ?: 0)
    val tone = EditCommands(shadow = commands.shadow, contrast = commands.contrast, sharpness = commands.sharpness)
    return regions.map { region ->
        val crop = QuarterTurn.box(region, base.quarterTurns)
        val match =
            analysis
                ?.questions
                .orEmpty()
                .mapNotNull { question ->
                    question.box?.let { question to overlap(crop, QuarterTurn.box(it, toEngine)) }
                }.filter { it.second >= MIN_OVERLAP }
                .maxByOrNull { it.second }
        PlannedQuestion(tone.applyTo(base.copy(crop = crop, cropExact = true)), match?.first)
    }
}

/** Kesişimin birleşime oranı. */
internal fun overlap(
    a: NormRect,
    b: NormRect,
): Double {
    val width = minOf(a.right, b.right) - maxOf(a.left, b.left)
    val height = minOf(a.bottom, b.bottom) - maxOf(a.top, b.top)
    if (width <= 0 || height <= 0) return 0.0
    val shared = width * height
    return shared / (area(a) + area(b) - shared)
}

private fun area(rect: NormRect): Double = (rect.right - rect.left) * (rect.bottom - rect.top)
