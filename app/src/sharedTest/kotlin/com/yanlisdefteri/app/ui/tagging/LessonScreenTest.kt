package com.yanlisdefteri.app.ui.tagging

import com.yanlisdefteri.app.testing.Covers
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.core.model.Subject
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class LessonScreenTest {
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

    @Test
    @Covers("DER-01")
    fun der01BackDiscardsSelection() {
        val host = openPage("Ders")
        host.tap("Fen Bilimleri")

        compose.onNodeWithContentDescription("Geri").performClick()

        compose.onNodeWithText("Matematik").assertIsDisplayed()
        compose.onNodeWithText("Üçgenler").assertIsDisplayed()
        host.tap("Kaydet")
        assertEquals(SAMPLE_TAGS, host.gateway.saved.single().first)
    }

    @Test
    @Covers("DER-02")
    fun der02SubjectChangesTopicListAndDropsForeignTopic() {
        val host = openPage("Ders")

        host.tap("Fen Bilimleri")
        compose.onNodeWithText("Fen Bilimleri").assertIsSelected()
        compose.onNodeWithText("Basınç").performScrollTo().assertIsNotSelected()
        compose.onNodeWithText("Üçgenler").assertDoesNotExist()
        host.tap("Tamam")
        host.tap("Kaydet")

        val saved = host.gateway.saved.single().first
        assertEquals(Subject.SCIENCE, saved.subject)
        assertEquals(null, saved.topicId)
    }

    @Test
    @Covers("DER-03")
    fun der03OnlyOneTopicStaysSelected() {
        val host = openPage("Konu")
        compose.onNodeWithText("Üçgenler").performScrollTo().assertIsSelected()

        host.scrollAndTap("Üslü İfadeler")

        compose.onNodeWithText("Üslü İfadeler").assertIsSelected()
        compose.onNodeWithText("Üçgenler").assertIsNotSelected()
    }

    @Test
    @Covers("DER-04")
    fun der04ShortListShowsSelectedTopicThenAllByUnit() {
        val host = openPage("Konu")
        compose.onNodeWithText("Üçgenler").assertExists()
        compose.onNodeWithText("Veri Analizi").assertDoesNotExist()
        compose.onNodeWithText("Geometri").assertDoesNotExist()

        host.scrollAndTap("6 konunun hepsini göster")

        listOf("Sayılar", "Veri", "Geometri", "Veri Analizi", "Basit Olayların Olasılığı").forEach {
            compose.onNodeWithText(it).assertExists()
        }
    }

    @Test
    @Covers("DER-05", "DER-06", "DER-07")
    fun der05And06And07ChoicesAppearOnInfoPageAfterDone() {
        val host = openPage("Soru tipi")

        host.scrollAndTap("Günlük hayat")
        compose.onNodeWithText("Günlük hayat").assertIsSelected()
        host.scrollAndTap("Kolay")
        compose.onNodeWithText("Kolay").assertIsSelected()
        host.tap("Tamam")

        compose.onNodeWithText("Günlük hayat").assertIsDisplayed()
        compose.onNodeWithText("Kolay").assertIsDisplayed()
    }
}
