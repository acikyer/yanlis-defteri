package com.yanlisdefteri.data.db

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.yanlisdefteri.core.model.Subject
import kotlinx.serialization.Serializable

@Serializable
@Entity(tableName = "books", indices = [Index("nameKey", unique = true)])
data class BookEntity(
    @PrimaryKey val id: String,
    val name: String,
    /** Türkçe harf kurallarıyla sadeleştirilmiş ad; aynı kitabın iki kez eklenmesini engeller. */
    val nameKey: String,
    val subject: Subject? = null,
    val colorIndex: Int,
    val lastUsedAt: Long,
)

@Serializable
@Entity(
    tableName = "reviews",
    foreignKeys = [ForeignKey(QuestionEntity::class, ["id"], ["questionId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("questionId"), Index("day")],
)
data class ReviewEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val questionId: String,
    val at: Long,
    val day: Long,
    val solved: Boolean,
    val source: ReviewSource,
)

@Serializable
@Entity(tableName = "exams", indices = [Index("state")])
data class ExamEntity(
    @PrimaryKey val id: String,
    val subject: Subject,
    val questionCount: Int,
    val durationSeconds: Long,
    val startedAt: Long,
    val endsAt: Long,
    val state: ExamState,
    /** Başlangıçta cihaz açılışından beri geçen süre; yalnız [bootCount] aynıyken anlamlıdır. */
    val startedElapsed: Long = 0,
    val bootCount: Int = UNKNOWN_BOOT,
) {
    companion object {
        const val UNKNOWN_BOOT = -1
    }
}

@Serializable
@Entity(
    tableName = "exam_items",
    primaryKeys = ["examId", "position"],
    foreignKeys = [
        ForeignKey(ExamEntity::class, ["id"], ["examId"], onDelete = ForeignKey.CASCADE),
        ForeignKey(QuestionEntity::class, ["id"], ["questionId"], onDelete = ForeignKey.CASCADE),
    ],
    indices = [Index("questionId")],
)
data class ExamItemEntity(
    val examId: String,
    val position: Int,
    val questionId: String,
    /** null: henüz işaretlenmedi. */
    val solved: Boolean? = null,
)
