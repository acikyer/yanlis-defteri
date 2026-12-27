package com.yanlisdefteri.app.e2e.display

import android.content.res.Configuration
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasStateDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.testing.Covers
import com.yanlisdefteri.app.testing.fakeUri
import com.yanlisdefteri.app.ui.gallery.galleryPermissions
import com.yanlisdefteri.app.ui.navigation.CameraRoute
import com.yanlisdefteri.app.ui.navigation.CaptureGraphHarness
import com.yanlisdefteri.app.ui.navigation.GalleryRoute
import com.yanlisdefteri.app.ui.navigation.PdfPagesRoute
import com.yanlisdefteri.core.model.Subject
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.io.IOException

private const val LOAD_MS = 5_000L

/** AKIS-29: çekim, galeri, PDF ve paylaşım girdileri etkinlik yeniden kurulunca korunur. */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w360dp-h640dp-port-notnight-xhdpi")
class CaptureSurvivalE2eTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val graph by lazy { CaptureGraphHarness(compose) }

    private fun survives(assertKept: () -> Unit) =
        RobolectricDisplayChanger.assertSurvives(graph::recreate, ::configuration, assertKept)

    private fun configuration(): Configuration {
        lateinit var current: Configuration
        compose.activityRule.scenario.onActivity { current = Configuration(it.resources.configuration) }
        return current
    }

    /** Izgara arka planda yüklenir; hücresi yalnız kaydırılınca kurulur. */
    private fun scrolled(description: String): SemanticsNodeInteraction {
        compose.waitUntil(LOAD_MS) { compose.onAllNodes(hasScrollToNodeAction()).fetchSemanticsNodes().isNotEmpty() }
        compose.onNode(hasScrollToNodeAction()).performScrollToNode(hasContentDescription(description))
        return compose.onNodeWithContentDescription(description)
    }

    private fun pick(description: String) {
        scrolled(description).performClick()
        compose.waitForIdle()
    }

    // Çekim arka planda eklenir; waitForIdle o işi beklemez.
    private fun waitText(text: String) =
        compose.waitUntil(10_000) { compose.onAllNodesWithText(text, substring = true).fetchSemanticsNodes().isNotEmpty() }

    private fun shoot() {
        compose.onNodeWithContentDescription("Fotoğraf çek").performClick()
        compose.waitForIdle()
    }

    @Test
    @Covers("AKIS-29")
    fun cameraCaptureCount() {
        graph.show()
        graph.go(CameraRoute())
        shoot()
        waitText("1 soru çekildi")
        shoot()
        waitText("2 soru çekildi")

        survives { compose.onNodeWithText("2 soru çekildi").assertExists() }
    }

    @Test
    @Covers("AKIS-29")
    fun unsentCaptureAndItsExitWarning() {
        graph.intake.failure = IOException("sıra yazılamadı")
        graph.show()
        graph.go(CameraRoute())
        shoot()
        waitText("Fotoğraf kaydedilemedi. Telefonda yer açıp yeniden dene.")
        compose.onNodeWithContentDescription("Kapat").performClick()
        waitText("1 fotoğraf eklenemedi")

        survives { compose.onNodeWithText("1 fotoğraf eklenemedi", substring = true).assertExists() }
    }

    @Test
    @Covers("AKIS-29")
    fun gallerySelectionAndItsOrder() {
        graph.gallery.ids = listOf(1L, 2L, 3L)
        graph.system.granted += galleryPermissions()
        graph.show()
        graph.go(GalleryRoute)
        pick("Fotoğraf 2")
        pick("Fotoğraf 1")

        survives {
            scrolled("Fotoğraf 2").assert(hasStateDescription("1. sırada seçili"))
            scrolled("Fotoğraf 1").assert(hasStateDescription("2. sırada seçili"))
            scrolled("Fotoğraf 3").assertIsOff()
        }
    }

    @Test
    @Covers("AKIS-29")
    fun pdfPageSelection() {
        graph.show()
        graph.go(PdfPagesRoute("content://test/deneme.pdf"))
        pick("Sayfa 2")
        pick("Sayfa 5")

        survives {
            scrolled("Sayfa 2").assertIsOn()
            scrolled("Sayfa 5").assertIsOn()
            scrolled("Sayfa 3").assertIsOff()
        }
    }

    @Test
    @Covers("AKIS-29")
    fun sharedPhotosAndTheirSubject() {
        graph.show()
        graph.share("image/jpeg", listOf(fakeUri(1), fakeUri(2)))
        val subject = hasText(Subject.SCIENCE.shortName) and isSelectable()
        compose.onNode(subject).performScrollTo().performClick()
        compose.waitForIdle()

        survives {
            compose.onNodeWithText("2 fotoğraf geldi").assertExists()
            compose.onNodeWithText("2 fotoğrafı işle").assertExists()
            compose.onNode(subject).performScrollTo().assertIsSelected()
        }
    }
}
