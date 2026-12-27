package com.yanlisdefteri.app.e2e.correction

import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.result.ActivityResultRegistry
import androidx.activity.result.ActivityResultRegistryOwner
import androidx.activity.result.contract.ActivityResultContract
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.ComposeContentTestRule
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.core.app.ActivityOptionsCompat
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.yanlisdefteri.app.testing.ui.setResettableContent
import com.yanlisdefteri.app.ui.components.LocalImageContext
import com.yanlisdefteri.app.ui.navigation.CAPTURED_PHOTO_PATH
import com.yanlisdefteri.app.ui.navigation.DuplicateRoute
import com.yanlisdefteri.app.ui.navigation.HomeRoute
import com.yanlisdefteri.app.ui.navigation.QuestionInfoRoute
import com.yanlisdefteri.app.ui.navigation.taggingGraph
import com.yanlisdefteri.app.ui.tagging.FakeTaggingGateway
import com.yanlisdefteri.app.ui.tagging.MATH_TOPICS
import com.yanlisdefteri.app.ui.tagging.QuestionInfo
import com.yanlisdefteri.app.ui.tagging.SAMPLE_INFO
import com.yanlisdefteri.app.ui.tagging.SCIENCE_TOPICS
import com.yanlisdefteri.app.ui.tagging.samplePhoto
import com.yanlisdefteri.app.ui.theme.YanlisDefteriTheme
import com.yanlisdefteri.core.model.Difficulty
import com.yanlisdefteri.core.model.MistakeReason
import com.yanlisdefteri.core.model.QuestionKind
import com.yanlisdefteri.core.model.Subject
import kotlinx.coroutines.Dispatchers
import kotlinx.serialization.Serializable

internal const val INFO_SECTION = "Soru bilgisi"
internal const val LESSON_SECTION = "Ders ve konu seçme"
internal const val BOOK_SECTION = "Kitap ve test girme"

internal val CATALOG_VALUES =
    mapOf(
        "ders" to Subject.entries.flatMap { listOf(it.displayName, it.mediumName, it.shortName) }.toSet(),
        "konu" to (MATH_TOPICS + SCIENCE_TOPICS).map { it.name }.toSet(),
        "soru tipi" to QuestionKind.entries.map { it.displayName }.toSet(),
        "zorluk" to Difficulty.entries.map { it.displayName }.toSet(),
        "hata nedeni" to MistakeReason.entries.map { it.displayName }.toSet(),
        "kitap" to setOf("Matematik soru bankası", "Yeni nesil deneme", "Işık fen soru bankası"),
    )

/** Dış ekrana çıkışlar gerçek uygulamadaki gibi görünür bir değişiklik olsun diye işaret ekranına gider. */
@Serializable
private data class OutsideRoute(
    val name: String,
)

/** Soru bilgisi grafını sahte geçitle açar; [open] her çağrıda baştan kurup [steps] ile istenen duruma getirir. */
internal class InfoScreens(
    private val compose: ComposeContentTestRule,
    private val info: () -> QuestionInfo? = { SAMPLE_INFO },
    private val arrange: FakeTaggingGateway.() -> Unit = {},
    private val steps: InfoScreens.() -> Unit = {},
) {
    private lateinit var controller: NavHostController
    private lateinit var current: FakeTaggingGateway
    private val reset by lazy { compose.setResettableContent { Content() } }

    fun open() {
        reset()
        compose.waitForIdle()
        steps()
    }

    @Composable
    private fun Content() {
        val gateway = remember { FakeTaggingGateway(info()).apply(arrange) }
        current = gateway
        val navController = rememberNavController()
        controller = navController
        val owner =
            remember {
                val registry =
                    object : ActivityResultRegistry() {
                        override fun <I, O> onLaunch(
                            requestCode: Int,
                            contract: ActivityResultContract<I, O>,
                            input: I,
                            options: ActivityOptionsCompat?,
                        ) = navController.navigate(OutsideRoute("galeri"))
                    }
                object : ActivityResultRegistryOwner {
                    override val activityResultRegistry = registry
                }
            }
        YanlisDefteriTheme {
            CompositionLocalProvider(
                LocalActivityResultRegistryOwner provides owner,
                LocalImageContext provides Dispatchers.Unconfined,
            ) {
                NavHost(navController, startDestination = HomeRoute) {
                    composable<HomeRoute> { Text(HOME) }
                    composable<OutsideRoute> { Text("sistem ekranı") }
                    composable<DuplicateRoute> { Text("aynı soru ekranı") }
                    taggingGraph(
                        navController = navController,
                        gateway = gateway,
                        onShare = { navController.navigate(OutsideRoute("paylaşma")) },
                        onTakeSolutionPhoto = { navController.navigate(OutsideRoute("kamera")) },
                        onEditImage = { navController.navigate(OutsideRoute("düzeltme")) },
                    )
                }
            }
        }
        LaunchedEffect(navController) { navController.navigate(QuestionInfoRoute("q5")) }
    }

    /** Kamera ekranı yolu bu ekranın kaydına yazarak döner. */
    fun returnPhoto(path: String) {
        compose.runOnIdle { controller.currentBackStackEntry?.savedStateHandle?.set(CAPTURED_PHOTO_PATH, path) }
        compose.waitForIdle()
    }

    /** Hata göründükten sonra depo düzelir; "yeniden dene" düğmeleri gerçekten sonuç versin. */
    fun recover() {
        compose.waitForIdle()
        current.writeFails = false
        current.loadFails = false
    }

    fun tap(text: String) {
        compose.onNode(hasText(text)).performClick()
        compose.waitForIdle()
    }

    fun scrollAndTap(text: String) {
        compose.onNode(hasText(text)).performScrollTo().performClick()
        compose.waitForIdle()
    }

    fun tapDescribed(description: String) {
        compose.onNode(hasContentDescription(description)).performClick()
        compose.waitForIdle()
    }

    fun type(
        label: String,
        text: String,
    ) {
        compose.onNode(hasSetTextAction() and hasText(label)).performTextInput(text)
        compose.waitForIdle()
    }
}

internal val withSolution = { SAMPLE_INFO.copy(solutionPath = samplePhoto("audit")) }
