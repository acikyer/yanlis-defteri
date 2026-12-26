package com.yanlisdefteri.app.testing

import com.yanlisdefteri.app.exam.ExamSource
import com.yanlisdefteri.core.model.Subject
import com.yanlisdefteri.data.db.Exam
import com.yanlisdefteri.data.exam.ExamRepository
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import java.io.IOException

/** Gerçek deponun önünde yalnız hata ve bekletme ekler. */
class FlakyExams(
    private val real: ExamRepository,
) : ExamRepository by real {
    @Volatile var countsBroken = false

    @Volatile var activeBroken = false

    @Volatile var observeBroken = false

    @Volatile var startBroken = false

    @Volatile var startEmpty = false

    @Volatile var finishBroken = false

    @Volatile var unmarkBroken = false

    @Volatile var stopBroken = false

    @Volatile var stopGate: CompletableDeferred<Unit>? = null

    @Volatile var startGate: CompletableDeferred<Unit>? = null

    @Volatile var markGate: CompletableDeferred<Unit>? = null

    @Volatile var finishGate: CompletableDeferred<Unit>? = null

    @Volatile var startCalls = 0

    @Volatile var finishCalls = 0

    @Volatile var markCalls = 0

    private fun broken(on: Boolean) {
        if (on) throw IOException("bozuk")
    }

    override fun observeAvailableCount(subject: Subject): Flow<Int> =
        flow {
            broken(countsBroken)
            real.observeAvailableCount(subject).collect { emit(it) }
        }

    override fun observeActive(): Flow<Exam?> =
        flow {
            broken(activeBroken)
            real.observeActive().collect { emit(it) }
        }

    override fun observe(examId: String): Flow<Exam?> =
        flow {
            broken(observeBroken)
            real.observe(examId).collect { emit(it) }
        }

    override suspend fun start(
        subject: Subject,
        questionCount: Int,
        durationSeconds: Long,
    ): Exam? {
        startCalls++
        startGate?.await()
        broken(startBroken)
        return if (startEmpty) null else real.start(subject, questionCount, durationSeconds)
    }

    override suspend fun mark(
        examId: String,
        position: Int,
        solved: Boolean?,
    ) {
        markCalls++
        markGate?.await()
        broken(unmarkBroken && solved == null)
        real.mark(examId, position, solved)
    }

    override suspend fun stop(examId: String) {
        stopGate?.await()
        broken(stopBroken)
        real.stop(examId)
    }

    override suspend fun finish(examId: String) {
        finishCalls++
        finishGate?.await()
        broken(finishBroken)
        real.finish(examId)
    }
}

fun flakySource(
    source: ExamSource,
    flaky: FlakyExams,
): ExamSource =
    object : ExamSource by source {
        override val exams: ExamRepository = flaky
    }
