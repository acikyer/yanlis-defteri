package com.yanlisdefteri.app.e2e

import android.graphics.Bitmap
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.testing.Covers
import com.yanlisdefteri.app.testing.seed.Seed
import com.yanlisdefteri.app.testing.seed.Seeded
import com.yanlisdefteri.app.testing.system.DeviceStateRule
import com.yanlisdefteri.app.testing.system.onRobolectric
import com.yanlisdefteri.core.edit.EditRecipe
import com.yanlisdefteri.core.model.RetakeReason
import com.yanlisdefteri.core.model.Subject
import com.yanlisdefteri.data.db.TagState
import com.yanlisdefteri.data.files.StoreFolder
import com.yanlisdefteri.data.question.NewQuestion
import com.yanlisdefteri.data.question.QuestionImage
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

private const val RESULTS = "Sonuçları gör"
private const val RESULTS_HINT = "Dokunup kontrol edebilirsin"
private const val TOPIC = "Çarpanlar ve Katlar"
private const val SIZE = 200

private fun DeviceStateRule.goOffline() {
    // Robolectric'te doğrulanmış ağ zaten yoktur.
    if (!onRobolectric) airplaneMode(true)
}

/** Sıra ekranlarından sonuçlara ve elle etiketlemeye geçiş. */
@RunWith(AndroidJUnit4::class)
@Seeded(Seed.EMPTY)
class QueueResultsE2eTest : QueueE2eBase() {
    @get:Rule(order = 2)
    val phone = DeviceStateRule()

    private fun claim(photoId: String) = runBlocking { assertEquals(photoId, app.data.photoQueue.claimNext()?.id) }

    private fun image(): QuestionImage {
        val bitmap = Bitmap.createBitmap(SIZE, SIZE, Bitmap.Config.ARGB_8888)
        val file = app.data.files.write(StoreFolder.QUESTIONS, "png") { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        val thumb = app.data.files.write(StoreFolder.THUMBS, "png") { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        return QuestionImage(EditRecipe(), file, thumb, SIZE, SIZE, 30.0, 300, false, false, byteArrayOf(1))
    }

    private fun finish(
        photoId: String,
        tagState: TagState = TagState.DONE,
    ): String {
        claim(photoId)
        // Çevrimdışı işlenen soru etiketi beklerken doğrudan deftere geçer.
        val question = NewQuestion(image(), tagState = tagState, saved = tagState == TagState.PENDING)
        return runBlocking {
            app.data.photoQueue
                .complete(photoId, listOf(question))
                .single()
        }
    }

    private fun row(
        number: Int,
        status: String,
    ) = compose.onNode(hasText("Fotoğraf $number") and hasText(status))

    private fun openRow(
        number: Int,
        status: String,
    ) {
        revealText("Fotoğraf $number")
        row(number, status).assert(hasClickAction()).performClick()
        compose.waitForIdle()
    }

    @Test
    @Covers("ISL-03")
    fun onlyReadyAndRetakeRowsOpenTheResults() {
        val ids = seedPhotos(6)
        val (ready, retake, failed) = ids
        val (pending, working) = ids.drop(3)
        finish(ready)
        claim(retake)
        runBlocking { app.data.photoQueue.markRetake(retake, RetakeReason.Blurry) }
        failNext(failed)
        finish(pending, TagState.PENDING)
        claim(working)
        openQueue(total = 6)

        val closed = listOf("İşlenemedi", "Kaydedildi, etiket bekliyor", "İşleniyor", "Sırada")
        val notButton = SemanticsMatcher("düğme değil") { it.config.getOrNull(SemanticsProperties.Role) != Role.Button }
        closed.forEachIndexed { index, status ->
            revealText("Fotoğraf ${index + 3}")
            row(index + 3, status).assert(!hasClickAction()).assert(notButton)
        }

        openRow(1, "Hazır")
        shown("1 soru hazır")
        shown(RESULTS_HINT)

        systemBack()
        shown(WORKING)
        openRow(2, "Yeniden çekilmeli")
        shown(RetakeReason.Blurry.title)
        shown(RetakeReason.Blurry.description)
    }

    @Test
    @Covers("ISL-04")
    fun resultsButtonAppearsOnlyWhenEveryPhotoIsDone() {
        val (first, second) = seedPhotos(2)
        openQueue(total = 2)
        absent(RESULTS)

        finish(first)
        waitText("Hazır")
        absent(RESULTS)

        finish(second)
        click(RESULTS)

        shown("2 soru hazır")
        shown(RESULTS_HINT)
    }

    private fun labelManually(questionId: String) {
        click("Elle etiketle")
        shown("Ders ve konu")
        click("Matematik")
        scrollClick(TOPIC)
        click("Tamam")
        shown("Soru bilgisi")
        compose.onNodeWithText("Kaydet").performClick()
        shown("İnternet yok, soruların kaydedildi")
        val stored = runBlocking { checkNotNull(app.data.questions.get(questionId)) }
        assertEquals(Subject.MATH, stored.subject)
        assertEquals(TOPIC, topicName(checkNotNull(stored.topicId)))
    }

    @Test
    @Covers("CEV-02")
    fun manualLabelIsWrittenToThePendingQuestion() {
        phone.goOffline()
        val (pending, _) = seedPhotos(2)
        val question = finish(pending, TagState.PENDING)
        openQueue(total = 2)
        click("İnternet yok, 1 soru etiket bekliyor")
        shown("1 soru bekliyor")

        labelManually(question)
    }

    @Test
    fun manualLabelMovesOnToTheNextUnlabelledQuestion() {
        phone.goOffline()
        val (first, second) = seedPhotos(3)
        val questions = listOf(first, second).map { finish(it, TagState.PENDING) }
        val openPending = {
            openQueue(total = 3)
            click("İnternet yok, 2 soru etiket bekliyor")
            // Liste yüklenene kadar düğme kapalıdır.
            shown("2 soru bekliyor")
        }
        openPending()

        labelManually(questions[0])
        assertEquals(null, runBlocking { app.data.questions.get(questions[1])?.subject })
        // Dönülen ekranda sayı değişmez, yeni listenin geldiği görülemez; ekran baştan açılır.
        openPending()

        labelManually(questions[1])
    }
}
