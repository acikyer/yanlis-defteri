package com.yanlisdefteri.data.question

import com.yanlisdefteri.core.model.NotebookEntry
import com.yanlisdefteri.data.db.QuestionEntity
import com.yanlisdefteri.data.db.QuestionStatus
import com.yanlisdefteri.data.db.TagState
import kotlinx.coroutines.flow.Flow

data class SimilarQuestion(
    val question: QuestionEntity,
    val score: Double,
)

interface TagQueue {
    /** Etiketi bağlantı bekleyen sorular. */
    fun observePendingTags(): Flow<List<QuestionEntity>>

    /** Yalnız etiket bekleyen soruda boş alanları doldurur. */
    suspend fun applyAiTags(
        questionId: String,
        tags: AiTags,
    ): Boolean

    suspend fun setTagState(
        questionId: String,
        state: TagState,
    )
}

interface Duplicates {
    /**
     * Başka fotoğraflardan, [threshold] ve üzeri en benzer soru; [similarity] görüntü motorundan gelir.
     * Adaylar kayıtlı sorular ve [questionId]'den önce eklenmiş taslaklardır; kayıtlı eş taslaktan önce gelir.
     */
    suspend fun findSimilar(
        contentHash: ByteArray,
        questionId: String,
        threshold: Double,
        similarity: (ByteArray, ByteArray) -> Double,
    ): SimilarQuestion?

    /** İki sorudan biri yoksa yazmaz, false döner. */
    suspend fun markDuplicate(
        questionId: String,
        ofId: String,
    ): Boolean

    /** "Farklı soru, ikisi de kalsın". */
    suspend fun keepBoth(questionId: String)
}

interface FollowUps {
    fun observeTeacherList(): Flow<List<QuestionEntity>>

    suspend fun setAskTeacher(
        questionId: String,
        ask: Boolean,
    )

    /** "Soruldu": listeden çıkar ve tarihi saklar. */
    suspend fun markAsked(questionId: String)

    /** Eski çözüm dosyası silinir; null çözümü kaldırır. */
    suspend fun setSolution(
        questionId: String,
        solutionFile: String?,
    ): Boolean
}

interface QuestionRepository :
    TagQueue,
    Duplicates,
    FollowUps {
    fun observe(questionId: String): Flow<QuestionEntity?>

    fun observeByStatus(status: QuestionStatus): Flow<List<QuestionEntity>>

    fun observeBatch(batchId: String): Flow<List<QuestionEntity>>

    /** Süzme, arama, konu haritası, kitap ve karne hesaplarının girdisi; yalnız kayıtlı sorular. */
    fun observeEntries(): Flow<List<NotebookEntry>>

    suspend fun get(questionId: String): QuestionEntity?

    /** [keepDuplicates]: aynı soru uyarısı taşıyanlara "ikisi de kalsın" kararı da yazılır. */
    suspend fun save(
        questionIds: List<String>,
        keepDuplicates: Boolean = false,
    )

    /** Tek ve toplu etiketleme: yalnız [patch] içinde verilen alanlar değişir. Kitap silinmişse yazmaz, false döner. */
    suspend fun update(
        questionIds: List<String>,
        patch: QuestionPatch,
    ): Boolean

    /** Kullanıcının elle ayarladığı görüntüyü yazar; yerini aldığı dosyaları siler. */
    suspend fun replaceImage(
        questionId: String,
        image: QuestionImage,
    ): Boolean

    /** Soruyla birlikte dosyaları ve tekrar kayıtları; son sorusu giden fotoğrafın orijinali de silinir. */
    suspend fun delete(questionIds: List<String>)
}
