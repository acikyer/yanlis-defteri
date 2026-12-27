package com.yanlisdefteri.app.ui.queue

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.capture.PhotoQueue
import com.yanlisdefteri.app.capture.QueueStatus
import com.yanlisdefteri.app.testing.FakeConnectivity
import com.yanlisdefteri.app.testing.FakeQueue
import com.yanlisdefteri.app.testing.SilentQueue
import com.yanlisdefteri.app.testing.queueItem
import com.yanlisdefteri.app.testing.ui.DeadButtonProbe
import com.yanlisdefteri.app.testing.ui.ScreenAuditor
import com.yanlisdefteri.app.ui.setStage
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.Clock
import java.time.Instant
import java.time.ZoneId

/** İnternet yokken ekranının durumları: listede olmayan, küçük ya da sessiz düğme kalmaz. */
@RunWith(AndroidJUnit4::class)
open class OfflineQueueAuditTest {
    @get:Rule
    val compose = createComposeRule()

    private val connectivity = FakeConnectivity(false)
    private var queue: PhotoQueue = FakeQueue()

    @Composable
    private fun Stage(log: (String) -> Unit) {
        val model =
            remember {
                val clock = Clock.fixed(Instant.parse("2026-12-26T15:00:00Z"), ZoneId.of("UTC"))
                OfflineQueueViewModel(queue, connectivity, clock)
            }
        OfflineQueueScreen(model, { log("geri") }, { log("etiket $it") }, { log("kamera") })
    }

    private fun stage(): () -> Unit = compose.setStage { log -> Stage(log) }

    private fun audit() {
        val expected = listOf("CEV-01", "CEV-02", "CEV-03")

        val result = ScreenAuditor(compose, listOf("İnternet yokken"), expected).audit()

        assertEquals(expected, result.matched.map { it.code }.sorted())
    }

    @Test
    fun pendingListHasOnlyKnownButtonsAndNoneIsSilent() {
        queue = FakeQueue(listOf(queueItem("1", QueueStatus.LABEL_PENDING, questionId = "9")))
        val reset = stage()
        audit()

        val pressed = DeadButtonProbe(compose, reset).probe()

        assertEquals(setOf("Geri", "Elle etiketle", "Soru çek"), pressed.toSet())
    }

    @Test
    fun emptyListHasOnlyKnownButtonsAndNoneIsSilent() {
        val reset = stage()
        audit()

        assertEquals(setOf("Geri", "Soru çek"), DeadButtonProbe(compose, reset).probe().toSet())
    }

    @Test
    fun loadingHasOnlyKnownButtons() {
        queue = SilentQueue()
        stage()

        audit()
    }
}
