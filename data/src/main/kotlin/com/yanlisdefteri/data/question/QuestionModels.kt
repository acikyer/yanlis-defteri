package com.yanlisdefteri.data.question

import com.yanlisdefteri.core.edit.EditRecipe
import com.yanlisdefteri.core.model.Difficulty
import com.yanlisdefteri.core.model.MistakeReason
import com.yanlisdefteri.core.model.QuestionKind
import com.yanlisdefteri.core.model.Subject
import com.yanlisdefteri.core.model.TagField
import com.yanlisdefteri.core.review.ReviewSchedule
import com.yanlisdefteri.data.db.PhotoEntity
import com.yanlisdefteri.data.db.QuestionEntity
import com.yanlisdefteri.data.db.QuestionStatus
import com.yanlisdefteri.data.db.TagState
import java.time.LocalDate
import java.util.UUID

/** Görüntü motorunun bir soru için ürettiği dosyalar ve ölçüler. */
data class QuestionImage(
    val recipe: EditRecipe,
    val imageFile: String,
    val thumbFile: String,
    val widthPx: Int,
    val heightPx: Int,
    val textHeightPx: Double,
    val sourceDpi: Int,
    val hasColor: Boolean,
    val lowQuality: Boolean,
    val contentHash: ByteArray,
)

/** Yapay zekânın doldurduğu etiketler. */
data class AiTags(
    val subject: Subject? = null,
    val topicId: String? = null,
    val kind: QuestionKind? = null,
    val difficulty: Difficulty? = null,
    val questionNo: Int? = null,
    val uncertain: Set<TagField> = emptySet(),
)

class NewQuestion(
    val image: QuestionImage,
    val tags: AiTags = AiTags(),
    val tagState: TagState = TagState.DONE,
    /** Çevrimdışı işlenen soru doğrudan deftere geçer. */
    val saved: Boolean = false,
)

/** Alanı değiştirmek için sarmalanır; sarmalanmayan alan olduğu gibi kalır, null değer alanı boşaltır. */
data class Change<T>(
    val value: T,
)

data class QuestionPatch(
    val subject: Change<Subject?>? = null,
    val topicId: Change<String?>? = null,
    val kind: Change<QuestionKind?>? = null,
    val difficulty: Change<Difficulty?>? = null,
    val bookId: Change<String?>? = null,
    val testName: Change<String?>? = null,
    val questionNo: Change<Int?>? = null,
    val mistakeReason: Change<MistakeReason?>? = null,
)

private fun <T> Change<T>?.or(current: T): T = if (this == null) current else value

internal fun QuestionEntity.patched(patch: QuestionPatch): QuestionEntity {
    val newSubject = patch.subject.or(subject)
    // Konu derse bağlıdır: ders değişip konu verilmediyse eski dersin konusu kalamaz.
    val keptTopic = topicId.takeIf { newSubject == subject }
    val confirmed =
        listOfNotNull(
            patch.subject?.let { TagField.SUBJECT },
            patch.topicId?.let { TagField.TOPIC },
            patch.kind?.let { TagField.KIND },
            patch.difficulty?.let { TagField.DIFFICULTY },
            patch.questionNo?.let { TagField.NUMBER },
        )
    return copy(
        subject = newSubject,
        topicId = patch.topicId.or(keptTopic),
        kind = patch.kind.or(kind),
        difficulty = patch.difficulty.or(difficulty),
        bookId = patch.bookId.or(bookId),
        testName = patch.testName.or(testName),
        questionNo = patch.questionNo.or(questionNo),
        mistakeReason = patch.mistakeReason.or(mistakeReason),
        uncertainFields = uncertainFields - confirmed.toSet(),
    )
}

/** Kullanıcının verdiği değerler korunur; yalnız boş alanlar doldurulur. */
internal fun QuestionEntity.filledWith(tags: AiTags): QuestionEntity {
    val sameSubject = subject == null || tags.subject == null || subject == tags.subject
    val offered =
        mapOf(
            TagField.SUBJECT to (subject == null && tags.subject != null),
            TagField.TOPIC to (topicId == null && tags.topicId != null && sameSubject),
            TagField.KIND to (kind == null && tags.kind != null),
            TagField.DIFFICULTY to (difficulty == null && tags.difficulty != null),
            TagField.NUMBER to (questionNo == null && tags.questionNo != null),
        )
    val filled = offered.filterValues { it }.keys
    return copy(
        subject = subject ?: tags.subject,
        topicId = topicId ?: tags.topicId.takeIf { sameSubject },
        kind = kind ?: tags.kind,
        difficulty = difficulty ?: tags.difficulty,
        questionNo = questionNo ?: tags.questionNo,
        uncertainFields = uncertainFields + checksFor(tags, filled),
    )
}

private fun QuestionEntity.checksFor(
    tags: AiTags,
    filled: Set<TagField>,
): List<TagField> {
    // Ders belli olup konu tanınmadıysa boş konu da kontrol ister.
    val unknownTopic = (subject ?: tags.subject) != null && topicId == null && tags.topicId == null
    return tags.uncertain.filter { it in filled || (it == TagField.TOPIC && unknownTopic) }
}

internal fun QuestionEntity.savedOn(
    at: Long,
    day: LocalDate,
): QuestionEntity {
    val state = ReviewSchedule.initial(day)
    return copy(status = QuestionStatus.SAVED, savedAt = at, streak = state.streak, nextDueDay = state.nextDue?.toEpochDay())
}

internal fun NewQuestion.toEntity(
    photo: PhotoEntity,
    at: Long,
    day: LocalDate,
): QuestionEntity {
    val draft =
        QuestionEntity(
            id = UUID.randomUUID().toString(),
            photoId = photo.id,
            status = QuestionStatus.DRAFT,
            createdAt = at,
            recipe = image.recipe,
            imageFile = image.imageFile,
            thumbFile = image.thumbFile,
            widthPx = image.widthPx,
            heightPx = image.heightPx,
            textHeightPx = image.textHeightPx,
            sourceDpi = image.sourceDpi,
            hasColor = image.hasColor,
            lowQuality = image.lowQuality || photo.forceKeep,
            contentHash = image.contentHash,
            tagState = tagState,
            subject = photo.subjectHint,
        ).filledWith(tags)
    return if (saved) draft.savedOn(at, day) else draft
}
