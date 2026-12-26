package com.yanlisdefteri.app.testing

import androidx.test.core.app.ApplicationProvider
import com.yanlisdefteri.app.CurriculumSource
import com.yanlisdefteri.core.edit.EditRecipe
import com.yanlisdefteri.data.DataContainer
import com.yanlisdefteri.data.db.PhotoSource
import com.yanlisdefteri.data.files.StoreFolder
import com.yanlisdefteri.data.question.AiTags
import com.yanlisdefteri.data.question.NewQuestion
import com.yanlisdefteri.data.question.QuestionImage
import com.yanlisdefteri.data.queue.NewPhoto
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import java.io.File
import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset

private const val WAIT_MS = 10_000L

class MutableClock(
    @Volatile var now: Instant = Instant.parse("2026-12-25T09:00:00Z"),
) : Clock() {
    override fun getZone(): ZoneId = ZoneOffset.UTC

    override fun withZone(zone: ZoneId): Clock = this

    override fun instant(): Instant = now
}

/** Gerçek Room ve dosya deposu; Robolectric her teste ayrı uygulama klasörü verir. */
class StoredNotebook(
    val clock: MutableClock = MutableClock(),
    val data: DataContainer = DataContainer.create(ApplicationProvider.getApplicationContext(), clock),
) {
    val curriculum = CurriculumSource(data.settings.settings, data.files::file).curriculum

    private fun file(folder: StoreFolder): String = data.files.write(folder, "jpg") { it.write(1) }

    suspend fun enqueue(count: Int): List<String> =
        data.photoQueue.enqueue(List(count) { NewPhoto(file(StoreFolder.ORIGINALS), PhotoSource.CAMERA) })

    suspend fun addQuestions(
        count: Int = 1,
        tags: AiTags = AiTags(),
        saved: Boolean = true,
    ): List<String> {
        enqueue(1)
        val photo = checkNotNull(data.photoQueue.claimNext())
        val questions =
            List(count) {
                val image =
                    QuestionImage(
                        recipe = EditRecipe(),
                        imageFile = file(StoreFolder.QUESTIONS),
                        thumbFile = file(StoreFolder.THUMBS),
                        widthPx = 900,
                        heightPx = 600,
                        textHeightPx = 30.0,
                        sourceDpi = 300,
                        hasColor = false,
                        lowQuality = false,
                        contentHash = byteArrayOf(1),
                    )
                NewQuestion(image, tags, saved = saved)
            }
        return data.photoQueue.complete(photo.id, questions)
    }

    fun exists(path: String) = File(path).isFile
}

/** Room akışı koşulu sağlayan ilk değeri verene kadar bekler. */
fun <T> Flow<T>.await(condition: (T) -> Boolean): T = runBlocking { withTimeout(WAIT_MS) { first(condition) } }
