package com.yanlisdefteri.app.ui.results

import com.yanlisdefteri.app.processing.LabelProblem
import com.yanlisdefteri.core.curriculum.Curriculum
import com.yanlisdefteri.core.model.ReviewEvent
import com.yanlisdefteri.data.db.PhotoEntity
import com.yanlisdefteri.data.db.QuestionEntity
import com.yanlisdefteri.data.db.QuestionStatus
import com.yanlisdefteri.data.files.FileStore
import com.yanlisdefteri.data.question.QuestionRepository
import com.yanlisdefteri.data.queue.PhotoQueueRepository
import com.yanlisdefteri.data.review.ReviewRepository
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext
import java.time.Clock

// İşlevlerin çoğu ResultsGateway sözleşmesinindir.
@Suppress("LongParameterList", "TooManyFunctions")
class DataResultsGateway(
    private val questions: QuestionRepository,
    private val photoQueue: PhotoQueueRepository,
    private val reviews: ReviewRepository,
    private val files: FileStore,
    private val curriculum: Flow<Curriculum>,
    private val resubmit: PhotoResubmit,
    private val clock: Clock,
    private val labelProblem: Flow<LabelProblem?>,
    private val io: CoroutineDispatcher = Dispatchers.IO,
) : ResultsGateway {
    override fun observe(): Flow<ResultsSnapshot> =
        combine(
            questions.observeByStatus(QuestionStatus.DRAFT),
            photoQueue.observeProblems(),
            photoQueue.observeCurrent(),
            curriculum,
            labelProblem,
        ) { drafts, problems, batch, topics, reason ->
            ResultsSnapshot(
                // Depo en yeniyi önce verir; "Soru 1" ilk işlenen olmalı.
                drafts = drafts.asReversed().map { it.toDraft(topics, files) },
                failed = problems.map { it.toFailed(files) },
                processingCount = batch?.let { it.total - it.finished } ?: 0,
                labelProblem = reason,
            )
        }.distinctUntilChanged()
            .flowOn(io)

    override suspend fun saveAll(
        ids: List<String>,
        keepDuplicates: Boolean,
    ) = questions.save(ids, keepDuplicates)

    // Sıraya alma ile işlemenin başlatılması arasında iptal, fotoğrafı bekler halde bırakmasın.
    override suspend fun keepAnyway(photoId: String) {
        if (!withContext(NonCancellable) { resubmit.forceKeep(photoId) }) throw PhotoActionRejectedException()
    }

    override suspend fun retryPhoto(photoId: String) {
        if (!withContext(NonCancellable) { resubmit.retry(photoId) }) throw PhotoActionRejectedException()
    }

    override suspend fun discardPhoto(photoId: String) =
        withContext(io) {
            var photo = photoQueue.problem(photoId)
            // Zincir yarıda kesilirse eski kötü çekim listede kalır.
            withContext(NonCancellable) {
                if (!photoQueue.discard(photoId)) throw PhotoActionRejectedException()
                // Silinmezse yerini aldığı eski kötü çekim listeye geri gelir.
                while (photo != null) {
                    photo = photo?.replacesPhotoId?.let { photoQueue.problem(it) }
                    photo?.let { photoQueue.discard(it.id) }
                }
            }
        }

    override suspend fun discardDraft(questionId: String) {
        // Bu arada deftere girmiş soru buradan silinmez.
        if (questions.get(questionId)?.status == QuestionStatus.DRAFT) questions.delete(listOf(questionId))
    }

    override suspend fun keepBoth(questionId: String) = questions.keepBoth(questionId)

    override suspend fun discardSavedDuplicate(questionId: String) {
        if (questions.get(questionId)?.openDuplicateId(QuestionStatus.SAVED) != null) questions.delete(listOf(questionId))
    }

    override fun observeDuplicate(questionId: String): Flow<DuplicatePair?> = duplicate(questionId, QuestionStatus.DRAFT)

    override fun observeSavedDuplicate(questionId: String): Flow<DuplicatePair?> = duplicate(questionId, QuestionStatus.SAVED)

    @OptIn(ExperimentalCoroutinesApi::class)
    private fun duplicate(
        questionId: String,
        status: QuestionStatus,
    ): Flow<DuplicatePair?> =
        questions
            .observe(questionId)
            .flatMapLatest { question ->
                val twinId = question?.openDuplicateId(status)
                if (question == null || twinId == null) flowOf(null) else pair(question, twinId)
            }.distinctUntilChanged()
            .flowOn(io)

    private fun pair(
        question: QuestionEntity,
        twinId: String,
    ): Flow<DuplicatePair?> =
        combine(questions.observe(twinId), curriculum, reviews.observeEvents()) { twin, topics, events ->
            twin?.let { duplicatePair(question, it, topics, events) }
        }

    private fun duplicatePair(
        question: QuestionEntity,
        twin: QuestionEntity,
        topics: Curriculum,
        events: List<ReviewEvent>,
    ): DuplicatePair {
        val answers = events.filter { it.entryId == twin.id }
        return DuplicatePair(
            newImagePath = files.path(question.imageFile),
            existingImagePath = files.path(twin.imageFile),
            newAddedOn = clock.day(question.createdAt),
            existingAddedOn = clock.day(twin.createdAt),
            topicName = twin.topicName(topics),
            reviewCount = answers.size,
            failedCount = answers.count { !it.solved },
            existingIsDraft = twin.status == QuestionStatus.DRAFT,
        )
    }
}
