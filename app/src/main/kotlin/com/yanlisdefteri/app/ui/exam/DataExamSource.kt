package com.yanlisdefteri.app.ui.exam

import com.yanlisdefteri.app.exam.ExamQuestion
import com.yanlisdefteri.app.exam.ExamSource
import com.yanlisdefteri.core.curriculum.Curriculum
import com.yanlisdefteri.data.DataContainer
import com.yanlisdefteri.data.db.QuestionStatus
import com.yanlisdefteri.data.exam.ExamRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn

class DataExamSource(
    private val data: DataContainer,
    curriculum: Flow<Curriculum>,
) : ExamSource {
    override val exams: ExamRepository get() = data.exams

    override val questions: Flow<Map<String, ExamQuestion>> =
        combine(data.questions.observeByStatus(QuestionStatus.SAVED), curriculum) { rows, topics ->
            rows.associate { row ->
                val topic = row.topicId?.let { topics.topic(it)?.topic?.name }
                row.id to ExamQuestion(row.id, topic ?: row.subject?.shortName, data.files.file(row.imageFile))
            }
        }.distinctUntilChanged()
            .flowOn(Dispatchers.Default)
}
