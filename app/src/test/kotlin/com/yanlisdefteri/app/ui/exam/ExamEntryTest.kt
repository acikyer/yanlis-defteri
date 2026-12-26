package com.yanlisdefteri.app.ui.exam

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.MainActivity
import com.yanlisdefteri.app.YanlisDefteriApplication
import com.yanlisdefteri.app.testing.StoredNotebook
import com.yanlisdefteri.core.model.Subject
import com.yanlisdefteri.data.question.AiTags
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

private const val WAIT_MS = 10_000L

@RunWith(AndroidJUnit4::class)
class ExamEntryTest {
    @get:Rule
    val compose = createEmptyComposeRule()

    private fun await(text: String) =
        compose.waitUntil(WAIT_MS) { compose.onAllNodes(hasText(text)).fetchSemanticsNodes().isNotEmpty() }

    @Test
    fun homeRowInTheRealActivityOpensTheExamSetup() {
        val application = ApplicationProvider.getApplicationContext<YanlisDefteriApplication>()
        // Uygulamanın kendi kabı kullanılır; aynı ayar dosyasına ikinci DataStore açılamaz.
        runBlocking { StoredNotebook(data = application.container.data).addQuestions(tags = AiTags(Subject.MATH)) }

        ActivityScenario.launch(MainActivity::class.java).use {
            await("Süreli deneme")
            compose.onNodeWithText("Süreli deneme").performScrollTo().performClick()

            await("Defterde 1 var")
            compose.onNodeWithText("Denemeyi başlat").assertIsDisplayed()
        }
    }
}
