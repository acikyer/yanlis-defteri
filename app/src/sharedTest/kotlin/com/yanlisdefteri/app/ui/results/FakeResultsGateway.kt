package com.yanlisdefteri.app.ui.results

import com.yanlisdefteri.core.model.PageEdge
import com.yanlisdefteri.core.model.RetakeReason
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.update
import java.time.LocalDate

@Suppress("TooManyFunctions") // ResultsGateway sözleşmesinin sahtesi.
class FakeResultsGateway(
    snapshot: ResultsSnapshot = ResultsSnapshot(),
) : ResultsGateway {
    val snapshot = MutableStateFlow(snapshot)
    val pairs = MutableStateFlow<Map<String, DuplicatePair>>(emptyMap())
    val calls = mutableListOf<String>()

    var failure: Exception? = null
    var observeFailure: Exception? = null
    var gate: CompletableDeferred<Unit>? = null

    /** Açıkken `saveAll` listeyi ancak `publishSaved` çağrılınca günceller. */
    var delaySavedList = false
    private val savedIds = mutableSetOf<String>()
    var duplicateFailure: Exception? = null

    override fun observe(): Flow<ResultsSnapshot> =
        flow {
            observeFailure?.let { throw it }
            snapshot.collect { emit(it) }
        }

    override suspend fun saveAll(
        ids: List<String>,
        keepDuplicates: Boolean,
    ) {
        run(if (keepDuplicates) "save $ids ikisi de" else "save $ids")
        savedIds += ids
        if (!delaySavedList) publishSaved()
    }

    fun publishSaved() {
        snapshot.update { current -> current.copy(drafts = current.drafts.filter { it.id !in savedIds }) }
    }

    override suspend fun keepAnyway(photoId: String) {
        run("keepAnyway $photoId")
        snapshot.update { current ->
            current.copy(
                drafts = current.drafts + draft(id = "k$photoId", lowQuality = true),
                failed = current.failed.filter { it.photoId != photoId },
            )
        }
    }

    override suspend fun retryPhoto(photoId: String) {
        run("retryPhoto $photoId")
        snapshot.update { current -> current.copy(failed = current.failed.filter { it.photoId != photoId }) }
    }

    override suspend fun discardPhoto(photoId: String) {
        run("discardPhoto $photoId")
        snapshot.update { current -> current.copy(failed = current.failed.filter { it.photoId != photoId }) }
    }

    override suspend fun discardDraft(questionId: String) {
        run("discard $questionId")
        pairs.update { it - questionId }
        snapshot.update { current -> current.copy(drafts = current.drafts.filter { it.id != questionId }) }
    }

    override suspend fun keepBoth(questionId: String) {
        run("keepBoth $questionId")
        pairs.update { it - questionId }
        snapshot.update { current ->
            current.copy(drafts = current.drafts.map { if (it.id == questionId) it.copy(duplicateOf = null) else it })
        }
    }

    override fun observeDuplicate(questionId: String): Flow<DuplicatePair?> =
        combine(pairs, MutableStateFlow(questionId)) { all, id ->
            duplicateFailure?.let { throw it }
            all[id]
        }

    override fun observeSavedDuplicate(questionId: String): Flow<DuplicatePair?> = observeDuplicate(questionId)

    override suspend fun discardSavedDuplicate(questionId: String) {
        run("discardSaved $questionId")
        pairs.update { it - questionId }
    }

    private suspend fun run(call: String) {
        calls += call
        gate?.await()
        failure?.let { throw it }
    }
}

fun draft(
    id: String,
    topic: String? = "Üçgenler",
    path: String = "/yok/$id.png",
    lowQuality: Boolean = false,
    labelPending: Boolean = false,
    duplicateOf: String? = null,
    needsCheck: Boolean = false,
) = DraftQuestion(id, id, path, topic, lowQuality, labelPending, duplicateOf, needsCheck)

fun failed(
    photoId: String,
    reason: RetakeReason? = RetakeReason.EdgeCut(PageEdge.LEFT),
    path: String = "/yok/f$photoId.png",
) = FailedPhoto(photoId, path, reason)

fun pair(
    topic: String? = "Üçgenler",
    newPath: String = "/yok/new.png",
    existingPath: String = "/yok/old.png",
    addedOn: LocalDate = LocalDate.of(2026, 12, 12),
) = DuplicatePair(newPath, existingPath, TODAY, addedOn, topic, 2, 2)

val TODAY: LocalDate = LocalDate.of(2026, 12, 26)

/** Gerçek ViewModel bugünü kullanır; geçmiş yıl her "bugün"de aynı metni verir. */
val PAST_DAY: LocalDate = LocalDate.of(2020, 12, 12)
