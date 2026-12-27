package com.yanlisdefteri.app

import android.app.Application
import android.content.Intent
import android.net.Uri
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.processing.notification.ProcessingNotifications
import com.yanlisdefteri.app.testing.await
import com.yanlisdefteri.app.testing.drawnPhoto
import com.yanlisdefteri.app.testing.initQuietWorkManager
import com.yanlisdefteri.data.db.PhotoSource
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.Shadows.shadowOf
import org.robolectric.android.controller.ActivityController
import org.robolectric.shadows.ShadowToast

private const val WAIT_MS = 10_000L

@RunWith(AndroidJUnit4::class)
class MainActivityIntentTest {
    @get:Rule
    val compose = createEmptyComposeRule()

    private val application: Application = ApplicationProvider.getApplicationContext()

    @Before
    fun quietWork() = initQuietWorkManager(application)

    private fun base() = Intent(application, MainActivity::class.java)

    private fun share(vararg uris: Uri) =
        base()
            .setAction(Intent.ACTION_SEND_MULTIPLE)
            .setType("image/jpeg")
            .putParcelableArrayListExtra(Intent.EXTRA_STREAM, ArrayList(uris.toList()))

    private fun results() =
        base().putExtra(ProcessingNotifications.EXTRA_DESTINATION, ProcessingNotifications.DESTINATION_RESULTS)

    private fun foreign(number: Int): Uri {
        val uri = Uri.parse("content://niyet.testi/foto/$number")
        // Önizleme ile içe aktarma aynı anda açar; dosya her açılışta yeniden çizilirse yarım okunur.
        val bytes = drawnPhoto(number).readBytes()
        shadowOf(application.contentResolver).registerInputStreamSupplier(uri) { bytes.inputStream() }
        return uri
    }

    private fun waitFor(text: String) =
        compose.waitUntil(WAIT_MS) { compose.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty() }

    // ActivityScenario intent'i değişen ekranı izleyemediği için denetleyici kullanılır.
    private fun open(
        intent: Intent,
        block: (ActivityController<MainActivity>) -> Unit,
    ) = Robolectric.buildActivity(MainActivity::class.java, intent).use { controller ->
        controller.setup()
        block(controller)
    }

    private fun assertResults() = waitFor("Sonuç yok")

    private fun assertHome() {
        waitFor("İlk yanlışını ekle")
        compose.onNodeWithText("Sonuç yok").assertDoesNotExist()
    }

    @Test
    fun sharedPhotosAreImportedAndShownInTheQueue() {
        open(share(foreign(1), foreign(2))) {
            waitFor("2 fotoğraf geldi")
            compose.onNodeWithText("2 fotoğrafı işle").performClick()

            // Sıra ekranına geçiş içe aktarmanın bittiğini gösterir.
            waitFor("Fotoğraflar işleniyor")
            val queue = (application as YanlisDefteriApplication).container.data.photoQueue
            val batch = checkNotNull(queue.observeCurrent().await { it?.total == 2 })
            val photos = queue.observePhotos(batch.batchId).await { true }
            assertEquals(listOf(PhotoSource.SHARE, PhotoSource.SHARE), photos.map { it.source })
        }
    }

    @Test
    fun shareArrivingWhileOpenShowsTheSharedScreen() {
        open(base()) { controller ->
            waitFor("İlk yanlışını ekle")

            controller.newIntent(share(foreign(1)))

            waitFor("1 fotoğraf geldi")
        }
    }

    @Test
    fun recreationDoesNotReadTheShareAgain() {
        val uri = foreign(1)
        open(share(uri)) { controller ->
            waitFor("1 fotoğraf geldi")
            compose.onNodeWithText("1 fotoğrafı işle").performClick()
            waitFor("Fotoğraflar işleniyor")
            // Süreç ölümünden sonra sistem özgün intent'i verir; kutunun eklediği "işlendi" işareti onda yoktur.
            controller.get().intent.removeExtra("com.yanlisdefteri.app.SHARE_HANDLED")

            controller.recreate()

            waitFor("Fotoğraflar işleniyor")
            compose.onNodeWithText("1 fotoğraf geldi").assertDoesNotExist()
            val queue = (application as YanlisDefteriApplication).container.data.photoQueue
            val batch = checkNotNull(queue.observeCurrent().await { it != null })
            assertEquals(1, queue.observePhotos(batch.batchId).await { true }.size)
        }
    }

    @Test
    fun unreadableShareShowsAToast() {
        open(share(Uri.parse("file:///data/gizli.jpg"))) {
            compose.waitForIdle()

            assertEquals(application.getString(R.string.share_unreadable), ShadowToast.getTextOfLatestToast())
        }
    }

    @Test
    fun notificationIntentAsksForResultsOnceAcrossRecreation() {
        open(results()) { controller ->
            assertResults()
            compose.onNodeWithContentDescription("Geri").performClick()
            assertHome()

            controller.recreate()

            assertHome()
            controller.newIntent(results())
            assertResults()
        }
    }

    @Test
    fun recreationOnTheResultsScreenDoesNotOpenASecondCopy() {
        open(results()) { controller ->
            assertResults()

            controller.recreate()

            assertResults()
            compose.onNodeWithContentDescription("Geri").performClick()
            assertHome()
        }
    }

    @Test
    fun progressNotificationIntentOpensTheQueue() {
        val queue = base().putExtra(ProcessingNotifications.EXTRA_DESTINATION, ProcessingNotifications.DESTINATION_QUEUE)
        open(base()) { controller ->
            waitFor("İlk yanlışını ekle")

            controller.newIntent(queue)

            compose.waitUntil(WAIT_MS) {
                compose.onAllNodesWithText("İlk yanlışını ekle").fetchSemanticsNodes().isEmpty()
            }
            compose.onNodeWithText("Sonuç yok").assertDoesNotExist()
            waitFor(application.getString(R.string.queue_empty_title))
        }
    }

    @Test
    fun notificationIntentFromHistoryIsIgnored() {
        open(results().addFlags(Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY)) {
            assertHome()
        }
    }

    @Test
    fun homeCameraAndGalleryButtonsOpenTheirScreens() {
        listOf(
            "Fotoğraf çek" to application.getString(R.string.camera_permission_message),
            "Galeri" to application.getString(R.string.gallery_permission_title),
        ).forEach { (button, screen) ->
            open(base()) {
                waitFor("İlk yanlışını ekle")

                compose.onNodeWithText(button).performClick()

                waitFor(screen)
            }
        }
    }
}
