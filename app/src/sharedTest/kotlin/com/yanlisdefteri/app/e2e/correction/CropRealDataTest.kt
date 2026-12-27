@file:Suppress("InvalidPackageDeclaration", "ktlint:standard:package-name")

package com.yanlisdefteri.app.flow.correction

import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.flow.see
import com.yanlisdefteri.app.flow.tap
import com.yanlisdefteri.app.flow.tapDescription
import com.yanlisdefteri.app.flow.waitFor
import com.yanlisdefteri.app.flow.waitUntil
import com.yanlisdefteri.app.testing.Covers
import com.yanlisdefteri.app.testing.samples.SamplePage
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class CropRealDataTest {
    @get:Rule
    val compose = createEmptyComposeRule()

    private val flow by lazy { CorrectionFlow(compose) }
    private val robot get() = flow.robot

    @Before
    fun setUp() = flow.setUp()

    @After
    fun tearDown() = flow.tearDown()

    private fun openCrop() {
        robot.tap("Kırp")
        robot.see("Soruları ayır")
        robot.waitFor(hasContentDescription("1. çerçeve"))
    }

    @Test
    @Covers("KIR-06", "DUZ-04", "KIR-04")
    fun anAddedFrameIsCutAsItsOwnQuestion() {
        flow.seed(flow.sample(SamplePage.THREE_QUESTIONS))
        val before = flow.drafts()
        flow.openResults()
        robot.see("${before.size} soru hazır")
        robot.tapDescription("Soru 1, Konu yok")
        openCrop()
        robot.tap("Çerçeve ekle")

        robot.tap("${before.size + 1} soruyu ayrı ayrı kes")

        robot.see("${before.size + 1} soru hazır")
        flow.awaitProcessed()
        val after = flow.drafts()
        assertEquals(before.size + 1, after.size)
        assertTrue(after.map { it.id }.containsAll(before.map { it.id }))
    }

    @Test
    @Covers("KIR-07", "SON-07")
    fun aRejectedPhotoIsCutByHandIntoOneQuestion() {
        val photoId = flow.seed(flow.unreadablyBlurred()).single()
        flow.openResults()
        robot.see("Fotoğraf bulanık")
        robot.tap("Soruları elle ayır")
        robot.see("Soruları ayır")
        robot.waitFor(hasContentDescription("1. çerçeve"))

        robot.tap("1 soruyu kes")

        robot.see("1 soru hazır")
        robot.waitUntil { flow.problems().isEmpty() }
        assertEquals(listOf(photoId), flow.drafts().map { it.photoId })
    }

    @Test
    @Covers("KIR-08", "KIR-09", "KIR-05")
    fun aSavedQuestionIsReplacedOnlyAfterConfirmation() {
        flow.seed(flow.sample(SamplePage.THREE_QUESTIONS))
        flow.openResults()
        val count = flow.drafts().size
        robot.tap("$count soruyu deftere kaydet")
        robot.see("Defter")
        val before = flow.saved()
        val rows = hasText("Konusuz soru") and hasClickAction()
        robot.waitUntil { compose.onAllNodes(rows).fetchSemanticsNodes().size == count }
        compose.onAllNodes(rows).onFirst().performClick()
        robot.see("Soru bilgisi")
        robot.tapDescription("Görseli düzelt")
        robot.see("Düzeltme")
        openCrop()
        robot.tap("Çerçeveyi sil")
        robot.tap("Çerçeve ekle")
        robot.tap("$count soruyu ayrı ayrı kes")

        robot.see("1 soru silinecek")
        robot.tap("Vazgeç")
        compose.onNodeWithText("1 soru silinecek").assertDoesNotExist()
        assertEquals(before.map { it.id }, flow.saved().map { it.id })

        robot.tap("$count soruyu ayrı ayrı kes")
        robot.tap("Sil ve kes")

        robot.see("1 soru hazır")
        flow.awaitProcessed()
        val kept = flow.saved().map { it.id }
        assertEquals(count - 1, kept.size)
        val removed = before.single { it.id !in kept }
        assertFalse(flow.data.files.file(removed.imageFile).exists())
        assertEquals(1, flow.drafts().size)
    }
}
