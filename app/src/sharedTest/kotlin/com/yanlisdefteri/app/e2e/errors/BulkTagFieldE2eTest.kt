package com.yanlisdefteri.app.e2e.errors

import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.e2e.AppE2eTest
import com.yanlisdefteri.app.testing.Covers
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class BulkTagFieldE2eTest : AppE2eTest() {
    private fun typeInSheet(
        row: String,
        label: String,
        value: String,
    ) {
        launchNotebook()
        click("Sık liste")
        select(app.entries[0])
        click("Etiketle")
        scrollClick(row)
        waitText(label)

        compose.onNode(hasSetTextAction()).performTextInput(value)
        compose.waitForIdle()
        compose.onNode(hasSetTextAction()).assertTextContains(value)
        click("Tamam")

        waitGone(label)
        shown(value)
    }

    @Test
    @Covers("TOP-08")
    fun typedBookNameShowsOnTheRow() = typeInSheet("Kitap", "Kitap adı yaz", "Deneme Kitabım")

    @Test
    @Covers("TOP-09")
    fun typedTestNameShowsOnTheRow() = typeInSheet("Test", "Test adı ya da numarası yaz", "Test 9")
}
