package com.yanlisdefteri.app.ui.tagging

import android.text.InputType
import android.view.inputmethod.EditorInfo
import androidx.activity.ComponentActivity
import androidx.compose.ui.platform.ViewRootForTest
import androidx.compose.ui.test.assertIsNotEnabled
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
        host.openQuestion(6)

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
    fun kit04TestFieldAllowsLettersAndNumberFieldKeepsPastedOnes() {
        openPage("Test")

        field("Test").performScrollTo().performClick()
        assertEquals(InputType.TYPE_CLASS_TEXT, keyboardClass())
        field("Soru no").performScrollTo().performClick()
        assertEquals(InputType.TYPE_CLASS_NUMBER, keyboardClass())
        field("Soru no").performTextReplacement("15b")

        field("Soru no").assertTextContains("15b")
    }

    private fun keyboardClass(): Int {
        val view = (compose.onNodeWithText("Tamam").fetchSemanticsNode().root as ViewRootForTest).view
        return compose.runOnUiThread {
            val info = EditorInfo()
            view.onCreateInputConnection(info)
            info.inputType and InputType.TYPE_MASK_CLASS
        }
    }
}
