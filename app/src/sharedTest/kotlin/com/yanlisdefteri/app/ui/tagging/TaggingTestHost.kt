package com.yanlisdefteri.app.ui.tagging

import android.net.Uri
import androidx.activity.ComponentActivity
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.result.ActivityResultRegistry
import androidx.activity.result.ActivityResultRegistryOwner
import androidx.activity.result.contract.ActivityResultContract
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.junit4.AndroidComposeTestRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.core.app.ActivityOptionsCompat
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.test.ext.junit.rules.ActivityScenarioRule
import com.yanlisdefteri.app.ui.navigation.HomeRoute
import com.yanlisdefteri.app.ui.navigation.QuestionInfoRoute
import com.yanlisdefteri.app.ui.navigation.taggingGraph
import com.yanlisdefteri.app.ui.theme.YanlisDefteriTheme

const val HOME_TEXT = "Gelinen ekran"
const val PICKED_URI = "content://fotograf/1"

typealias ActivityRule = AndroidComposeTestRule<ActivityScenarioRule<ComponentActivity>, ComponentActivity>

/** Ekranı gerçek gezinme grafında açar; sistem pencereleri yerine çağrılar kaydedilir. */
class TaggingTestHost(
    private val compose: ActivityRule,
    val gateway: FakeTaggingGateway = FakeTaggingGateway(),
) {
    lateinit var navController: NavHostController
    val shared = mutableListOf<String>()
    var cameraRequests = 0
    var pickerRequests = 0

    /** Paylaşma ve kamera gerçekteki gibi ekranı arkaya alsın. */
    var leaveOnExit = false

    private fun leave() {
        if (leaveOnExit) navController.navigate(HomeRoute)
    }

    private val registry =
        object : ActivityResultRegistry() {
            override fun <I, O> onLaunch(
                requestCode: Int,
                contract: ActivityResultContract<I, O>,
                input: I,
                options: ActivityOptionsCompat?,
            ) {
                pickerRequests++
                dispatchResult(requestCode, Uri.parse(PICKED_URI))
            }
        }

    fun open(): TaggingTestHost {
        val owner =
            object : ActivityResultRegistryOwner {
                override val activityResultRegistry = registry
            }
        compose.setContent {
            YanlisDefteriTheme {
                CompositionLocalProvider(LocalActivityResultRegistryOwner provides owner) {
                    navController = rememberNavController()
                    NavHost(navController, startDestination = HomeRoute) {
                        composable<HomeRoute> { Text(HOME_TEXT) }
                        taggingGraph(
                            navController = navController,
                            gateway = gateway,
                            onShare = {
                                shared += it.questionId
                                leave()
                            },
                            onEditImage = {},
                            onTakeSolutionPhoto = {
                                cameraRequests++
                                leave()
                            },
                        )
                    }
                }
            }
        }
        openQuestion()
        return this
    }

    fun openQuestion(id: String = "q5") {
        compose.runOnUiThread { navController.navigate(QuestionInfoRoute(id)) }
        compose.waitForIdle()
    }

    fun tap(text: String) {
        compose.onNodeWithText(text).performClick()
        compose.waitForIdle()
    }

    fun scrollAndTap(text: String) {
        compose.onNodeWithText(text).performScrollTo().performClick()
        compose.waitForIdle()
    }

    fun systemBack() {
        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        compose.waitForIdle()
    }

    fun cameraReturns(path: String) {
        compose.runOnUiThread { navController.currentBackStackEntry?.savedStateHandle?.set("captured_photo_path", path) }
        compose.waitForIdle()
    }
}
