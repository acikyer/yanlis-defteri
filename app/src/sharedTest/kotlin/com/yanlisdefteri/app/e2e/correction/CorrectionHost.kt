@file:Suppress("InvalidPackageDeclaration", "ktlint:standard:package-name")

package com.yanlisdefteri.app.flow.correction

import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.ComposeContentTestRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.yanlisdefteri.app.share.QuestionSharer
import com.yanlisdefteri.app.testing.ui.scrollIntoView
import com.yanlisdefteri.app.testing.ui.setResettableContent
import com.yanlisdefteri.app.ui.components.LocalImageContext
import com.yanlisdefteri.app.ui.edit.CropSource
import com.yanlisdefteri.app.ui.edit.EditGateway
import com.yanlisdefteri.app.ui.edit.EditPreview
import com.yanlisdefteri.app.ui.edit.EditSettings
import com.yanlisdefteri.app.ui.edit.EditSource
import com.yanlisdefteri.app.ui.edit.FakeEditGateway
import com.yanlisdefteri.app.ui.navigation.CameraRoute
import com.yanlisdefteri.app.ui.navigation.CorrectionDependencies
import com.yanlisdefteri.app.ui.navigation.HomeRoute
import com.yanlisdefteri.app.ui.navigation.NotebookRoute
import com.yanlisdefteri.app.ui.navigation.correctionGraph
import com.yanlisdefteri.app.ui.results.DuplicatePair
import com.yanlisdefteri.app.ui.results.FakeResultsGateway
import com.yanlisdefteri.app.ui.results.PAST_DAY
import com.yanlisdefteri.app.ui.results.ResultsGateway
import com.yanlisdefteri.app.ui.results.ResultsSnapshot
import com.yanlisdefteri.app.ui.results.draft
import com.yanlisdefteri.app.ui.results.failed
import com.yanlisdefteri.app.ui.results.pair
import com.yanlisdefteri.app.ui.tagging.FakeTaggingGateway
import com.yanlisdefteri.app.ui.theme.YanlisDefteriTheme
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow

/** Her çizimde aynı dpi: değişiklik yalnız görüntüdeyse denetim bunu görsün. */
private class SteadyPreviews(
    private val fake: FakeEditGateway,
    private var failOnce: Boolean,
    private var failPreviewOnce: Boolean,
) : EditGateway by fake {
    private fun failFirst() {
        val fail = failOnce
        failOnce = false
        check(!fail) { "okunamadı" }
    }

    override suspend fun load(questionId: String): EditSource? {
        failFirst()
        return fake.load(questionId)
    }

    override suspend fun loadPhoto(photoId: String): CropSource? {
        failFirst()
        return fake.loadPhoto(photoId)
    }

    override suspend fun preview(
        questionId: String,
        settings: EditSettings,
    ): EditPreview {
        val fail = failPreviewOnce
        failPreviewOnce = false
        check(!fail) { "işlenemedi" }
        return fake.preview(questionId, settings).let { EditPreview(it.before, it.after, fake.dpi) }
    }
}

internal fun sampleResults() =
    FakeResultsGateway(
        ResultsSnapshot(
            listOf(draft("1"), draft("2", topic = null), draft("3", duplicateOf = "50")),
            listOf(failed("8"), failed("9", reason = null)),
            processingCount = 1,
        ),
    ).also { it.pairs.value = mapOf("3" to pair(addedOn = PAST_DAY)) }

private class SteadyResults(
    private val real: ResultsGateway,
    private var failOnce: Boolean,
) : ResultsGateway by real {
    override fun observe(): Flow<ResultsSnapshot> = failingFirst(real.observe())

    override fun observeDuplicate(questionId: String): Flow<DuplicatePair?> = failingFirst(real.observeDuplicate(questionId))

    private fun <T> failingFirst(source: Flow<T>): Flow<T> =
        flow {
            val fail = failOnce
            failOnce = false
            if (fail) throw IOException("okunamadı")
            emitAll(source)
        }
}

/** Sahte kapılarla; [reset] her şeyi baştan kurar. */
internal class CorrectionHost(
    private val compose: ComposeContentTestRule,
) {
    var results: () -> FakeResultsGateway = ::sampleResults
    var failFirstResults = false
    var edit: () -> FakeEditGateway = ::FakeEditGateway
    /** İlk okuma düşer, yeniden deneme başarır. */
    var failFirstLoad = false
    var failFirstPreview = false
    private lateinit var restart: () -> Unit

    fun show(start: Any) {
        restart =
            compose.setResettableContent {
                // Görsel aynı iş parçacığında çözülsün; yoksa ekran basışsız da değişir.
                CompositionLocalProvider(LocalImageContext provides Dispatchers.Unconfined) {
                    YanlisDefteriTheme {
                        val navController = rememberNavController()
                        val dependencies =
                            remember {
                                val editing = SteadyPreviews(edit(), failFirstLoad, failFirstPreview)
                                val listing = SteadyResults(results(), failFirstResults)
                                CorrectionDependencies(editing, FakeTaggingGateway(), listing, QuestionSharer {})
                            }
                        var started by rememberSaveable { mutableStateOf(false) }
                        NavHost(navController, startDestination = HomeRoute) {
                            composable<HomeRoute> {
                                Text("ana ekran")
                                LaunchedEffect(Unit) {
                                    if (!started) {
                                        started = true
                                        navController.navigate(start)
                                    }
                                }
                            }
                            composable<CameraRoute> { Text("kamera ekranı") }
                            composable<NotebookRoute> { Text("defter ekranı") }
                            correctionGraph(navController, dependencies)
                        }
                    }
                }
            }
        settle()
    }

    fun reset() {
        restart()
        settle()
    }

    // Geçiş sürerken ana ekran da ağaçtadır; denetim yalnız açılan ekrana baksın.
    private fun settle() {
        compose.waitForIdle()
        compose.waitUntil { compose.onAllNodesWithText("ana ekran").fetchSemanticsNodes().isEmpty() }
    }

    fun tap(text: String) {
        compose.onNodeWithText(text).performClick()
        compose.waitForIdle()
    }

    fun scrollTap(text: String) {
        // Tembel listede öğe kaydırılana kadar kurulmaz; iç içe kaydırmada bütün zincir getirilir.
        if (compose.onAllNodesWithText(text).fetchSemanticsNodes().isEmpty()) {
            compose.onNode(hasScrollToNodeAction()).performScrollToNode(hasText(text))
        }
        compose.scrollIntoView(compose.onNodeWithText(text).fetchSemanticsNode().id)
        compose.onNodeWithText(text).performClick()
        compose.waitForIdle()
    }

    fun tapDescription(description: String) {
        compose.onNodeWithContentDescription(description).performClick()
        compose.waitForIdle()
    }
}
