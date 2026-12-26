package com.yanlisdefteri.app.exam

import com.yanlisdefteri.core.model.Subject
import kotlinx.serialization.Serializable
import java.time.Clock

private const val MILLIS_PER_SECOND = 1000L
private const val MILLIS_PER_MINUTE = 60_000L

enum class ExamPhase { SOLVING, MARKING }

/** Yarım deneme; uygulama kapansa da bu kayıttan sürer. */
@Serializable
data class ExamSession(
    val examId: String,
    val subject: Subject,
    val questionIds: List<Long>,
    val startedAtMillis: Long,
    val durationMinutes: Int,
    val position: Int = 0,
    val marks: Map<Long, Boolean> = emptyMap(),
    val phase: ExamPhase = ExamPhase.SOLVING,
    val timeUp: Boolean = false,
    /** Sonuç veritabanına yazıldı; geriye yalnız bu kaydı silmek kaldı. */
    val recorded: Boolean = false,
) {
    val isValid: Boolean
        get() =
            examId.isNotBlank() &&
                questionIds.isNotEmpty() &&
                durationMinutes in MIN_MINUTES..MAX_MINUTES &&
                position in questionIds.indices

    /** Saat geri alınırsa kalan süre toplam süreyi aşmaz. */
    fun remainingSeconds(clock: Clock): Long {
        val total = durationMinutes * MILLIS_PER_MINUTE
        val left = (startedAtMillis + total - clock.millis()).coerceIn(0, total)
        return (left + MILLIS_PER_SECOND - 1) / MILLIS_PER_SECOND
    }

    /** Silinen sorular düşer; bulunulan soru duruyorsa konum onda kalır. */
    fun keepOnly(existing: Set<Long>): ExamSession {
        val kept = questionIds.filter { it in existing }
        val before = questionIds.take(position).count { it in existing }
        return copy(
            questionIds = kept,
            position = before.coerceIn(0, maxOf(kept.lastIndex, 0)),
            marks = marks.filterKeys { it in existing },
        )
    }
}
