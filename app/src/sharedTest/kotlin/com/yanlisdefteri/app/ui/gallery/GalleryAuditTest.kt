package com.yanlisdefteri.app.ui.gallery

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.lifecycle.SavedStateHandle
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.testing.FakeGallery
import com.yanlisdefteri.app.testing.FakeIntake
import com.yanlisdefteri.app.testing.FakeSharpness
import com.yanlisdefteri.app.testing.ui.DeadButtonProbe
import com.yanlisdefteri.app.testing.ui.ScreenAuditor
import com.yanlisdefteri.app.ui.SystemSpy
import com.yanlisdefteri.app.ui.setStage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.IOException

private const val PDF = "PDF’ten al"
private const val CAMERA = "Kamerayı aç"

/** Fotoğraf seçme ekranının durumları: listede olmayan, küçük ya da sessiz düğme kalmaz. */
@RunWith(AndroidJUnit4::class)
@Suppress("TooManyFunctions") // Her liste kodu ve ekran durumu ayrı test ister.
open class GalleryAuditTest {
    @get:Rule
    val compose = createComposeRule()

    private val gallery = FakeGallery()
    private val intake = FakeIntake()

    @Composable
    private fun Stage(log: (String) -> Unit) {
        val model =
            remember {
                val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
                GalleryViewModel(SavedStateHandle(), gallery, FakeSharpness(), intake, scope)
            }
        GalleryScreen(model, { log("geri") }, { log("kamera") }, { log("pdf") }, { log("eklendi") })
    }

    private fun stage(configure: SystemSpy.() -> Unit = { granted += galleryPermissions().first() }): () -> Unit =
        compose.setStage(configure) { log -> Stage(log) }

    private fun tap(text: String) {
        compose.onNodeWithText(text).performClick()
        compose.waitForIdle()
    }

    private fun audit(vararg expected: String) {
        val result = ScreenAuditor(compose, listOf("Fotoğraf seçme"), expected.toList()).audit()

        assertEquals(expected.sorted(), result.matched.map { it.code }.sorted())
    }

    private fun probe(open: () -> Unit): Set<String> = DeadButtonProbe(compose, open).probe().toSet()

    @Test
    fun emptyGalleryListsOnlyKnownButtons() {
        stage()

        audit("EKL-01", "EKL-02", "EKL-03", "EKL-05")
    }

    @Test
    fun selectedPhotosListOnlyKnownButtons() {
        gallery.ids = listOf(1L, 2L, 3L)
        stage()
        compose.onNodeWithContentDescription("Fotoğraf 1").performClick()

        audit("EKL-01", "EKL-02", "EKL-03", "EKL-04", "EKL-05")
    }

    @Test
    fun failedReadListsOnlyKnownButtonsAndNoneIsSilent() {
        val reset = stage()
        val open = {
            gallery.failure = IOException("okunamadı")
            reset()
            gallery.failure = null
        }
        gallery.ids = listOf(1L)
        open()
        gallery.failure = IOException("okunamadı")
        reset()
        audit("EKL-01", "EKL-02", "EKL-03", "EKL-05", "EKL-10")

        assertEquals(setOf("Geri", PDF, CAMERA, "Yeniden dene"), probe(open))
    }

    @Test
    fun missingPermissionListsOnlyKnownButtonsAndNoneIsSilent() {
        val reset = stage {}
        audit("EKL-01", "EKL-02", "EKL-03", "EKL-06", "EKL-08")

        assertEquals(setOf("Geri", PDF, CAMERA, "İzin ver", "Sistem galerisinden seç"), probe(reset))
    }

    @Test
    fun permanentDenialListsOnlyKnownButtonsAndNoneIsSilent() {
        val reset = stage { denyPermissions = true }
        val open = {
            reset()
            tap("İzin ver")
        }
        open()
        audit("EKL-01", "EKL-02", "EKL-03", "EKL-07", "EKL-08")

        assertEquals(setOf("Geri", PDF, CAMERA, "Ayarları aç", "Sistem galerisinden seç"), probe(open))
    }

    @Test
    fun partialAccessListsOnlyKnownButtonsAndNoneIsSilent() {
        gallery.ids = listOf(1L)
        val reset = stage { granted += galleryPermissions().last() }
        audit("EKL-01", "EKL-02", "EKL-03", "EKL-04", "EKL-05", "EKL-09")

        val pressed = probe(reset)

        assertEquals(setOf("Geri", PDF, CAMERA, "Başka fotoğraf seç", "Fotoğraf 1"), pressed)
    }

    @Test
    fun noButtonWithASelectionIsSilent() {
        gallery.ids = listOf(1L, 2L)
        val reset = stage()
        val open = {
            reset()
            compose.onNodeWithContentDescription("Fotoğraf 1").performClick()
            compose.waitForIdle()
        }

        val pressed = probe(open)

        assertEquals(setOf("Geri", PDF, CAMERA, "Fotoğraf 1", "Fotoğraf 2", "1 fotoğrafı işle"), pressed)
    }
}
