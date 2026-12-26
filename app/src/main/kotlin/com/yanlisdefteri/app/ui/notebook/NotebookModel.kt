package com.yanlisdefteri.app.ui.notebook

import com.yanlisdefteri.core.model.Subject
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate

enum class MistakeReason { MISSING_KNOWLEDGE, CALCULATION, CARELESSNESS, MISUNDERSTANDING, TIME }

data class NotebookQuestion(
    val id: Long,
    val imagePath: String,
    val subject: Subject,
    val topicId: String?,
    val topicName: String?,
    val bookName: String?,
    val testName: String?,
    val reason: MistakeReason?,
    val addedOn: LocalDate,
    val nextReviewOn: LocalDate?,
    val learned: Boolean,
    val askTeacher: Boolean,
)

data class NotebookTopic(
    val id: String,
    val name: String,
)

/** Boş (null) alana dokunulmaz. */
data class TagPatch(
    val subject: Subject? = null,
    val topicId: String? = null,
    val bookName: String? = null,
    val testName: String? = null,
    val reason: MistakeReason? = null,
) {
    val isEmpty: Boolean get() = this == TagPatch()
}

interface NotebookSource {
    val questions: Flow<List<NotebookQuestion>>
    val topics: Map<Subject, List<NotebookTopic>>

    /** Hepsini tek işlemde yazar; ders değişen ve `topicId` verilmeyen sorunun eski konusu silinir. */
    suspend fun applyTags(
        ids: Set<Long>,
        patch: TagPatch,
    )

    suspend fun setAskTeacher(
        id: Long,
        ask: Boolean,
    )
}
