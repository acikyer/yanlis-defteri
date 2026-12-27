package com.yanlisdefteri.app.ui.share

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isEnabled
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.lifecycle.SavedStateHandle
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.share.ShareIntentParser
import com.yanlisdefteri.app.share.SharedContent
import com.yanlisdefteri.app.share.SharedInbox
import com.yanlisdefteri.app.testing.FakeIntake
import com.yanlisdefteri.app.testing.offer
import com.yanlisdefteri.app.testing.sharedUris
import com.yanlisdefteri.app.testing.ui.DeadButtonProbe
import com.yanlisdefteri.app.testing.ui.ScreenAuditor
import com.yanlisdefteri.app.ui.setStage
import com.yanlisdefteri.core.model.Subject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.IOException

private const val AUTO = "Kendisi bulsun"
private const val IMPORT = "2 fotoğrafı işle"
private const val TIMEOUT_MS = 5_000L
private const val SAVE_FAILED = "Fotoğraflar kaydedilemedi. Telefonda yer açıp yeniden dene."
private const val SELECTED = "Seçili derse yeniden dokunmak seçimi değiştirmez"

/** Paylaşım ekranının durumları: listede olmayan, küçük ya da sessiz düğme kalmaz. */
@RunWith(AndroidJUnit4::class)
open class SharedPhotosAuditTest {
    @get:Rule
    val compose = createComposeRule()

    private val intake = FakeIntake()
    private val subjects = Subject.entries.map { it.shortName }.toSet()
    private var count = 2

    @Composable
    private fun Stage(log: (String) -> Unit) {
        val model =
            remember {
                val inbox = SharedInbox(ShareIntentParser("com.yanlisdefteri.app") { "WhatsApp" })
                if (count > 0) inbox.offer(SharedContent.Images(sharedUris(count), "WhatsApp"))
                val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
                SharedPhotosViewModel(inbox, intake, scope, SavedStateHandle())
            }
        SharedPhotosScreen(model, { log("geri") }, { log("eklendi") })
    }

    /** Açılamayan görseller arka planda yer tutucuya döner; ekran ancak o zaman durağandır. */
    private fun stage(): () -> Unit {
        val reset = compose.setStage { log -> Stage(log) }
        val open = {
            reset()
            compose.waitUntil(TIMEOUT_MS) { (1..count).all { cardSettled(it) } }
        }
        open()
        return open
    }

    private fun cardSettled(number: Int): Boolean =
        compose
            .onAllNodes(hasContentDescription("Gelen fotoğraf $number açılamadı"))
            .fetchSemanticsNodes()
            .isNotEmpty()

    private fun tap(text: String) {
        compose.onNodeWithText(text).performScrollTo().performClick()
        compose.waitForIdle()
    }

    private fun audit(vararg expected: String) {
        val result =
            ScreenAuditor(compose, listOf("Paylaşımla gelenler"), expected.toList(), mapOf("ders" to subjects)).audit()

        assertEquals(expected.sorted(), result.matched.map { it.code }.distinct().sorted())
    }

    @Test
    fun receivedPhotosListOnlyKnownButtons() {
        stage()

        audit("PAY-01", "PAY-02", "PAY-03", "PAY-04")
    }

    @Test
    fun emptyShareListsOnlyBack() {
        count = 0
        val reset = stage()
        audit("PAY-01")

        assertEquals(listOf("Geri"), DeadButtonProbe(compose, reset).probe())
    }

    @Test
    fun failedImportListsOnlyKnownButtonsAndNoneIsSilent() {
        val reset = stage()
        val settled = listOf(hasText(SAVE_FAILED), hasText(IMPORT) and isEnabled())
        val open = {
            intake.failure = IOException("disk dolu")
            reset()
            compose.onNodeWithText(IMPORT).performClick()
            // Hata ekrana yansımadan sürerse sonraki açılış başka bir ekranı ölçer.
            compose.waitUntil("kayıt hatası görünür ve düğme yeniden etkinleşir", TIMEOUT_MS) {
                settled.all { compose.onAllNodes(it).fetchSemanticsNodes().size == 1 }
            }
            intake.failure = null
        }
        open()
        audit("PAY-01", "PAY-02", "PAY-03", "PAY-04")

        val pressed = DeadButtonProbe(compose, open, mapOf(AUTO to SELECTED)).probe()

        assertEquals(subjects + "Geri" + IMPORT, pressed.toSet())
    }

    @Test
    fun noButtonWithAutomaticSubjectIsSilent() {
        val pressed = DeadButtonProbe(compose, stage(), mapOf(AUTO to SELECTED)).probe()

        assertEquals(subjects + "Geri" + IMPORT, pressed.toSet())
    }

    @Test
    fun letItFindIsNotSilentAfterChoosingASubject() {
        val reset = stage()
        val math = Subject.MATH.shortName
        val open = {
            reset()
            tap(math)
        }

        val pressed = DeadButtonProbe(compose, open, mapOf(math to SELECTED)).probe()

        assertEquals(subjects - math + AUTO + "Geri" + IMPORT, pressed.toSet())
    }
}
