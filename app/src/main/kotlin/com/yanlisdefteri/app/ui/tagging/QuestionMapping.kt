package com.yanlisdefteri.app.ui.tagging

import com.yanlisdefteri.core.model.TagField
import com.yanlisdefteri.data.db.QuestionEntity
import com.yanlisdefteri.data.db.QuestionStatus
import com.yanlisdefteri.data.db.TagState
import com.yanlisdefteri.data.files.FileStore
import com.yanlisdefteri.data.question.Change
import com.yanlisdefteri.data.question.QuestionPatch
import java.time.LocalDate

internal fun QuestionEntity.toInfo(
    files: FileStore,
    savedByUser: Boolean,
    duplicateInNotebook: Boolean,
): QuestionInfo {
    val labelled = subject != null || topicId != null || kind != null || difficulty != null
    return QuestionInfo(
        imagePath = files.file(imageFile).path,
        tags =
            QuestionTags(
                subject = subject,
                topicId = topicId,
                type = kind,
                difficulty = difficulty,
                bookId = bookId,
                test = testName.orEmpty(),
                questionNumber = questionNo?.toString().orEmpty(),
                mistakeReason = mistakeReason,
            ),
        needsReview = uncertainFields.map { it.toInfoField() }.toSet(),
        taggedByAi = tagState == TagState.DONE && labelled,
        labelPending = tagState == TagState.PENDING,
        reviewStatus = reviewStatus(),
        askTeacher = askTeacher,
        solutionPath = solutionFile?.let { files.file(it).path },
        lowQuality = lowQuality,
        isNew = status == QuestionStatus.DRAFT && !savedByUser,
        duplicateInNotebook = duplicateInNotebook,
    )
}

private fun QuestionEntity.reviewStatus(): ReviewStatus? =
    when {
        status != QuestionStatus.SAVED -> null
        learned -> ReviewStatus.Learned
        else -> nextDueDay?.let { ReviewStatus.NextReview(LocalDate.ofEpochDay(it)) }
    }

private fun TagField.toInfoField(): InfoField =
    when (this) {
        TagField.SUBJECT -> InfoField.SUBJECT
        TagField.TOPIC -> InfoField.TOPIC
        TagField.KIND -> InfoField.TYPE
        TagField.DIFFICULTY -> InfoField.DIFFICULTY
        TagField.NUMBER -> InfoField.QUESTION_NUMBER
    }

/** Yalnız [touched] alanlar değişir; gerisi kayıtta olduğu gibi kalır. */
internal fun QuestionTags.toPatch(touched: Set<InfoField>): QuestionPatch {
    fun <T> change(
        field: InfoField,
        value: T,
    ): Change<T>? = if (field in touched) Change(value) else null
    return QuestionPatch(
        subject = change(InfoField.SUBJECT, subject),
        topicId = change(InfoField.TOPIC, topicId),
        kind = change(InfoField.TYPE, type),
        difficulty = change(InfoField.DIFFICULTY, difficulty),
        bookId = change(InfoField.BOOK, bookId),
        testName = change(InfoField.TEST, test.ifBlank { null }),
        questionNo = change(InfoField.QUESTION_NUMBER, questionNumber.toIntOrNull()),
        mistakeReason = change(InfoField.MISTAKE_REASON, mistakeReason),
    )
}
