package com.yanlisdefteri.data.db

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.yanlisdefteri.core.edit.EditRecipe
import com.yanlisdefteri.core.model.Difficulty
import com.yanlisdefteri.core.model.MistakeReason
import com.yanlisdefteri.core.model.QuestionKind
import com.yanlisdefteri.core.model.Subject
import com.yanlisdefteri.core.model.TagField
import com.yanlisdefteri.core.review.ReviewSchedule
import com.yanlisdefteri.core.review.ReviewState
import kotlinx.serialization.Serializable
import java.time.LocalDate

@Serializable
@Entity(
    tableName = "questions",
    foreignKeys = [
        ForeignKey(PhotoEntity::class, ["id"], ["photoId"]),
        ForeignKey(BookEntity::class, ["id"], ["bookId"], onDelete = ForeignKey.SET_NULL),
        ForeignKey(QuestionEntity::class, ["id"], ["duplicateOfId"], onDelete = ForeignKey.SET_NULL),
    ],
    indices = [
        Index("photoId"),
        Index("bookId"),
        Index("duplicateOfId"),
        Index("status", "createdAt"),
        Index("status", "nextDueDay"),
        Index("tagState"),
        Index("subject"),
    ],
)
data class QuestionEntity(
    @PrimaryKey val id: String,
    val photoId: String,
    val status: QuestionStatus,
    val createdAt: Long,
    val savedAt: Long? = null,
    val recipe: EditRecipe,
    val imageFile: String,
    val thumbFile: String,
    val widthPx: Int,
    val heightPx: Int,
    val textHeightPx: Double,
    val sourceDpi: Int,
    val hasColor: Boolean,
    val lowQuality: Boolean = false,
    val contentHash: ByteArray,
    val duplicateOfId: String? = null,
    val duplicateDecision: DuplicateDecision? = null,
    val tagState: TagState,
    val subject: Subject? = null,
    val topicId: String? = null,
    val kind: QuestionKind? = null,
    val difficulty: Difficulty? = null,
    val uncertainFields: Set<TagField> = emptySet(),
    val bookId: String? = null,
    val testName: String? = null,
    val questionNo: Int? = null,
    val mistakeReason: MistakeReason? = null,
    val askTeacher: Boolean = false,
    val askedAt: Long? = null,
    val solutionFile: String? = null,
    val solutionAddedAt: Long? = null,
    val streak: Int = 0,
    val nextDueDay: Long? = null,
    val learnedAt: Long? = null,
    val lastSolvedDay: Long? = null,
) {
    val learned: Boolean get() = streak >= ReviewSchedule.LEARNED_STREAK

    val reviewState: ReviewState
        get() = ReviewState(streak, nextDueDay?.let(LocalDate::ofEpochDay), lastSolvedDay?.let(LocalDate::ofEpochDay))

    val files: List<String> get() = listOfNotNull(imageFile, thumbFile, solutionFile)

    // Dizi alanı içeriğiyle karşılaştırılır; yoksa Flow aynı satırı her seferinde yeni sayar.
    override fun equals(other: Any?): Boolean =
        other is QuestionEntity &&
            contentHash.contentEquals(other.contentHash) &&
            copy(contentHash = other.contentHash).toString() == other.toString()

    override fun hashCode(): Int = id.hashCode()
}
