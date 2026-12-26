package com.yanlisdefteri.app.ui.components

import android.graphics.Bitmap
import android.graphics.Color
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.yanlisdefteri.app.ui.theme.YanlisDefteriTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

private const val ERROR = "Fotoğraf açılamadı."

@RunWith(AndroidJUnit4::class)
class QuestionImageTest {
    @get:Rule
    val compose = createComposeRule()

    private val directory = InstrumentationRegistry.getInstrumentation().targetContext.cacheDir

    private fun show(file: File) {
        compose.setContent {
            YanlisDefteriTheme(darkTheme = true) { QuestionImage(file, "Soru fotoğrafı", Modifier.fillMaxWidth()) }
        }
    }

    private fun waitForError() {
        compose.waitUntil(timeoutMillis = 5_000) {
            compose.onAllNodes(hasText(ERROR)).fetchSemanticsNodes().isNotEmpty()
        }
    }

    @Test
    fun transparentImageIsShownOnWhiteInDarkTheme() {
        val file = File(directory, "clear.png")
        val bitmap = Bitmap.createBitmap(40, 20, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.TRANSPARENT) }
        file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }

        show(file)

        compose.waitUntil(timeoutMillis = 5_000) {
            compose
                .onAllNodes(hasContentDescription("Soru fotoğrafı"))
                .fetchSemanticsNodes()
                .isNotEmpty()
        }
        val image = compose.onNodeWithContentDescription("Soru fotoğrafı").captureToImage()
        assertEquals(image.width / 2, image.height)
        assertEquals(androidx.compose.ui.graphics.Color.White, image.toPixelMap()[image.width / 2, image.height / 2])
        compose.onNodeWithText(ERROR).assertDoesNotExist()
    }

    @Test
    fun missingFileShowsMessage() {
        show(File(directory, "yok.png"))

        waitForError()
        compose.onNodeWithText(ERROR).assertIsDisplayed()
    }

    @Test
    fun brokenFileShowsMessage() {
        val file = File(directory, "bozuk.png").apply { writeText("resim değil") }

        show(file)

        waitForError()
        compose.onNodeWithText(ERROR).assertIsDisplayed()
    }
}
