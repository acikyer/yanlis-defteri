package com.yanlisdefteri.data.question

import com.yanlisdefteri.core.model.NotebookEntry
import com.yanlisdefteri.core.review.ReviewSchedule
import com.yanlisdefteri.data.NotebookStore
import com.yanlisdefteri.data.db.EntryRow
import com.yanlisdefteri.data.db.PhotoState
import com.yanlisdefteri.data.db.QuestionEntity
import com.yanlisdefteri.data.db.QuestionStatus
import com.yanlisdefteri.data.queue.removePhotoIfUnused
import com.yanlisdefteri.data.queue.settleBatches
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

internal class RoomQuestionRepository(
    private val store: NotebookStore,
) : QuestionRepository,
    TagQueue by RoomTagQueue(store),
    Duplicates by RoomDuplicates(store),
    FollowUps by RoomFollowUps(store) {
    private val questions = store.db.questions()
    private val lists = store.db.questionLists()

    override fun observe(questionId: String): Flow<QuestionEntity?> = questions.observe(questionId)

    override fun observeByStatus(status: QuestionStatus): Flow<List<QuestionEntity>> = lists.observeByStatus(status)

    override fun observeBatch(batchId: String): Flow<List<QuestionEntity>> = lists.observeBatch(batchId)

    override fun observeEntries(): Flow<List<NotebookEntry>> = lists.observeEntries().map { rows -> rows.map(::entry) }

    override suspend fun get(questionId: String): QuestionEntity? = questions.get(questionId)

    override suspend fun save(questionIds: List<String>) =
        store.transaction {
            for (id in questionIds) {
                val row = questions.get(id)?.takeIf { it.status == QuestionStatus.DRAFT } ?: continue
                questions.update(row.savedOn(store.now(), store.today()))
            }
        }

    override suspend fun update(
        questionIds: List<String>,
        patch: QuestionPatch,
    ) = store.transaction {
        questionIds.forEach { id -> store.editQuestion(id) { it.patched(patch) } }
        patch.bookId?.value?.let { store.db.books().touch(it, store.now()) } ?: Unit
    }

    override suspend fun replaceImage(
        questionId: String,
        image: QuestionImage,
    ): Boolean {
        listOf(image.imageFile, image.thumbFile).forEach { store.files.file(it) }
        var replaced = emptyList<String>()
        val found =
            store.editQuestion(questionId) {
                replaced = listOf(it.imageFile, it.thumbFile) - setOf(image.imageFile, image.thumbFile)
                it.copy(
                    recipe = image.recipe,
                    imageFile = image.imageFile,
                    thumbFile = image.thumbFile,
                    widthPx = image.widthPx,
                    heightPx = image.heightPx,
                    textHeightPx = image.textHeightPx,
                    sourceDpi = image.sourceDpi,
                    hasColor = image.hasColor,
                    lowQuality = image.lowQuality,
                    contentHash = image.contentHash,
                )
            }
        store.deleteFiles(replaced)
        return found
    }

    override suspend fun delete(questionIds: List<String>) {
        val removed = mutableListOf<String>()
        store.transaction {
            val rows = questionIds.mapNotNull { questions.get(it) }
            rows.forEach {
                questions.delete(it.id)
                removed += it.files
            }
            for (photoId in rows.map { it.photoId }.distinct()) {
                val photo =
                    store.db
                        .photos()
                        .get(photoId)
                        ?.takeIf { it.state == PhotoState.DONE } ?: continue
                removed += store.removePhotoIfUnused(photo)
            }
            store.settleBatches()
        }
        store.deleteFiles(removed)
    }

    private fun entry(row: EntryRow) =
        NotebookEntry(
            id = row.id,
            createdOn = store.dayOf(row.createdAt),
            subject = row.subject,
            topicId = row.topicId,
            book = row.book.orEmpty(),
            test = row.testName.orEmpty(),
            mistakeReason = row.mistakeReason,
            learned = row.streak >= ReviewSchedule.LEARNED_STREAK,
        )
}
