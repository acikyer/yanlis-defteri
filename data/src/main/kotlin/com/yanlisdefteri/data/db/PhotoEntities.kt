package com.yanlisdefteri.data.db

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.yanlisdefteri.core.edit.NormRect
import com.yanlisdefteri.core.model.PageEdge
import com.yanlisdefteri.core.model.RetakeReason
import com.yanlisdefteri.core.model.Subject
import kotlinx.serialization.Serializable

@Serializable
@Entity(tableName = "batches")
data class BatchEntity(
    @PrimaryKey val id: String,
    val createdAt: Long,
    val finishedAt: Long? = null,
    val notifiedAt: Long? = null,
)

@Serializable
@Entity(
    tableName = "photos",
    foreignKeys = [ForeignKey(BatchEntity::class, ["id"], ["batchId"])],
    indices = [
        Index("batchId"),
        Index("state", "position"),
        Index("originalFile"),
        Index("replacesPhotoId"),
        Index("requestKey"),
    ],
)
data class PhotoEntity(
    @PrimaryKey val id: String,
    val batchId: String,
    val position: Long,
    val source: PhotoSource,
    val originalFile: String,
    val importedAt: Long,
    val subjectHint: Subject? = null,
    val state: PhotoState = PhotoState.QUEUED,
    val step: ProcessingStep = ProcessingStep.WAITING,
    val retakeCode: String? = null,
    val retakeEdge: PageEdge? = null,
    /** null ise soru çerçeveleri otomatik bulunur. */
    val regions: List<NormRect>? = null,
    /** Kullanıcının [regions] çizerken gördüğü çeyrek dönüş; null ise motor bulur. */
    val regionTurns: Int? = null,
    val forceKeep: Boolean = false,
    val attempts: Int = 0,
    val replacesPhotoId: String? = null,
    val requestKey: String? = null,
) {
    val retakeReason: RetakeReason?
        get() {
            val code = retakeCode ?: return null
            val full = if (retakeEdge == null) code else "$code:${retakeEdge.code}"
            return RetakeReason.fromCode(full)
        }
}
