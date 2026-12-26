package com.yanlisdefteri.data.review

import com.yanlisdefteri.core.review.ReviewSchedule
import com.yanlisdefteri.data.NotebookStore
import com.yanlisdefteri.data.db.QuestionEntity
import com.yanlisdefteri.data.db.QuestionStatus
import com.yanlisdefteri.data.db.ReviewEntity
import com.yanlisdefteri.data.db.ReviewSource

/** Durum ve olayı birlikte yazar; açık bir veritabanı işleminin içinden çağrılır. */
internal suspend fun NotebookStore.recordReview(
    questionId: String,
    solved: Boolean,
    source: ReviewSource,
): QuestionEntity? {
    val row = db.questions().get(questionId)?.takeIf { it.status == QuestionStatus.SAVED } ?: return null
    val today = today()
    // Aynı gün ikinci "çözdüm" (çift dokunma, kart sonrası karekod) aralığı yeniden uzatmaz.
    val repeated = solved && row.lastSolvedDay == today.toEpochDay()
    val state = if (repeated) row.reviewState else ReviewSchedule.answer(row.reviewState, solved, today)
    val updated =
        row.copy(
            streak = state.streak,
            nextDueDay = state.nextDue?.toEpochDay(),
            learnedAt = if (state.learned) row.learnedAt ?: now() else null,
            lastSolvedDay = if (solved) today.toEpochDay() else null,
        )
    db.questions().update(updated)
    db.reviews().insert(ReviewEntity(questionId = row.id, at = now(), day = today.toEpochDay(), solved = solved, source = source))
    return updated
}
