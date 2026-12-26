package com.yanlisdefteri.app.ui.notebook

import com.yanlisdefteri.core.curriculum.Curriculum
import com.yanlisdefteri.core.model.MistakeReason
import com.yanlisdefteri.core.model.NotebookEntry
import com.yanlisdefteri.core.model.Subject
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate

data class NotebookQuestion(
    val entry: NotebookEntry,
    val imagePath: String,
    val topicName: String?,
    val nextReviewOn: LocalDate?,
    val askTeacher: Boolean,
) {
    val id: String get() = entry.id
    val subject: Subject? get() = entry.subject
    val topicId: String? get() = entry.topicId
    val bookName: String? get() = entry.book.ifEmpty { null }
    val testName: String? get() = entry.test.ifEmpty { null }
    val reason: MistakeReason? get() = entry.mistakeReason
    val addedOn: LocalDate get() = entry.createdOn
    val learned: Boolean get() = entry.learned
}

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
    /** En yeni önce. */
    val questions: Flow<List<NotebookQuestion>>
    val curriculum: Flow<Curriculum>

    /** Etiketler tek işlemde yazılır, yeni kitap önce ayrı eklenir; ders değişir ve konu verilmezse eski konu silinir. */
    suspend fun applyTags(
        ids: Set<String>,
        patch: TagPatch,
    )

    suspend fun setAskTeacher(
        id: String,
        ask: Boolean,
    )
}
