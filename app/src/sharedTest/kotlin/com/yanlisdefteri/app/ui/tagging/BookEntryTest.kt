package com.yanlisdefteri.app.ui.tagging

import com.yanlisdefteri.app.testing.Covers
import android.text.InputType
import android.view.inputmethod.EditorInfo
import androidx.activity.ComponentActivity
import androidx.compose.ui.platform.ViewRootForTest
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.CompletableDeferred
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class BookEntryTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private fun openPage(
        row: String,
        gateway: FakeTaggingGateway = FakeTaggingGateway(),
    ): TaggingTestHost {
        val host = TaggingTestHost(compose, gateway).open()
        host.scrollAndTap(row)
        return host
    }

    private fun field(label: String) = compose.onNode(hasSetTextAction() and hasText(label))

    @Test
    fun kit06SavedBookAndTestAreReadyForTheNextQuestion() {
        val host = openPage("Kitap", FakeTaggingGateway(QuestionInfo(isNew = true)))
        host.scrollAndTap("Işık fen soru bankası")
        field("Test").performScrollTo().performTextReplacement("Deneme 3")
        host.tap("Tamam")
        host.tap("Kaydet")

        host.gateway.info.value = QuestionInfo(isNew = true)
        host.openQuestion("q6")

        compose.onNodeWithText("Işık fen soru bankası").assertExists()
        compose.onNodeWithText("Deneme 3").assertExists()
    }

    @Test
    fun kit09CancelIsDisabledWhileTheBookIsBeingAdded() {
        val host = openPage("Kitap")
        host.gateway.gate = CompletableDeferred()
        host.scrollAndTap("Yeni kitap ekle")
        field("Kitap adı").performTextInput("Deneme seti")

        host.tap("Ekle")

        compose.onNodeWithText("Vazgeç").assertIsNotEnabled()
        field("Kitap adı").assertExists()
    }

    @Test
    @Covers("KIT-04", "KIT-05")
    fun kit05TestFieldAllowsLettersAndNumberFieldDropsThem() {
        openPage("Test")

        field("Test").performScrollTo().performClick()
        assertEquals(InputType.TYPE_CLASS_TEXT, keyboardClass())
        field("Test").performTextReplacement("12A")
        field("Soru no").performScrollTo().performClick()
        assertEquals(InputType.TYPE_CLASS_NUMBER, keyboardClass())
        field("Soru no").performTextReplacement("15b")

        field("Soru no").assertTextContains("15")
        field("Test").assertTextContains("12A")
    }

    @Test
    @Covers("KIT-07")
    fun kit07BookNameFieldOpensTheKeyboardAndKeepsTheName() {
        val host = openPage("Kitap")
        host.scrollAndTap("Yeni kitap ekle")

        field("Kitap adı").performClick()
        assertEquals(InputType.TYPE_CLASS_TEXT, keyboardClass(beside = "Ekle"))
        field("Kitap adı").performTextInput("Deneme seti")

        field("Kitap adı").assertTextContains("Deneme seti")
    }

    @Test
    @Covers("KIT-09")
    fun kit09CancelClosesTheDialogWithoutAddingTheBook() {
        val host = openPage("Kitap")
        host.scrollAndTap("Yeni kitap ekle")
        field("Kitap adı").performTextInput("Deneme seti")

        host.tap("Vazgeç")

        compose.onNodeWithText("Kitap adı").assertDoesNotExist()
        compose.onNodeWithText("Deneme seti").assertDoesNotExist()
        compose.onNodeWithText("Matematik soru bankası").assertIsSelected()
    }

    // Pencere açıkken alan ayrı köktedir; [beside] o kökteki bir düğmedir.
    private fun keyboardClass(beside: String = "Tamam"): Int {
        val view = (compose.onNodeWithText(beside).fetchSemanticsNode().root as ViewRootForTest).view
        return compose.runOnUiThread {
            val info = EditorInfo()
            view.onCreateInputConnection(info)
            info.inputType and InputType.TYPE_MASK_CLASS
        }
    }
}
