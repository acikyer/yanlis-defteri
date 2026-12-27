package com.yanlisdefteri.app.e2e

import android.app.Application
import android.graphics.Bitmap
import android.net.ConnectivityManager
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.testing.Covers
import com.yanlisdefteri.app.testing.IdleWorkerFactory
import com.yanlisdefteri.app.testing.PermissionAnswers
import com.yanlisdefteri.app.testing.initQuietWorkManager
import com.yanlisdefteri.core.edit.EditRecipe
import com.yanlisdefteri.data.db.PhotoSource
import com.yanlisdefteri.data.db.TagState
import com.yanlisdefteri.data.files.StoreFolder
import com.yanlisdefteri.data.question.NewQuestion
import com.yanlisdefteri.data.question.QuestionImage
import com.yanlisdefteri.data.queue.NewPhoto
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertFalse
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.shadows.ShadowNetworkCapabilities

private const val SIZE = 40
private const val OFFLINE_TITLE = "İnternet yok, soruların kaydedildi"

/** AKIS-32'nin bağlantı isteyen ekranı; ağ yalnız gölge nesneyle kesilebildiği için JVM'de koşar. */
@RunWith(AndroidJUnit4::class)
class FlowBackOfflineE2eTest : AppE2eTest() {
    private val context: Application get() = ApplicationProvider.getApplicationContext()

    private fun disconnect() {
        val manager = context.getSystemService(ConnectivityManager::class.java)
        shadowOf(manager).setNetworkCapabilities(manager.activeNetwork, ShadowNetworkCapabilities.newInstance())
    }

    private fun png(folder: StoreFolder) =
        app.data.files.write(folder, "png") {
            Bitmap.createBitmap(SIZE, SIZE, Bitmap.Config.ARGB_8888).compress(Bitmap.CompressFormat.PNG, 100, it)
        }

    private suspend fun queuePhoto() {
        app.data.photoQueue.enqueue(listOf(NewPhoto(png(StoreFolder.ORIGINALS), PhotoSource.CAMERA)))
    }

    /** Etiket bekleyen kayıtlı bir soru ve sırada bekleyen bir fotoğraf. */
    private fun seedPendingLabel() =
        runBlocking {
            queuePhoto()
            val photo = checkNotNull(app.data.photoQueue.claimNext())
            val image =
                QuestionImage(
                    recipe = EditRecipe(),
                    imageFile = png(StoreFolder.QUESTIONS),
                    thumbFile = png(StoreFolder.THUMBS),
                    widthPx = SIZE,
                    heightPx = SIZE,
                    textHeightPx = 10.0,
                    sourceDpi = 300,
                    hasColor = false,
                    lowQuality = false,
                    contentHash = "bekleyen".toByteArray(),
                )
            app.data.photoQueue.complete(photo.id, listOf(NewQuestion(image, tagState = TagState.PENDING, saved = true)))
            queuePhoto()
        }

    @Test
    @Covers("AKIS-32")
    fun systemBackFromOfflineScreenReturnsHome() {
        initQuietWorkManager(context, IdleWorkerFactory)
        PermissionAnswers.allowNotifications()
        disconnect()
        seedPendingLabel()
        launchHome()
        click("1 fotoğraf işleniyor")
        click("İnternet yok, 1 soru etiket bekliyor")
        shown(OFFLINE_TITLE)

        systemBack()

        shown("Süreli deneme")
        waitGone(OFFLINE_TITLE)
        assertFalse(hasLeftApp())
    }
}
