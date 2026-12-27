package com.yanlisdefteri.app.flow

import android.content.Intent
import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.work.WorkManager
import com.yanlisdefteri.app.MainActivity
import com.yanlisdefteri.app.YanlisDefteriApplication
import com.yanlisdefteri.app.processing.work.ProcessingScheduler
import com.yanlisdefteri.data.db.QuestionEntity
import com.yanlisdefteri.data.db.QuestionStatus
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
    private val photosBefore = mutableSetOf<String>()

    fun setUp(allowNotifications: Boolean = true) =
        runBlocking {
            application.startup.join()
            FlowDevice.prepare(application, allowNotifications)
            data.settings.setConnection("", "")
            before += stored().map { it.id }
            photosBefore += photos()
            check(data.questions.observeByStatus(QuestionStatus.DRAFT).first().isEmpty()) { "Önceden taslak soru var" }
        }

    fun tearDown() {
        try {
            scenario?.close()
        } finally {
            runBlocking { cleanUp() }
        }
    }

    private suspend fun cleanUp() {
        // Kapı, süren işler bırakana kadar bekler; işlenmekte olan fotoğraf silinemez.
        application.container.processing.gate.whilePaused {
            data.questions.delete(created().map { it.id })
            (photos() - photosBefore).forEach { data.photoQueue.discard(it) }
        }
        data.books
            .observe()
            .first()
            .filter { it.name == BOOK_NAME }
            .forEach { data.books.delete(it.id) }
        data.settings.setConnection("", "")
        FlowDevice.release()
    }

    /** Beklemedeki etiket işini hemen yeniden kurar ve koşturur. */
    fun runLabeling() =
        runBlocking {
            WorkManager
                .getInstance(application)
                .cancelUniqueWork(ProcessingScheduler.LABEL_WORK)
                .result
                .get()
            application.container.processing.scheduler
                .startLabeling()
            FlowDevice.meetConstraints(application)
        }

    private suspend fun photos(): Set<String> {
        val queue = data.photoQueue
        val current = queue.observeCurrent().first()?.let { queue.observePhotos(it.batchId).first() }
        return (current.orEmpty() + queue.observeProblems().first()).map { it.id }.toSet()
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
