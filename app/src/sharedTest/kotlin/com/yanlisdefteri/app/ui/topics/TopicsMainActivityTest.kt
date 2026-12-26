package com.yanlisdefteri.app.ui.topics

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.MainActivity
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

private const val WAIT_MS = 5_000L

/** Emülatörde veritabanında başka testlerin kayıtları olabilir; boşluk varsayılmaz. */
@RunWith(AndroidJUnit4::class)
class TopicsMainActivityTest {
    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    private fun waitFor(text: String) =
        compose.waitUntil(WAIT_MS) { compose.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty() }

    // "Konular" üst seçicide de yazar; alt menüdeki sekme ayrıca seçilir.
    private fun bottomTab() =
        compose.onNode(
            hasText("Konular") and isSelectable() and
                hasAnyAncestor(SemanticsMatcher.expectValue(SemanticsProperties.PaneTitle, "Ana menü")),
        )

    @Test
    fun topicsTabOpensTheMapTheListAndTheBooks() {
        // İçerik tema tercihi okununca çizilir.
        waitFor("Konular")
        bottomTab().performClick()

        waitFor("3 ve üstü")
        bottomTab().assertIsSelected()
        compose.onNodeWithContentDescription("Liste olarak gör").performClick()
        waitFor("Çoktan aza, bütün dersler")
        compose.onNodeWithContentDescription("Geri").performClick()
        waitFor("3 ve üstü")
        bottomTab().assertIsSelected()
        compose.onNodeWithText("Kitaplar").performClick()
        compose.onNodeWithText("Kitaplar").assertIsSelected()
        compose.onNodeWithText("3 ve üstü").assertDoesNotExist()
    }
}
