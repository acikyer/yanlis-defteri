package com.yanlisdefteri.app.ui.tagging

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.yanlisdefteri.app.processing.LabelProblem
import com.yanlisdefteri.core.curriculum.CurriculumParser
import com.yanlisdefteri.core.edit.EditRecipe
import com.yanlisdefteri.data.DataContainer
import com.yanlisdefteri.data.db.PhotoSource
import com.yanlisdefteri.data.db.QuestionEntity
import com.yanlisdefteri.data.db.TagState
import com.yanlisdefteri.data.files.StoreFolder
import com.yanlisdefteri.data.question.AiTags
import com.yanlisdefteri.data.question.NewQuestion
import com.yanlisdefteri.data.question.QuestionImage
import com.yanlisdefteri.data.question.QuestionRepository
import com.yanlisdefteri.data.queue.NewPhoto
import com.yanlisdefteri.data.settings.SettingsRepository
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.flowOf
import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import java.util.UUID

/** Her okumada ilerler; "son kullanılan" sırası belirli olsun. */
private class TickingClock : Clock() {
    private var now = Instant.parse("2026-12-20T09:00:00Z")

    override fun getZone(): ZoneId = ZoneOffset.UTC

    override fun withZone(zone: ZoneId): Clock = this

    override fun instant(): Instant = now.also { now = it.plusSeconds(1) }
}

/** Gerçek Room ve dosya deposu; her test kendi boş uygulama klasöründe başlar. */
class TaggingNotebook {
    val context: Context = ApplicationProvider.getApplicationContext()
    val data = DataContainer.create(context, TickingClock())
    val curriculum = CurriculumParser.bundled()
    val gateway = newGateway()

    fun newGateway(
        settings: SettingsRepository = data.settings,
        io: CoroutineDispatcher = Dispatchers.IO,
        questions: QuestionRepository = data.questions,
        labelProblem: LabelProblem? = null,
    ) = DataTaggingGateway(
        questions,
        data.books,
        settings,
        data.files,
        context.contentResolver,
        flowOf(curriculum),
        context.getSharedPreferences("saved_drafts", Context.MODE_PRIVATE),
        flowOf(labelProblem),
        io,
    )

    private fun file(folder: StoreFolder): String =
        data.files.write(folder, "jpg") {
            it.write(UUID.randomUUID().toString().toByteArray())
        }

    suspend fun addQuestion(
        tags: AiTags = AiTags(),
        saved: Boolean = false,
        tagState: TagState = TagState.DONE,
    ): String {
        data.photoQueue.enqueue(listOf(NewPhoto(file(StoreFolder.ORIGINALS), PhotoSource.CAMERA)))
        val photo = checkNotNull(data.photoQueue.claimNext())
        val image =
            QuestionImage(
                recipe = EditRecipe(),
                imageFile = file(StoreFolder.QUESTIONS),
                thumbFile = file(StoreFolder.THUMBS),
                widthPx = 900,
                heightPx = 600,
                textHeightPx = 30.0,
                sourceDpi = 320,
                hasColor = false,
                lowQuality = false,
                contentHash = byteArrayOf(1, 2, 3),
            )
        return data.photoQueue.complete(photo.id, listOf(NewQuestion(image, tags, tagState, saved))).single()
    }

    suspend fun question(id: String): QuestionEntity = checkNotNull(data.questions.get(id))
}
