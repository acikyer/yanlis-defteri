package com.yanlisdefteri.app.ui.notebook

import androidx.activity.OnBackPressedDispatcher
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.compose.runtime.Composable
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.rememberNavController
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.testing.FakeNotebookSource
import com.yanlisdefteri.app.testing.TEST_CLOCK
import com.yanlisdefteri.app.ui.navigation.BulkTagRoute
import com.yanlisdefteri.app.ui.navigation.NotebookFilterRoute
import com.yanlisdefteri.app.ui.navigation.NotebookRoute
import com.yanlisdefteri.app.ui.navigation.NotebookSearchRoute
import com.yanlisdefteri.app.ui.navigation.notebookGraph
import com.yanlisdefteri.app.ui.theme.YanlisDefteriTheme
import com.yanlisdefteri.core.model.MistakeReason
import com.yanlisdefteri.core.model.Subject
import kotlinx.coroutines.CompletableDeferred
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
@Suppress("TooManyFunctions")
class NotebookGraphTest {
    @get:Rule
    val compose = createComposeRule()

    private val source = FakeNotebookSource()
    private val events = mutableListOf<String>()
    private lateinit var navController: NavHostController
    private lateinit var dispatcher: OnBackPressedDispatcher

    @Composable
    private fun Host(start: NotebookRoute) {
        navController = rememberNavController()
        dispatcher = checkNotNull(LocalOnBackPressedDispatcherOwner.current).onBackPressedDispatcher
        YanlisDefteriTheme {
            SynchronousImages {
                NavHost(navController, startDestination = start) {
                    notebookGraph(
                        navController = navController,
                        source = source,
                        onOpenQuestion = { events.add("open $it") },
                        onMakeA4 = { events.add("a4 $it") },
                        onSendAsPdf = { events.add("pdf $it") },
                        clock = TEST_CLOCK,
                    )
                }
            }
        }
    }

    private fun start(route: NotebookRoute = NotebookRoute()) = compose.setContent { Host(route) }

    private fun click(text: String) = compose.onNodeWithText(text).performClick()

    private fun tap(description: String) = compose.onNodeWithContentDescription(description).performClick()

    private fun shown(text: String) = compose.onNodeWithText(text).assertIsDisplayed()

    @Test
    fun filterAppliesOnlyWhenConfirmed() {
        start()

        tap("Süz")
        click("Fen")
        tap("Geri")
        shown("4 soru")

        tap("Süz")
        click("Fen")
        click("1 soruyu göster")
        shown("1 soru gösteriliyor, toplam 4")
        click("Süzmeyi temizle")
        shown("4 soru")
    }

    @Test
    fun routeParametersFilterTheNotebook() {
        start(NotebookRoute(topicId = "Basınç", bookName = "Yeni nesil deneme", testName = "Deneme 3"))

        shown("1 soru gösteriliyor, toplam 4")
        shown("Basınç · Yeni nesil deneme · Deneme 3")
    }

    @Test
    fun bulkTaggingWritesAndReturnsWithNotice() {
        start()
        click("Sık liste")
        tap("Üçgenler seç")
        tap("Olasılık seç")
        click("Etiketle")
        shown("2 soruyu etiketle")

        compose.onNodeWithText("Dikkatsizlik").performScrollTo().performClick()
        compose.mainClock.autoAdvance = false
        click("2 soruya uygula")
        repeat(60) { compose.mainClock.advanceTimeByFrame() }

        shown("2 soru güncellendi")
        shown("4 soru")
        compose.onNodeWithText("2 soru seçili").assertDoesNotExist()
        assertEquals(listOf(setOf("1", "2") to TagPatch(reason = MistakeReason.CARELESSNESS)), source.applied)
    }

    @Test
    fun leavingBulkTaggingWritesNothing() {
        start()
        click("Sık liste")
        tap("Üçgenler seç")
        click("Etiketle")
        click("Matematik")
        tap("Geri")

        shown("1 soru seçili")
        click("A4 yap")
        assertEquals(emptyList<Pair<Set<String>, TagPatch>>(), source.applied)
        assertEquals(listOf("a4 [2]"), events)
    }

    @Test
    fun searchAndTeacherListOpenAndReturn() {
        start()

        tap("Ara")
        compose.onNode(hasSetTextAction()).performTextInput("basınç")
        click("Basınç")
        tap("Geri")
        shown("4 soru")

        tap("Öğretmene sor listesi")
        shown("2 soru bekliyor")
        click("2 soruyu PDF yapıp gönder")
        tap("Geri")
        shown("4 soru")
        assertEquals(listOf("open 3", "pdf [1, 3]"), events)
    }

    @Test
    fun recreationKeepsFilterSelectionViewAndDraft() {
        val restoration = StateRestorationTester(compose)
        restoration.setContent { Host(NotebookRoute()) }
        click("Sık liste")
        click("Matematik 2")
        tap("Üçgenler seç")
        tap("Süz")
        click("Fen")

        restoration.emulateSavedInstanceStateRestore()

        shown("1 soruyu göster")
        tap("Geri")
        shown("2 soru gösteriliyor, toplam 4")
        shown("1 soru seçili")
        compose.onNodeWithText("Sık liste").assertIsDisplayed()
        assertEquals(Subject.MATH, source.data.value.first().subject)
    }

    private fun selectForTagging() {
        start()
        click("Sık liste")
        tap("Üçgenler seç")
        click("Etiketle")
    }

    private fun apply(button: String) {
        compose.mainClock.autoAdvance = false
        click(button)
        repeat(60) { compose.mainClock.advanceTimeByFrame() }
    }

    private fun question(id: String) = source.data.value.first { it.id == id }

    @Test
    fun systemBackIsIgnoredWhileSaving() {
        val gate = CompletableDeferred<Unit>()
        source.gate = gate
        selectForTagging()
        compose.onNodeWithText("Dikkatsizlik").performScrollTo().performClick()
        click("1 soruya uygula")

        compose.onNodeWithContentDescription("Geri").assertIsNotEnabled()
        compose.runOnUiThread { dispatcher.onBackPressed() }

        shown("1 soruyu etiketle")
        compose.onNodeWithContentDescription("Geri").assertIsNotEnabled()
        gate.complete(Unit)
        shown("4 soru")
    }

    @Test
    fun subjectAndTopicAreWrittenTogether() {
        selectForTagging()
        click("Fen")
        compose.onNodeWithText("Konu").performScrollTo().performClick()
        click("Basınç")

        apply("1 soruya uygula")

        assertEquals(Subject.SCIENCE to "Basınç", question("2").subject to question("2").topicId)
    }

    @Test
    fun changingOnlyTheSubjectClearsTheOldTopic() {
        selectForTagging()
        click("Fen")

        apply("1 soruya uygula")

        assertEquals(Subject.SCIENCE, question("2").subject)
        assertEquals(null, question("2").topicId)
        shown("Konusuz soru")
    }

    @Test
    fun subScreensKeepABackButtonWhileLoadingAndAfterAnError() {
        source.silent = true
        start()

        listOf(NotebookFilterRoute to "Süz", NotebookSearchRoute to "Ara", BulkTagRoute to "Etiketle").forEach { (route, title) ->
            compose.runOnUiThread { navController.navigate(route) }
            shown(title)
            compose.onNodeWithContentDescription("Yükleniyor").assertIsDisplayed()
            tap("Geri")
            shown("Defter")
        }
    }

    @Test
    fun subScreenErrorKeepsABackButton() {
        source.failReads = true
        start()

        compose.runOnUiThread { navController.navigate(NotebookSearchRoute) }

        shown("Sorular açılamadı")
        tap("Geri")
        shown("Defter")
    }
}
