package com.yanlisdefteri.data.question

import com.yanlisdefteri.data.NotebookStore
import com.yanlisdefteri.data.db.DuplicateDecision
import com.yanlisdefteri.data.db.QuestionEntity
import com.yanlisdefteri.data.db.TagState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext

/** Kaydı tek işlemde okuyup değiştirir; kayıt yoksa false. */
internal suspend fun NotebookStore.editQuestion(
    questionId: String,
    change: (QuestionEntity) -> QuestionEntity,
): Boolean =
    transaction {
        val row = db.questions().get(questionId)
        if (row != null) db.questions().update(change(row))
        row != null
    }

internal class RoomTagQueue(
    private val store: NotebookStore,
) : TagQueue {
    override fun observePendingTags(): Flow<List<QuestionEntity>> = store.db.questionLists().observePendingTags()

    override suspend fun applyAiTags(
        questionId: String,
        tags: AiTags,
    ): Boolean =
        store.transaction {
            val row =
                store.db
                    .questions()
                    .get(questionId)
                    ?.takeIf { it.tagState == TagState.PENDING }
            if (row != null) store.db.questions().update(row.filledWith(tags).copy(tagState = TagState.DONE))
            row != null
        }

    override suspend fun setTagState(
        questionId: String,
        state: TagState,
    ) {
        store.editQuestion(questionId) { it.copy(tagState = state) }
    }
}

internal class RoomDuplicates(
    private val store: NotebookStore,
) : Duplicates {
    override suspend fun findSimilar(
        contentHash: ByteArray,
        questionId: String,
        threshold: Double,
        similarity: (ByteArray, ByteArray) -> Double,
    ): SimilarQuestion? {
        val rows = store.db.questionLists().duplicateCandidates(questionId)
        val best =
            withContext(Dispatchers.Default) {
                rows
                    .map {
                        ensureActive()
                        it to similarity(contentHash, it.contentHash)
                    }.filter { it.second >= threshold }
                    .maxWithOrNull(compareBy({ it.first.saved }, { it.second }))
            }
        return best?.let { (row, score) ->
            store.db
                .questions()
                .get(row.id)
                ?.let { SimilarQuestion(it, score) }
        }
    }

    override suspend fun markDuplicate(
        questionId: String,
        ofId: String,
    ): Boolean =
        store.transaction {
            questionId != ofId &&
                store.db.questions().get(ofId) != null &&
                store.editQuestion(questionId) { it.copy(duplicateOfId = ofId) }
        }

    override suspend fun keepBoth(questionId: String) {
        store.editQuestion(questionId) { it.copy(duplicateDecision = DuplicateDecision.KEEP_BOTH) }
    }
}

internal class RoomFollowUps(
    private val store: NotebookStore,
) : FollowUps {
    override fun observeTeacherList(): Flow<List<QuestionEntity>> = store.db.questionLists().observeTeacherList()

    override suspend fun setAskTeacher(
        questionId: String,
        ask: Boolean,
    ) {
        store.editQuestion(questionId) { it.copy(askTeacher = ask, askedAt = it.askedAt.takeUnless { _ -> ask }) }
    }

    override suspend fun markAsked(questionId: String) {
        store.editQuestion(questionId) {
            if (it.askTeacher) it.copy(askTeacher = false, askedAt = store.now()) else it
        }
    }

    override suspend fun setSolution(
        questionId: String,
        solutionFile: String?,
    ): Boolean {
        solutionFile?.let { store.files.file(it) }
        var replaced: String? = null
        val found =
            store.editQuestion(questionId) {
                replaced = it.solutionFile.takeIf { old -> old != solutionFile }
                it.copy(solutionFile = solutionFile, solutionAddedAt = solutionFile?.let { _ -> store.now() })
            }
        store.deleteFiles(listOfNotNull(replaced))
        return found
    }
}
