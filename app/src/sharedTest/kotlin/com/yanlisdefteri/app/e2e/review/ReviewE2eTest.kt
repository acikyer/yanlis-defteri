package com.yanlisdefteri.app.e2e.review

import android.content.Intent
import android.os.SystemClock
import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeRight
import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import com.yanlisdefteri.app.MainActivity
import com.yanlisdefteri.app.YanlisDefteriApplication
import com.yanlisdefteri.app.e2e.AppE2eTest
import com.yanlisdefteri.app.review.CARD_TAG
import com.yanlisdefteri.app.review.reminder.EXTRA_OPEN_REVIEW
import com.yanlisdefteri.app.testing.samples.SampleEntry
import com.yanlisdefteri.app.testing.samples.SampleReview
import com.yanlisdefteri.app.testing.seed.Seed
import com.yanlisdefteri.data.db.Exam
import com.yanlisdefteri.data.files.StoreFolder
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import java.io.File

private val dueTopics = listOf("Üçgenler", "Üslü İfadeler", "Olasılık", "Basınç", "Paragraf", "Mevsimler")
private const val AGE_DAYS = 40L

/** Kart modu ve süreli deneme testlerinin ortak veri ve ekran yardımcıları. */
@Suppress("TooManyFunctions")
abstract class ReviewE2eTest : AppE2eTest() {
    private var intentScenario: ActivityScenario<MainActivity>? = null

    @After
    fun closeIntentScenario() {
        intentScenario?.close()
    }

    /**
     * Bugün sırası gelen, serisi verilen sorular; listedeki ilki en gecikmiş olandır.
     * `null` seri dün eklenmiş, hiç yanıtlanmamış sorudur.
     */
    protected fun dueSamples(vararg streaks: Int?): List<SampleEntry> {
        val base = app.samples(Seed.SMALL).first()
        return streaks.mapIndexed { index, streak ->
            val late = if (streak == null) 0L else (streaks.size - 1 - index).toLong()
            val added = app.today.minusDays(if (streak == null) 1 else AGE_DAYS)
            base.copy(
                id = index + 1,
                topic = dueTopics[index],
                addedOn = added,
                askTeacher = false,
                review = SampleReview(streak ?: 0, streak ?: 0, app.today.minusDays(late), learned = false),
            )
        }
    }

    protected fun load(samples: List<SampleEntry>): List<SampleEntry> {
        runBlocking { app.reset(samples) }
        return samples
    }

    protected fun addSolution(entry: SampleEntry) {
        runBlocking {
            val bytes = app.data.files.file(stored(entry).imageFile).readBytes()
            val file = app.data.files.write(StoreFolder.SOLUTIONS, "png") { it.write(bytes) }
            check(app.data.questions.setSolution(app.ids.getValue(entry.id), file))
        }
    }

    protected fun dailyGoal(goal: Int) =
        runBlocking { app.data.settings.updatePreferences { it.copy(dailyGoal = goal) } }

    protected fun openCards() {
        launchHome()
        click("Bugün tekrar edilecek")
    }

    /** Bildirime dokunmakla aynı yol: tekrar yokken ana ekran satırı basılamaz. */
    protected fun openCardsFromNotification() = openApp { putExtra(EXTRA_OPEN_REVIEW, true) }

    /** Yaşam döngüsü ya da niyeti testin yönettiği açılış. */
    protected fun openApp(configure: Intent.() -> Unit = {}) {
        intentScenario?.close()
        val context = ApplicationProvider.getApplicationContext<YanlisDefteriApplication>()
        intentScenario = ActivityScenario.launch(Intent(context, MainActivity::class.java).apply(configure))
        compose.waitForIdle()
    }

    protected fun moveTo(state: Lifecycle.State) {
        checkNotNull(intentScenario).moveToState(state)
        compose.waitForIdle()
    }

    protected fun swipe(solved: Boolean) {
        compose.onNodeWithTag(CARD_TAG).performTouchInput { if (solved) swipeRight() else swipeLeft() }
        compose.waitForIdle()
    }

    protected fun assertState(
        entry: SampleEntry,
        streak: Int,
        dueInDays: Long?,
        learned: Boolean,
    ) {
        val row = stored(entry)
        assertEquals("Seri: ${entry.topic}", streak, row.streak)
        assertEquals("Sıradaki gün: ${entry.topic}", dueInDays?.let { app.today.plusDays(it).toEpochDay() }, row.nextDueDay)
        if (learned) assertNotNull(row.learnedAt) else assertNull(row.learnedAt)
    }

    protected fun events() = runBlocking { app.data.reviews.observeEvents().first() }

    protected fun activeExam(): Exam? = runBlocking { app.data.exams.observeActive().first() }

    protected fun remainingMillis(): Long = app.data.exams.remainingMillis(checkNotNull(activeExam()).exam)

    /** Süre hem telefonun açılış sayacında hem duvar saatinde ilerler; Robolectric ilkini kendisi atlatır. */
    protected fun passTime(millis: Long) {
        val end = System.currentTimeMillis() + millis
        SystemClock.sleep(millis)
        val left = end - System.currentTimeMillis()
        if (left > 0) Thread.sleep(left)
    }

    protected fun breakSettings(): File {
        val context = ApplicationProvider.getApplicationContext<YanlisDefteriApplication>()
        val file = File(context.filesDir, "datastore/settings.preferences_pb")
        file.parentFile?.mkdirs()
        file.writeBytes(byteArrayOf(-1, -1, -1, -1))
        return file
    }
}

internal fun ComposeTestRule.hasText(text: String) = onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()
