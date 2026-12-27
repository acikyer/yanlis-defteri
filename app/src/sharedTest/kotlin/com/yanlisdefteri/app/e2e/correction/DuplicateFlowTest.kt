@file:Suppress("InvalidPackageDeclaration", "ktlint:standard:package-name")

package com.yanlisdefteri.app.flow.correction

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isEnabled
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.flow.see
import com.yanlisdefteri.app.flow.tap
import com.yanlisdefteri.app.flow.tapDescription
import com.yanlisdefteri.app.flow.waitFor
import com.yanlisdefteri.app.flow.waitUntil
import com.yanlisdefteri.app.testing.Covers
import com.yanlisdefteri.app.testing.samples.SamplePage
import com.yanlisdefteri.data.db.DuplicateDecision
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class DuplicateFlowTest {
    @get:Rule
    val compose = createEmptyComposeRule()

    private val flow by lazy { CorrectionFlow(compose) }
    private val robot get() = flow.robot

    @Before
    fun setUp() = flow.setUp()

    @After
    fun tearDown() = flow.tearDown()

    /** Sayfa önce deftere girer, sonra aynı baytlarla bir kez daha paylaşılır. */
    private fun addSamePhotoTwice(): String {
        flow.shareAndProcess(flow.sample(SamplePage.CLEAN))
        robot.tap("1 soruyu deftere kaydet")
        robot.see("Defter")
        val first = flow.saved().single().id
        flow.shareAndProcess(flow.sample(SamplePage.DUPLICATE))
        robot.see("1 soru defterde zaten var")
        assertEquals(first, flow.drafts().single().duplicateOfId)
        return first
    }

    private fun openWarning() {
        robot.tap(hasText("1 soru defterde zaten var"))
        robot.see("Bu soru defterde var")
        robot.waitFor(hasText(DISCARD) and isEnabled())
    }

    @Test
    @Covers("AKIS-13", "SON-03", "AYN-02")
    fun theNewCopyIsDroppedAndTheNotebookKeepsItsQuestion() {
        val first = addSamePhotoTwice()
        openWarning()

        robot.tap(DISCARD)

        robot.see("Sonuç yok")
        assertTrue(flow.drafts().isEmpty())
        assertEquals(listOf(first), flow.saved().map { it.id })
        assertTrue(flow.data.files.file(flow.saved().single().imageFile).length() > 0)
    }

    @Test
    @Covers("AKIS-13", "AYN-03", "AYN-01")
    fun bothQuestionsStayWhenTheyAreCalledDifferent() {
        val first = addSamePhotoTwice()
        openWarning()

        robot.tapDescription("Geri")
        robot.see("1 soru defterde zaten var")
        assertNull(flow.drafts().single().duplicateDecision)

        openWarning()
        robot.tap("Farklı soru, ikisi de kalsın")

        robot.see("1 soru hazır")
        robot.waitUntil { flow.drafts().single().duplicateDecision == DuplicateDecision.KEEP_BOTH }
        compose.onNodeWithText("1 soru defterde zaten var").assertDoesNotExist()
        robot.tap("1 soruyu deftere kaydet")
        robot.see("Defter")
        assertEquals(2, flow.saved().size)
        assertTrue(first in flow.saved().map { it.id })
    }

    @Test
    @Covers("SON-08", "SON-09", "SON-06")
    fun savingAnUndecidedCopyAsksAndASecondTapAddsNothing() {
        // Benzerlik yalnız defterdekilere bakılır; ilk kopya önce kaydedilir.
        flow.seed(flow.sample(SamplePage.CLEAN))
        flow.openResults()
        robot.tap("1 soruyu deftere kaydet")
        robot.see("Defter")
        flow.seed(flow.sample(SamplePage.DUPLICATE))
        flow.openResults()
        robot.see("1 soru defterde zaten var")

        robot.tap("1 soruyu deftere kaydet")
        robot.see("1 soru defterde zaten var, yine de eklensin mi?")
        robot.tap("Vazgeç")
        compose.onNodeWithText("1 soru defterde zaten var, yine de eklensin mi?").assertDoesNotExist()
        assertEquals(1, flow.saved().size)
        assertEquals(1, flow.drafts().size)
        assertNull(flow.drafts().single().duplicateDecision)

        robot.tap("1 soruyu deftere kaydet")
        val confirm = compose.onNodeWithText("Yine de ekle").fetchSemanticsNode()
        val click = checkNotNull(confirm.config[SemanticsActions.OnClick].action)
        compose.runOnUiThread {
            click()
            click()
        }

        robot.see("Defter")
        robot.waitUntil {
            compose.onAllNodes(hasContentDescription("Konusuz soru seç")).fetchSemanticsNodes().size == 2
        }
        assertEquals(2, flow.saved().size)
        assertTrue(flow.drafts().isEmpty())
        // Onay kararı da yazar; soru bilgisinde uyarı yeniden çıkmaz.
        val added = flow.saved().single { it.duplicateOfId != null }
        assertEquals(DuplicateDecision.KEEP_BOTH, added.duplicateDecision)
    }

    private companion object {
        const val DISCARD = "Yenisini ekleme"
    }
}
