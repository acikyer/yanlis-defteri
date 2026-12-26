package com.yanlisdefteri.app.testing

import android.content.Context
import android.provider.Settings
import androidx.test.core.app.ApplicationProvider
import com.yanlisdefteri.app.ui.exam.DataExamSource
import com.yanlisdefteri.core.model.Subject
import com.yanlisdefteri.data.db.Exam
import com.yanlisdefteri.data.db.QuestionEntity
import com.yanlisdefteri.data.question.AiTags
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.robolectric.shadows.ShadowSystemClock
import java.time.Duration

/** Gerçek depoda kurulan deneme ve sonuçlarının okunması. */
class ExamScenario(
    val stored: StoredNotebook = StoredNotebook(),
) {
    val source = DataExamSource(stored.data, stored.curriculum)
    val flaky = FlakyExams(stored.data.exams)
    val exams get() = stored.data.exams
    private var startedId = ""

    fun questions(
        count: Int,
        tags: AiTags = AiTags(Subject.MATH),
    ): List<String> = runBlocking { stored.addQuestions(count, tags) }

    fun start(
        count: Int = 3,
        minutes: Int = 9,
    ): Exam {
        questions(count)
        return runBlocking { checkNotNull(exams.start(Subject.MATH, count, minutes * 60L)) }.also { startedId = it.exam.id }
    }

    fun exam(id: String = startedId): Exam = runBlocking { checkNotNull(exams.observe(id).first()) }

    fun active(): Exam? = runBlocking { exams.observeActive().first() }

    fun question(id: String): QuestionEntity = runBlocking { checkNotNull(stored.data.questions.get(id)) }

    fun reviewCount(): Int =
        runBlocking {
            stored.data.reviews
                .observeEvents()
                .first()
                .size
        }

    fun delete(vararg ids: String) = runBlocking { stored.data.questions.delete(ids.toList()) }

    /** Gerçek cihazdaki gibi: açılış sayacı bilinince süre duvar saatine bakmaz. Denemeden önce çağrılır. */
    fun countBoot() {
        val resolver = ApplicationProvider.getApplicationContext<Context>().contentResolver
        Settings.Global.putInt(resolver, Settings.Global.BOOT_COUNT, 1)
    }

    fun passBootMillis(millis: Long) {
        ShadowSystemClock.advanceBy(Duration.ofMillis(millis))
    }

    fun passSeconds(seconds: Long) {
        stored.clock.now = stored.clock.now.plusSeconds(seconds)
    }
}
