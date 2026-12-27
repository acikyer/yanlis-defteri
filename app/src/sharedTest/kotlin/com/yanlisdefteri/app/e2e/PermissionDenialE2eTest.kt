package com.yanlisdefteri.app.e2e

import android.content.Intent
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.YanlisDefteriApplication
import com.yanlisdefteri.app.testing.IdleWorkerFactory
import com.yanlisdefteri.app.testing.PermissionAnswers
import com.yanlisdefteri.app.testing.initQuietWorkManager
import com.yanlisdefteri.app.testing.seed.Seed
import com.yanlisdefteri.app.testing.seed.Seeded
import com.yanlisdefteri.app.widget.WidgetDestination
import com.yanlisdefteri.data.db.PhotoSource
import com.yanlisdefteri.data.files.StoreFolder
import com.yanlisdefteri.data.queue.NewPhoto
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertFalse
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** Kamera ve fotoğraf izni reddi; kamera ve bildirimin birlikte reddi flow/PermissionDenialFlowTest içindedir. */
@RunWith(AndroidJUnit4::class)
@Seeded(Seed.EMPTY)
class PermissionDenialE2eTest : AppE2eTest() {
    private val application: YanlisDefteriApplication = ApplicationProvider.getApplicationContext()

    @Before
    fun prepare() {
        initQuietWorkManager(application, IdleWorkerFactory)
        PermissionAnswers.allowNotifications()
    }

    private fun deny(canAskAgain: Boolean) {
        waitUntil { PermissionAnswers.isAsked { block -> onActivity(block) } }
        PermissionAnswers.deny({ block -> onActivity(block) }, canAskAgain)
        compose.waitForIdle()
    }

    @Test
    fun deniedCameraSaysWhereToAllowItAndTheAppGoesOn() {
        launch(Intent(WidgetDestination.CAMERA.action))

        deny(canAskAgain = true)
        shown("Sorularının fotoğrafını çekmek için kamera izni gerekiyor.")
        click("İzin ver")
        deny(canAskAgain = false)

        shown("Kamera izni kapalı. Ayarlarda İzinler bölümünden kamerayı aç.")
        shown("Ayarları aç")
        tap("Kapat")
        shown("İlk yanlışını ekle")
        assertFalse(hasLeftApp())
    }

    @Test
    fun deniedPhotosSayWhereToAllowThemAndTheAppGoesOn() {
        runBlocking {
            val file = app.data.files.write(StoreFolder.ORIGINALS, "jpg") { it.write(1) }
            app.data.photoQueue.enqueue(listOf(NewPhoto(file, PhotoSource.CAMERA)))
        }
        launch()
        click("1 fotoğraf işleniyor")
        click("Sıraya fotoğraf ekle")

        click("İzin ver")
        deny(canAskAgain = true)
        click("İzin ver")
        deny(canAskAgain = false)

        shown("İzin kapalı. Ayarlardan fotoğraf iznini açabilirsin.")
        shown("Ayarları aç")
        tap("Geri")
        shown("Fotoğraflar işleniyor")
        assertFalse(hasLeftApp())
    }
}
