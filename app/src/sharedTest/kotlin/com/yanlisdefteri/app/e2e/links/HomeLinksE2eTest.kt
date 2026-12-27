package com.yanlisdefteri.app.e2e.links

import android.graphics.Bitmap
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.e2e.AppE2eTest
import com.yanlisdefteri.app.testing.Covers
import com.yanlisdefteri.app.testing.PermissionAnswers
import com.yanlisdefteri.core.edit.EditRecipe
import com.yanlisdefteri.data.db.PhotoSource
import com.yanlisdefteri.data.files.StoreFolder
import com.yanlisdefteri.data.question.NewQuestion
import com.yanlisdefteri.data.question.QuestionImage
import com.yanlisdefteri.data.queue.NewPhoto
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.junit.runner.RunWith

private const val IMAGE_WIDTH = 60
private const val IMAGE_HEIGHT = 80

/** Ana ekrandan ve alt menüden açılan soru ekleme, sıra ve sonuç ekranları. */
@RunWith(AndroidJUnit4::class)
class HomeLinksE2eTest : AppE2eTest() {
    private fun png(folder: StoreFolder) =
        app.data.files.write(folder, "png") {
            Bitmap.createBitmap(IMAGE_WIDTH, IMAGE_HEIGHT, Bitmap.Config.ARGB_8888).compress(Bitmap.CompressFormat.PNG, 100, it)
        }

    private suspend fun queuePhoto() {
        app.data.photoQueue.enqueue(listOf(NewPhoto(png(StoreFolder.ORIGINALS), PhotoSource.CAMERA)))
    }

    private suspend fun addDraft() {
        queuePhoto()
        val photo = checkNotNull(app.data.photoQueue.claimNext())
        val image =
            QuestionImage(
                recipe = EditRecipe(),
                imageFile = png(StoreFolder.QUESTIONS),
                thumbFile = png(StoreFolder.THUMBS),
                widthPx = IMAGE_WIDTH,
                heightPx = IMAGE_HEIGHT,
                textHeightPx = 30.0,
                sourceDpi = 300,
                hasColor = false,
                lowQuality = false,
                contentHash = "taslak".toByteArray(),
            )
        app.data.photoQueue.complete(photo.id, listOf(NewQuestion(image)))
    }

    private fun assertPhotoSelectionOpens(press: () -> Unit) {
        launchHome()
        press()
        shown("Sistem galerisinden seç")
    }

    @Test
    @Covers("GEZ-03")
    fun addButtonOpensPhotoSelection() = assertPhotoSelectionOpens { tap("Soru ekle") }

    @Test
    @Covers("ANA-04")
    fun galleryButtonOpensPhotoSelection() = assertPhotoSelectionOpens { click("Galeri") }

    @Test
    @Covers("ANA-05")
    fun processingRowOpensTheQueue() {
        PermissionAnswers.allowNotifications()
        launchHome()
        absent("1 fotoğraf işleniyor")
        runBlocking { queuePhoto() }

        click("1 fotoğraf işleniyor")

        shown("Fotoğraflar işleniyor")
    }

    @Test
    @Covers("ANA-10")
    fun readyRowOpensTheResults() {
        launchHome()
        absent("1 soru hazır")
        runBlocking { addDraft() }

        click("1 soru hazır")

        shown("Dokunup kontrol edebilirsin")
    }
}
