package com.yanlisdefteri.app.e2e.processing

import android.net.ConnectivityManager
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.work.WorkInfo
import com.yanlisdefteri.app.processing.work.ProcessingScheduler
import com.yanlisdefteri.app.testing.Covers
import com.yanlisdefteri.app.testing.ai.AiMode
import com.yanlisdefteri.app.testing.ai.AiReply
import com.yanlisdefteri.app.testing.ai.FakeAiServer
import com.yanlisdefteri.app.testing.system.DeviceStateRule
import com.yanlisdefteri.core.model.Subject
import com.yanlisdefteri.data.db.QuestionStatus
import com.yanlisdefteri.data.db.TagState
import com.yanlisdefteri.data.question.Change
import com.yanlisdefteri.data.question.QuestionPatch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Bağlantı yokken kayıt, bağlantı gelince WorkManager'ın kendi başlattığı etiketleme. */
@RunWith(AndroidJUnit4::class)
class OfflineFlowTest {
    @get:Rule(order = 0)
    val state = DeviceStateRule()

    @get:Rule(order = 1)
    val harness = ProcessingHarness()

    @Test
    @Covers("AKIS-08")
    fun labelsArriveByThemselvesAndKeepTheManualOnes() =
        runBlocking<Unit> {
            // Sunucu telefonun içinde olduğundan ağ kapalıyken de erişilir; bağlantıyı kopararak yokluğu taklit eder.
            FakeAiServer(fallback = AiReply(AiMode.DISCONNECT)).use { server ->
                harness.connect(server)
                state.wifiAndData(false)
                val network = harness.application.getSystemService(ConnectivityManager::class.java)
                harness.await("ağın kapanması") { network.activeNetwork == null }

                harness.process(harness.pages.question(0), harness.pages.question(1))

                val pending = harness.questions()
                assertEquals(List(2) { QuestionStatus.SAVED }, pending.map { it.status })
                assertEquals(List(2) { TagState.PENDING }, pending.map { it.tagState })
                val manual = pending.first().id
                val patch = QuestionPatch(subject = Change(Subject.SCIENCE), topicId = Change("fen.basinc"))
                harness.data.questions.update(listOf(manual), patch)
                harness.await("etiket işinin ağ beklemesi") {
                    harness.works(ProcessingScheduler.LABEL_WORK).any { it.state == WorkInfo.State.ENQUEUED }
                }
                val sentOffline = server.requests.size

                server.fallback = AiReply()
                state.wifiAndData(true)
                harness.await("etiketlerin kendiliğinden dolması") {
                    harness.questions().all { it.tagState == TagState.DONE }
                }

                val labelled = harness.questions().associateBy { it.id }
                assertEquals(Subject.SCIENCE, labelled.getValue(manual).subject)
                assertEquals("fen.basinc", labelled.getValue(manual).topicId)
                assertEquals(7, labelled.getValue(manual).questionNo)
                val other = labelled.values.single { it.id != manual }
                assertEquals(Subject.MATH, other.subject)
                assertEquals("mat.ucgenler", other.topicId)
                assertEquals(sentOffline + 2, server.requests.size)
            }
        }
}
