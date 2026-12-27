@file:Suppress("InvalidPackageDeclaration", "ktlint:standard:package-name")

package com.yanlisdefteri.app.flow.correction

import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.flow.node
import com.yanlisdefteri.app.flow.see
import com.yanlisdefteri.app.flow.tap
import com.yanlisdefteri.app.flow.tapDescription
import com.yanlisdefteri.app.flow.waitFor
import com.yanlisdefteri.app.flow.waitUntil
import com.yanlisdefteri.app.testing.Covers
import com.yanlisdefteri.app.testing.samples.SamplePage
import com.yanlisdefteri.core.edit.ColorMode
import com.yanlisdefteri.data.db.QuestionStatus
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class RevertFlowTest {
    @get:Rule
    val compose = createEmptyComposeRule()

    private val flow by lazy { CorrectionFlow(compose) }
    private val robot get() = flow.robot

    @Before
    fun setUp() = flow.setUp()

    @After
    fun tearDown() = flow.tearDown()

    private fun openEditorFromNotebook() {
        flow.openHome()
        robot.tap("Defter")
        robot.tap(hasText(NO_TOPIC) and hasClickAction())
        robot.see("Soru bilgisi")
        robot.tapDescription("Görseli düzelt")
        robot.see("Düzeltme")
        robot.waitFor(hasContentDescription("Önce ve sonra"))
    }

    private fun save(expectedTurns: Int) {
        robot.tap("Tamam")
        robot.see("Soru bilgisi")
        robot.waitUntil { flow.saved().single().recipe.quarterTurns == expectedTurns }
    }

    @Test
    @Covers("AKIS-14", "DUZ-10", "DUZ-02", "DUZ-12")
    fun editsSurviveReopeningAndTheOriginalIsNeverTouched() {
        val photoId = flow.seed(flow.sample(SamplePage.CLEAN)).single()
        val original = flow.originalFile(photoId)
        val bytes = original.readBytes()
        flow.openResults()
        robot.tap("1 soruyu deftere kaydet")
        robot.see("Defter")
        val first = flow.saved().single()

        openEditorFromNotebook()
        robot.tap("Döndür")
        robot.tap("90° döndür")
        save(expectedTurns = (first.recipe.quarterTurns + 2) % 4)
        val edited = flow.saved().single()
        assertNotEquals(first.imageFile, edited.imageFile)
        assertArrayEquals(bytes, original.readBytes())

        flow.close()
        openEditorFromNotebook()
        robot.see("Elle düzeltildi. İstersen yine değiştir.")
        assertEquals(edited.recipe, flow.saved().single().recipe)

        robot.tapDescription("Orijinale dön")
        robot.see("Orijinal fotoğraf gösteriliyor, düzeltme uygulanmadı.")
        compose.onNodeWithContentDescription("Orijinale dön").assertIsNotEnabled()
        robot.tap("Tamam")
        robot.see("Soru bilgisi")
        robot.waitUntil { flow.saved().single().imageFile != edited.imageFile }
        val reverted = flow.saved().single()
        // Kırpma ve çeyrek tur geometridir, kalır; görüntü işlemlerinin hepsi kalkar.
        val expected = edited.recipe.copy(flatten = false, shadow = 0, contrast = 0, sharpness = 0, erasePen = false)
        assertEquals(expected.copy(color = ColorMode.COLOR, fineRotation = 0.0), reverted.recipe)
        assertArrayEquals(bytes, original.readBytes())

        flow.close()
        openEditorFromNotebook()
        robot.see("Orijinal fotoğraf gösteriliyor, düzeltme uygulanmadı.")
        robot.tap("Otomatik düzeltmeyi geri getir")
        robot.node(hasText("Tamam") and hasClickAction()).performClick()
        robot.see("Soru bilgisi")
        robot.waitUntil { flow.saved().single().imageFile != reverted.imageFile }
        // Geri getirilen kırpma, kayan nokta payıyla ilk otomatik kırpmadır.
        val restored = flow.saved().single().recipe
        assertEquals(first.recipe.copy(crop = null), restored.copy(crop = null))
        val (wanted, actual) = checkNotNull(first.recipe.crop) to checkNotNull(restored.crop)
        assertArrayEquals(
            doubleArrayOf(wanted.left, wanted.top, wanted.right, wanted.bottom),
            doubleArrayOf(actual.left, actual.top, actual.right, actual.bottom),
            1e-9,
        )
        assertArrayEquals(bytes, original.readBytes())
    }

    @Test
    @Covers("DUZ-13", "DUZ-14", "DUZ-01", "SON-02")
    fun leavingWithoutSavingKeepsTheStoredQuestion() {
        flow.seed(flow.sample(SamplePage.CLEAN))
        val before = flow.drafts().single()
        flow.openResults()
        robot.tapDescription("Soru 1, Konu yok")
        robot.see("Düzeltme")
        robot.tap("Döndür")

        robot.tapDescription("Geri")
        robot.see("Değişiklikler kaydedilmedi")
        robot.tap("Düzeltmeye devam et")
        robot.waitFor(hasContentDescription("Döndür ayarı"))
        robot.see("Elle değiştirdin. Kaydetmek için Tamam'a dokun.")

        robot.tapDescription("Geri")
        robot.tap("Kaydetmeden çık")

        robot.see("1 soru hazır")
        val after = flow.drafts().single()
        assertEquals(before.recipe, after.recipe)
        assertEquals(before.imageFile, after.imageFile)
        assertEquals(QuestionStatus.DRAFT, after.status)
    }

    private companion object {
        const val NO_TOPIC = "Konusuz soru"
    }
}
