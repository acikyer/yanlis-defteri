package com.yanlisdefteri.data.exam

import com.yanlisdefteri.core.model.Subject
import com.yanlisdefteri.data.db.Exam
import com.yanlisdefteri.data.db.ExamEntity
import kotlinx.coroutines.flow.Flow

/** Başlangıç kayıtta durduğu için uygulama öldürülse de deneme sürer. */
interface ExamRepository {
    fun observeAvailableCount(subject: Subject): Flow<Int>

    /** Süren deneme varsa onu döner; derste kayıtlı soru yoksa null. */
    suspend fun start(
        subject: Subject,
        questionCount: Int,
        durationSeconds: Long,
    ): Exam?

    /** Bitmemiş deneme. */
    fun observeActive(): Flow<Exam?>

    fun observe(examId: String): Flow<Exam?>

    /** Süren denemede kalan süre; duvar saati değişikliğinden aynı açılışta etkilenmez. */
    fun remainingMillis(exam: ExamEntity): Long

    /** "Bitir": süre dolmadan işaretlemeye geçer. */
    suspend fun stop(examId: String)

    /** Süresi dolan denemeyi işaretlemeye geçirir. */
    suspend fun expire()

    /** null işareti kaldırır. Yalnız işaretleme aşamasında yazar. */
    suspend fun mark(
        examId: String,
        position: Int,
        solved: Boolean?,
    )

    /** İşaretli sonuçları tekrar durumuna işler ve denemeyi kapatır; ikinci çağrı bir şey yapmaz. */
    suspend fun finish(examId: String)
}
