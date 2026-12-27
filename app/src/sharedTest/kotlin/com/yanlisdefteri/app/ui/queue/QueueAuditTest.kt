package com.yanlisdefteri.app.ui.queue

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.capture.CaptureOutbox
import com.yanlisdefteri.app.capture.PhotoQueue
import com.yanlisdefteri.app.capture.QueueStatus
import com.yanlisdefteri.app.testing.FakeConnectivity
import com.yanlisdefteri.app.testing.FakeIntake
import com.yanlisdefteri.app.testing.FakeNotificationPermission
import com.yanlisdefteri.app.testing.FakeQueue
import com.yanlisdefteri.app.testing.SilentQueue
import com.yanlisdefteri.app.testing.queueItem
import com.yanlisdefteri.app.testing.testOutbox
import com.yanlisdefteri.app.testing.ui.DeadButtonProbe
import com.yanlisdefteri.app.testing.ui.ScreenAuditor
import com.yanlisdefteri.app.ui.setStage
import kotlinx.coroutines.CompletableDeferred
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.IOException

private const val ADD = "Sıraya fotoğraf ekle"
private const val RETRY = "Yeniden dene"

/** İşleniyor ekranının durumları: listede olmayan, küçük ya da sessiz düğme kalmaz. */
@RunWith(AndroidJUnit4::class)
@Suppress("TooManyFunctions") // Her liste kodu ve ekran durumu ayrı test ister.
abstract class QueueAuditBase {
    @get:Rule
    val compose = createComposeRule()

    private val connectivity = FakeConnectivity()
    protected val intake = FakeIntake()

    /** Her kurulumda yeni kuyruk: yeniden denenen satır sürerken düğmesi kapalı kalır. */
    private var queue: () -> PhotoQueue = { FakeQueue() }
    protected var unsaved = false

    /** Sıraya yazılamayan bir çekimi olan bekleme alanı. */
    private fun outbox(): CaptureOutbox =
        testOutbox(intake).also { outbox ->
            if (!unsaved) return@also
            val shot = requireNotNull(outbox.open(null))
            shot.file.writeText("a")
            outbox.commit(shot)
        }

    private fun statuses(vararg statuses: QueueStatus) {
        queue = {
            FakeQueue(statuses.mapIndexed { index, status -> queueItem("${index + 1}", status) })
                .also { it.retryGate = CompletableDeferred() }
        }
    }

    @Composable
    private fun Stage(log: (String) -> Unit) {
        val model =
            remember { QueueViewModel(queue(), connectivity, FakeNotificationPermission(), outbox()) }
        QueueScreen(model, { log("geri") }, { log("ekle") }, { log("sonuç") }, { log("çevrimdışı") })
    }

    protected fun stage(): () -> Unit = compose.setStage { log -> Stage(log) }

    protected fun audit(vararg expected: String) {
        val auditor = ScreenAuditor(compose, listOf("İşleniyor"), expected.toList(), fragmentCodes = setOf("ISL-03"))

        val result = auditor.audit()

        assertEquals(expected.sorted(), result.matched.map { it.code }.distinct().sorted())
    }

    protected fun probe(open: () -> Unit): Set<String> = DeadButtonProbe(compose, open).probe().toSet()

    @Test
    fun loadingListsOnlyBack() {
        queue = { SilentQueue() }
        stage()

        audit("ISL-01")
    }

    @Test
    fun emptyQueueListsOnlyKnownButtonsAndNoneIsSilent() {
        val reset = stage()
        audit("ISL-01", "ISL-02")

        assertEquals(setOf("Geri", ADD), probe(reset))
    }

    @Test
    fun workingOfflineQueueListsOnlyKnownButtonsAndNoneIsSilent() {
        connectivity.online.value = false
        statuses(QueueStatus.READY, QueueStatus.FAILED, QueueStatus.LABEL_PENDING, QueueStatus.QUEUED)
        val reset = stage()
        audit("ISL-01", "ISL-02", "ISL-03", "ISL-05", "ISL-06")

        val pressed = probe(reset)

        val strip = "İnternet yok, 1 soru etiket bekliyor"
        assertEquals(setOf("Geri", ADD, "Fotoğraf 1, Hazır", RETRY, strip), pressed)
    }

    @Test
    fun finishedQueueListsOnlyKnownButtonsAndNoneIsSilent() {
        statuses(QueueStatus.READY, QueueStatus.RETAKE)
        val reset = stage()
        audit("ISL-01", "ISL-02", "ISL-03", "ISL-04")

        val pressed = probe(reset)

        val rows = setOf("Fotoğraf 1, Hazır", "Fotoğraf 2, Yeniden çekilmeli")
        assertEquals(rows + "Geri" + ADD + "Sonuçları gör", pressed)
    }

    @Test
    fun deleteQuestionListsOnlyKnownButtonsAndNoneIsSilent() {
        val reset = compose.setStage { log -> UnsavedDeleteDialog(2, { log("silindi") }, { log("vazgeçildi") }) }
        // "Sil" etiketi ISL-11 ile ortak olduğundan denetleyici onu ilk satıra yazar.
        audit("ISL-11", "ISL-13")

        assertEquals(setOf("Sil", "Vazgeç"), probe(reset))
    }
}

open class QueueAuditTest : QueueAuditBase() {
    @Test
    fun unsavedStripListsOnlyKnownButtonsAndNoneIsSilent() {
        unsaved = true
        val reset = stage()
        val open = {
            intake.failure = IOException("disk")
            reset()
            compose.waitForIdle()
            intake.failure = null
        }
        intake.failure = IOException("disk")
        reset()
        audit("ISL-01", "ISL-02", "ISL-05", "ISL-11")

        assertEquals(setOf("Geri", ADD, RETRY, "Sil"), probe(open))
    }
}
