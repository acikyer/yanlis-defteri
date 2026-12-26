package com.yanlisdefteri.app.ui.navigation

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.ComponentActivity
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.result.ActivityResultRegistry
import androidx.activity.result.ActivityResultRegistryOwner
import androidx.activity.result.contract.ActivityResultContract
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.junit4.AndroidComposeTestRule
import androidx.compose.ui.unit.dp
import androidx.core.app.ActivityOptionsCompat
import androidx.core.net.toUri
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.rules.ActivityScenarioRule
import com.yanlisdefteri.app.capture.CaptureOutbox
import com.yanlisdefteri.app.capture.QueueItem
import com.yanlisdefteri.app.pdf.PdfPageExporter
import com.yanlisdefteri.app.share.ShareIntentParser
import com.yanlisdefteri.app.share.SharedInbox
import com.yanlisdefteri.app.testing.FakeConnectivity
import com.yanlisdefteri.app.testing.FakeGallery
import com.yanlisdefteri.app.testing.FakeIntake
import com.yanlisdefteri.app.testing.FakeNotificationPermission
import com.yanlisdefteri.app.testing.FakePdfReader
import com.yanlisdefteri.app.testing.FakeQueue
import com.yanlisdefteri.app.testing.FakeSharpness
import com.yanlisdefteri.app.testing.fakeUri
import com.yanlisdefteri.app.ui.camera.CameraPermission
import com.yanlisdefteri.app.ui.camera.FakeCamera
import com.yanlisdefteri.app.ui.camera.PermissionState
import com.yanlisdefteri.app.ui.theme.YanlisDefteriTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import java.io.File
import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import java.util.UUID

typealias GraphRule = AndroidComposeTestRule<ActivityScenarioRule<ComponentActivity>, ComponentActivity>

/** Sistem pencerelerinin yerine geçer; seçilen dosyayı hemen döner. */
private class PickerRegistry :
    ActivityResultRegistry(),
    ActivityResultRegistryOwner {
    override val activityResultRegistry: ActivityResultRegistry = this

    override fun <I, O> onLaunch(
        requestCode: Int,
        contract: ActivityResultContract<I, O>,
        input: I,
        options: ActivityOptionsCompat?,
    ) {
        val answer: Any =
            if (contract is ActivityResultContracts.PickMultipleVisualMedia) {
                listOf(fakeUri(40), fakeUri(41))
            } else {
                "content://test/yeni.pdf".toUri()
            }
        dispatchResult(requestCode, answer)
    }
}

class CaptureGraphHarness(
    private val compose: GraphRule,
) {
    private val context: Context = ApplicationProvider.getApplicationContext()
    val intake = FakeIntake()
    val queue = FakeQueue()
    val connectivity = FakeConnectivity()
    val camera = FakeCamera()
    val pdfReader = FakePdfReader()
    val inbox = SharedInbox(ShareIntentParser(context.packageName) { "WhatsApp" })
    val labelled = mutableListOf<String>()
    var resultsOpened = 0
    lateinit var navController: NavHostController
        private set

    // Cihazda dosyalar testten teste kaldığından her kurulum boş klasörle başlar.
    private val root = File(context.cacheDir, "graph-${UUID.randomUUID()}")
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    val outbox = CaptureOutbox(File(root, "queue"), intake, scope, Dispatchers.Main, Dispatchers.Main)

    private val dependencies =
        CaptureDependencies(
            intake = intake,
            queue = queue,
            inbox = inbox,
            connectivity = connectivity,
            notifications = FakeNotificationPermission(),
            gallery = FakeGallery(),
            sharpness = FakeSharpness(),
            pdfReader = pdfReader,
            pdfExporter = PdfPageExporter(context.cacheDir),
            outbox = outbox,
            singleShotDir = File(root, "single"),
            loadThumbnail = { null },
            appScope = scope,
            clock = Clock.fixed(Instant.parse("2026-12-26T13:10:00Z"), ZoneId.of("UTC")),
            cameraDevice = { camera },
            cameraPermission = { CameraPermission(PermissionState.GRANTED, {}, {}) },
        )

    fun show(padded: Boolean = false) {
        compose.setContent {
            CompositionLocalProvider(LocalActivityResultRegistryOwner provides PickerRegistry()) {
                YanlisDefteriTheme {
                    navController = rememberNavController()
                    val insets = if (padded) Modifier.padding(start = 24.dp, end = 24.dp, bottom = 48.dp) else Modifier
                    Box(Modifier.fillMaxSize().background(Color.White).then(insets)) {
                        NavHost(navController, startDestination = HomeRoute) {
                            composable<HomeRoute> { Text("ana ekran") }
                            composable<ResultsRoute> { Text("sonuçlar") }
                            captureGraph(navController, dependencies, { resultsOpened++ }, { labelled += it })
                        }
                        SharedContentNavigator(inbox, navController)
                    }
                }
            }
        }
        compose.waitForIdle()
    }

    fun go(route: Any) {
        compose.runOnUiThread { navController.navigate(route) }
        compose.waitForIdle()
    }

    @SuppressLint("RestrictedApi") // Yığının tamamı yalnız bu listeden okunabiliyor.
    fun stack(): List<String> =
        compose.runOnIdle {
            navController.currentBackStack.value.mapNotNull { entry ->
                entry.destination.route
                    ?.substringBefore('/')
                    ?.substringBefore('?')
                    ?.substringAfterLast('.')
            }
        }

    fun setQueue(vararg items: QueueItem) {
        queue.items.value = items.toList()
    }

    fun share(
        type: String,
        uris: List<Uri>,
    ) {
        val intent =
            if (uris.size == 1) {
                Intent(Intent.ACTION_SEND).putExtra(Intent.EXTRA_STREAM, uris.single())
            } else {
                Intent(Intent.ACTION_SEND_MULTIPLE).putParcelableArrayListExtra(Intent.EXTRA_STREAM, ArrayList(uris))
            }
        compose.runOnUiThread { inbox.accept(intent.setType(type), null) }
        compose.waitForIdle()
    }

    fun systemBack() {
        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        compose.waitForIdle()
    }

    /** Geçiş başlamadan iki dokunuşu da aynı düğmeye gönderir. */
    fun doubleTap(node: SemanticsNodeInteraction) {
        val click = requireNotNull(node.fetchSemanticsNode().config[SemanticsActions.OnClick].action)
        compose.runOnUiThread {
            click()
            click()
        }
        compose.waitForIdle()
    }
}
