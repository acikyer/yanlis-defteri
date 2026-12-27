package com.yanlisdefteri.app.ui.navigation

import android.net.Uri
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelected
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.capture.IntakeSummary
import com.yanlisdefteri.app.capture.PhotoIntake
import com.yanlisdefteri.app.capture.QueueStatus
import com.yanlisdefteri.app.testing.Covers
import com.yanlisdefteri.app.testing.FakeQueue
import com.yanlisdefteri.app.testing.queueItem
import com.yanlisdefteri.app.testing.sharedUris
import com.yanlisdefteri.core.model.Subject
import com.yanlisdefteri.data.db.PhotoSource
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

private const val HOME = "HomeRoute"
private const val QUEUE = "QueueRoute"
private const val GALLERY = "GalleryRoute"

/** Sıra sözleşmesine uyar: eklenen fotoğraflar sıranın sonuna girer. */
private class AppendingIntake(
    private val queue: FakeQueue,
) : PhotoIntake {
    override suspend fun add(
        images: List<Uri>,
        source: PhotoSource,
        subject: Subject?,
        replacesPhotoId: String?,
        requestKey: String?,
    ): IntakeSummary {
        val ids = images.indices.map { "yeni-$it" }
        queue.items.value += ids.map { queueItem(it, QueueStatus.QUEUED) }
        return IntakeSummary(ids, 0)
    }
}

/** Paylaşım ve sıra düğmeleri, gerçek gezinme grafiğinde. */
@RunWith(AndroidJUnit4::class)
class QueueShareButtonsE2eTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val graph by lazy { CaptureGraphHarness(compose) }

    private fun chip(text: String) = compose.onNodeWithText(text).performScrollTo()

    private fun importShared() {
        compose.onNodeWithText("2 fotoğrafı işle").performClick()
        compose.waitForIdle()
    }

    private fun openShare() {
        graph.show()
        graph.share("image/jpeg", sharedUris(2))
    }

    @Test
    @Covers("PAY-02")
    fun letItFindLeavesTheSubjectToTheAnalysis() {
        openShare()
        chip("Fen").performClick()

        chip("Kendisi bulsun").performClick().assertIsSelected()
        importShared()

        assertNull(graph.intake.calls.single().subject)
        assertEquals(listOf(HOME, QUEUE), graph.stack())
    }

    @Test
    @Covers("PAY-03")
    fun chosenSubjectIsTheOnlySelectionAndGoesWithThePhotos() {
        openShare()

        Subject.entries.forEach { subject ->
            chip(subject.shortName).performClick().assertIsSelected()
            compose.onAllNodes(isSelected()).assertCountEquals(1)
        }
        chip(Subject.MATH.shortName).performClick()
        importShared()

        assertEquals(Subject.MATH, graph.intake.calls.single().subject)
    }

    @Test
    @Covers("ISL-01")
    fun queueBackReturnsHomeWhileProcessingGoesOn() {
        graph.setQueue(queueItem("1", QueueStatus.PROCESSING), queueItem("2", QueueStatus.QUEUED))
        graph.show()
        graph.go(QueueRoute)

        compose.onNodeWithContentDescription("Geri").performClick()
        compose.waitForIdle()

        assertEquals(listOf(HOME), graph.stack())
        graph.setQueue(queueItem("1", QueueStatus.READY), queueItem("2", QueueStatus.PROCESSING))
        graph.go(QueueRoute)
        compose.onNode(hasText("Fotoğraf 1") and hasText("Hazır")).assertExists()
        compose.onNode(hasText("Fotoğraf 2") and hasText("İşleniyor")).assertExists()
        compose.onNodeWithText("/ 2 bitti").assertExists()
    }

    @Test
    @Covers("ISL-02")
    fun addFromTheQueueOpensSelectionAndNewPhotosJoinTheEnd() {
        val linked = CaptureGraphHarness(compose, photoIntake = ::AppendingIntake)
        linked.setQueue(queueItem("1", QueueStatus.PROCESSING))
        linked.show()
        linked.go(QueueRoute)

        compose.onNodeWithText("Sıraya fotoğraf ekle").performClick()
        compose.waitForIdle()
        assertEquals(listOf(HOME, QUEUE, GALLERY), linked.stack())
        compose.onNodeWithText("Sistem galerisinden seç").performClick()
        compose.onNodeWithText("2 fotoğrafı işle").performClick()
        compose.waitForIdle()

        assertEquals(listOf(HOME, QUEUE), linked.stack())
        assertEquals(listOf("1", "yeni-0", "yeni-1"), linked.queue.items.value.map { it.photoId })
        compose.onNodeWithText("/ 3 bitti").assertExists()
        compose.onNode(hasText("Fotoğraf 2") and hasText("Sırada")).assertExists()
    }
}
