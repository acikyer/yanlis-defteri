package com.yanlisdefteri.data.question

import com.yanlisdefteri.core.model.NotebookEntry
import com.yanlisdefteri.core.review.ReviewSchedule
import com.yanlisdefteri.core.text.TestName
import com.yanlisdefteri.data.NotebookStore
import com.yanlisdefteri.data.db.DuplicateDecision
import com.yanlisdefteri.data.db.EntryRow
import com.yanlisdefteri.data.db.PhotoState
import com.yanlisdefteri.data.db.QuestionEntity
import com.yanlisdefteri.data.db.QuestionFeaturesEntity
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

    override fun observeEntries(): Flow<List<NotebookEntry>> = lists.observeEntries().map { rows -> rows.map { store.entry(it) } }

    override suspend fun get(questionId: String): QuestionEntity? = questions.get(questionId)

    override suspend fun save(
        questionIds: List<String>,
        keepDuplicates: Boolean,
    ) = store.transaction {
        for (id in questionIds) {
            val row = questions.get(id)?.takeIf { it.status == QuestionStatus.DRAFT } ?: continue
            val saved = row.savedOn(store.now(), store.today())
            val warned = keepDuplicates && saved.duplicateOfId != null
            questions.update(if (warned) saved.copy(duplicateDecision = DuplicateDecision.KEEP_BOTH) else saved)
        }
    }

    override suspend fun update(
        questionIds: List<String>,
        patch: QuestionPatch,
    ): Boolean =
        store.transaction {
            val bookId = patch.bookId?.value
            if (bookId != null && store.db.books().get(bookId) == null) return@transaction false
            val renames = patch.testName != null || patch.bookId != null
            val edited = questionIds.toSet()
            val otherNames = mutableMapOf<String?, List<String>>()
            for (id in questionIds) {
                val patched = (questions.get(id) ?: continue).patched(patch)
                val name = patched.testName
                if (!renames || name == null) {
                    questions.update(patched)
                } else {
                    // SQLite değişken sınırı yüzünden hariç tutma sorguda yapılmaz.
                    val others = otherNames.getOrPut(patched.bookId) { otherTestNames(patched.bookId, edited) }
                    questions.update(patched.copy(testName = TestName.canonical(name, others)))
                }
            }
            bookId?.let { store.db.books().touch(it, store.now()) }
            true
        }

    private suspend fun otherTestNames(
        bookId: String?,
        edited: Set<String>,
    ): List<String> = lists.testNames(bookId).filterNot { it.id in edited }.map { it.testName }

    override suspend fun replaceImage(
        questionId: String,
        image: QuestionImage,
    ): Boolean {
        listOf(image.imageFile, image.thumbFile).forEach { store.files.file(it) }
        var replaced = emptyList<String>()
        val found =
            store.transaction {
                val row = questions.get(questionId) ?: return@transaction false
                val forced =
                    store.db
                        .photos()
                        .get(row.photoId)
                        ?.forceKeep == true
                replaced = listOf(row.imageFile, row.thumbFile) - setOf(image.imageFile, image.thumbFile)
                questions.update(
                    row.copy(
                        recipe = image.recipe,
                        imageFile = image.imageFile,
                        thumbFile = image.thumbFile,
                        widthPx = image.widthPx,
                        heightPx = image.heightPx,
                        textHeightPx = image.textHeightPx,
                        sourceDpi = image.sourceDpi,
                        hasColor = image.hasColor,
                        lowQuality = image.lowQuality || forced,
                    ),
                )
                questions.putFeatures(listOf(QuestionFeaturesEntity(questionId, image.contentHash)))
                true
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
}

private fun NotebookStore.entry(row: EntryRow) =
    NotebookEntry(
        id = row.id,
        createdOn = dayOf(row.createdAt),
        subject = row.subject,
        topicId = row.topicId,
        book = row.book.orEmpty(),
        test = row.testName.orEmpty(),
        mistakeReason = row.mistakeReason,
        learned = row.streak >= ReviewSchedule.LEARNED_STREAK,
    )
