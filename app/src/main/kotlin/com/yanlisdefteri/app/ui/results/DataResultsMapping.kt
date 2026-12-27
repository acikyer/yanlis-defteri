package com.yanlisdefteri.app.ui.results

import com.yanlisdefteri.core.curriculum.Curriculum
import com.yanlisdefteri.core.model.RetakeReason
import com.yanlisdefteri.core.model.TagField
import com.yanlisdefteri.data.db.PhotoEntity
import com.yanlisdefteri.data.db.PhotoState
import com.yanlisdefteri.data.db.QuestionEntity
import com.yanlisdefteri.data.db.QuestionStatus
import com.yanlisdefteri.data.db.TagState
import com.yanlisdefteri.data.files.FileStore
import com.yanlisdefteri.data.queue.PhotoQueueRepository
import kotlinx.coroutines.flow.first
import java.time.Clock
import java.time.Instant
import java.time.LocalDate

internal fun FileStore.path(stored: String): String = file(stored).absolutePath

internal fun Clock.day(millis: Long): LocalDate = Instant.ofEpochMilli(millis).atZone(zone).toLocalDate()

internal fun QuestionEntity.openDuplicateId(expected: QuestionStatus = QuestionStatus.DRAFT): String? =
    duplicateOfId.takeIf { status == expected && duplicateDecision == null }

internal fun QuestionEntity.topicName(topics: Curriculum): String? = topicId?.let { topics.topic(it)?.topic?.name }

internal fun QuestionEntity.toDraft(
    topics: Curriculum,
    files: FileStore,
) = DraftQuestion(
    id = id,
    photoId = photoId,
    imagePath = files.path(thumbFile),
    topicName = topicName(topics),
    lowQuality = lowQuality,
    labelPending = tagState == TagState.PENDING,
    duplicateOf = openDuplicateId(),
    needsCheck = tagState != TagState.PENDING && TagField.SUBJECT in uncertainFields,
)

internal fun PhotoEntity.toFailed(files: FileStore) =
    FailedPhoto(
        photoId = id,
        imagePath = files.path(originalFile),
        retakeReason = if (state == PhotoState.RETAKE) retakeReason ?: RetakeReason.Unclear else null,
    )

internal suspend fun PhotoQueueRepository.problem(photoId: String): PhotoEntity? =
    observeProblems().first().firstOrNull { it.id == photoId }
