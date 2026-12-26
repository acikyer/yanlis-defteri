package com.yanlisdefteri.app.flow

import android.content.Intent
import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import com.yanlisdefteri.app.MainActivity
import com.yanlisdefteri.app.YanlisDefteriApplication
import com.yanlisdefteri.app.processing.work.ProcessingScheduler
import com.yanlisdefteri.data.db.QuestionEntity
import com.yanlisdefteri.data.db.QuestionStatus
import androidx.work.WorkManager
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking

/** Gerçek MainActivity'yi yalnız dokunarak kullanır; kayıtları veri katmanından okur. */
internal class FlowRobot(
    val compose: ComposeTestRule,
) {
    val application = ApplicationProvider.getApplicationContext<YanlisDefteriApplication>()
    val data by lazy { application.container.data }
    private var scenario: ActivityScenario<MainActivity>? = null
    private val before = mutableSetOf<String>()

    fun setUp() =
        runBlocking {
            application.startup.join()
            FlowDevice.prepare(application)
            data.settings.setConnection("", "")
            before += stored().map { it.id }
            check(data.questions.observeByStatus(QuestionStatus.DRAFT).first().isEmpty()) { "Önceden taslak soru var" }
        }

    fun tearDown() =
        runBlocking {
            scenario?.close()
            val work = WorkManager.getInstance(application)
            work.cancelUniqueWork(ProcessingScheduler.PROCESSING_WORK).result.get()
            work.cancelUniqueWork(ProcessingScheduler.LABEL_WORK).result.get()
            data.questions.delete(created().map { it.id })
            data.books
                .observe()
                .first()
                .filter { it.name == BOOK_NAME }
                .forEach { data.books.delete(it.id) }
            data.settings.setConnection("", "")
            FlowDevice.release()
        }

    private suspend fun stored(): List<QuestionEntity> =
        QuestionStatus.entries.flatMap { data.questions.observeByStatus(it).first() }

    /** Bu testte oluşan sorular, sayfadaki sırayla. */
    fun created(): List<QuestionEntity> =
        runBlocking { stored().filterNot { it.id in before }.sortedBy { it.recipe.crop?.top } }

    fun question(id: String): QuestionEntity = runBlocking { checkNotNull(data.questions.get(id)) }

    /** Sayfayı paylaşır, "işle"ye dokunur ve sonuç ekranına geçer. */
    fun importPage() {
        val page = twoQuestionPage(application.cacheDir)
        val intent =
            Intent(application, MainActivity::class.java)
                .setAction(Intent.ACTION_SEND)
                .setType("image/jpeg")
                .putExtra(Intent.EXTRA_STREAM, FlowDevice.share(application, page))
        scenario = ActivityScenario.launch(intent)
        tap("1 fotoğrafı işle")
        tap("Sonuçları gör")
    }

    companion object {
        const val BOOK_NAME = "Akış Deneme Kitabı"
    }
}
