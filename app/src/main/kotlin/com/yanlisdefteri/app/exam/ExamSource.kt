package com.yanlisdefteri.app.exam

import com.yanlisdefteri.data.exam.ExamRepository
import kotlinx.coroutines.flow.Flow
import java.io.File

data class ExamQuestion(
    val questionId: String,
    /** Konusu da dersi de olmayan soruda null. */
    val topicName: String?,
    val image: File,
)

interface ExamSource {
    val exams: ExamRepository

    /** Kayıtlı sorular, kimliğe göre. */
    val questions: Flow<Map<String, ExamQuestion>>
}
