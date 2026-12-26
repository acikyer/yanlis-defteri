package com.yanlisdefteri.app.ui.results

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.update
import java.time.LocalDate

class FakeResultsGateway(
    snapshot: ResultsSnapshot = ResultsSnapshot(),
) : ResultsGateway {
    val snapshot = MutableStateFlow(snapshot)
    val pairs = MutableStateFlow<Map<Long, DuplicatePair>>(emptyMap())
    val calls = mutableListOf<String>()

    var failure: Exception? = null
    var observeFailure: Exception? = null
    var gate: CompletableDeferred<Unit>? = null

    /** Açıkken `saveAll` listeyi ancak `publishSaved` çağrılınca günceller. */
    var delaySavedList = false
    private val savedIds = mutableSetOf<Long>()
    var duplicateFailure: Exception? = null

    override fun observe(): Flow<ResultsSnapshot> =
        flow {
            observeFailure?.let { throw it }
            snapshot.collect { emit(it) }
        }

    override suspend fun saveAll(ids: List<Long>) {
        run("save $ids")
        savedIds += ids
        if (!delaySavedList) publishSaved()
    }

    fun publishSaved() {
        snapshot.update { current -> current.copy(drafts = current.drafts.filter { it.id !in savedIds }) }
    }

    override suspend fun keepAnyway(photoId: Long) {
        run("keepAnyway $photoId")
        snapshot.update { current ->
            current.copy(
                drafts = current.drafts + draft(id = 100 + photoId, lowQuality = true),
                failed = current.failed.filter { it.photoId != photoId },
            )
        }
    }

    override suspend fun discardDraft(questionId: Long) {
        run("discard $questionId")
        pairs.update { it - questionId }
        snapshot.update { current -> current.copy(drafts = current.drafts.filter { it.id != questionId }) }
    }

    override suspend fun keepBoth(questionId: Long) {
        run("keepBoth $questionId")
        pairs.update { it - questionId }
        snapshot.update { current ->
            current.copy(drafts = current.drafts.map { if (it.id == questionId) it.copy(duplicateOf = null) else it })
        }
    }

    override fun observeDuplicate(questionId: Long): Flow<DuplicatePair?> =
        combine(pairs, MutableStateFlow(questionId)) { all, id ->
            duplicateFailure?.let { throw it }
            all[id]
        }

    private suspend fun run(call: String) {
        calls += call
        gate?.await()
        failure?.let { throw it }
    }
}

fun draft(
    id: Long,
    topic: String? = "Üçgenler",
    path: String = "/yok/$id.png",
    lowQuality: Boolean = false,
    labelPending: Boolean = false,
    duplicateOf: Long? = null,
) = DraftQuestion(id, id, path, topic, lowQuality, labelPending, duplicateOf)

fun failed(
    photoId: Long,
    reason: FailureReason = FailureReason.EDGE_CUT,
    path: String = "/yok/f$photoId.png",
) = FailedPhoto(photoId, path, reason)

fun pair(
    topic: String? = "Üçgenler",
    newPath: String = "/yok/new.png",
    existingPath: String = "/yok/old.png",
) = DuplicatePair(newPath, existingPath, TODAY, LocalDate.of(2026, 12, 12), topic, 2, 2)

val TODAY: LocalDate = LocalDate.of(2026, 12, 26)
