package com.yanlisdefteri.app.ui.notebook

import com.yanlisdefteri.core.curriculum.Curriculum
import com.yanlisdefteri.core.model.Subject
import com.yanlisdefteri.data.DataContainer
import com.yanlisdefteri.data.book.BookSave
import com.yanlisdefteri.data.db.QuestionStatus
import com.yanlisdefteri.data.question.Change
import com.yanlisdefteri.data.question.QuestionPatch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn

class DataNotebookSource(
    private val data: DataContainer,
    override val curriculum: Flow<Curriculum>,
) : NotebookSource {
    override val questions: Flow<List<NotebookQuestion>> =
        combine(
            data.questions.observeByStatus(QuestionStatus.SAVED),
            data.questions.observeEntries(),
            curriculum,
        ) { rows, entries, topics ->
            val byId = rows.associateBy { it.id }
            entries.mapNotNull { entry ->
                byId[entry.id]?.let { row ->
                    NotebookQuestion(
                        entry = entry,
                        imagePath = data.files.file(row.imageFile).absolutePath,
                        topicName = entry.topicId?.let { topics.topic(it)?.topic?.name },
                        nextReviewOn = row.reviewState.nextDue,
                        askTeacher = row.askTeacher,
                    )
                }
            }
        }.distinctUntilChanged()
            .flowOn(Dispatchers.Default)

    override suspend fun applyTags(
        ids: Set<String>,
        patch: TagPatch,
    ) {
        val bookId = patch.bookName?.let { bookId(it, patch.subject) }
        data.questions.update(
            ids.toList(),
            QuestionPatch(
                subject = patch.subject?.let { Change<Subject?>(it) },
                topicId = patch.topicId?.let { Change<String?>(it) },
                bookId = bookId?.let { Change<String?>(it) },
                testName = patch.testName?.let { Change<String?>(it) },
                mistakeReason = patch.reason?.let { Change(it) },
            ),
        )
    }

    override suspend fun setAskTeacher(
        id: String,
        ask: Boolean,
    ) {
        if (ask) data.questions.setAskTeacher(id, true) else data.questions.markAsked(id)
    }

    private suspend fun bookId(
        name: String,
        subject: Subject?,
    ): String =
        when (val saved = data.books.add(name, subject)) {
            is BookSave.Saved -> saved.book.id
            is BookSave.NameTaken -> saved.existing.id
            BookSave.NotFound -> error("Kitap eklenemedi.")
        }
}
