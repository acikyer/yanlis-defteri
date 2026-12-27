package com.yanlisdefteri.app.ui.pdf

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.pdf.PdfProblem
import com.yanlisdefteri.app.testing.captureScreen
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PdfProblemTest {
    @get:Rule
    val compose = createComposeRule()

    private val events = mutableListOf<String>()

    private fun assertProblem(
        problem: PdfProblem,
        message: String,
    ) {
        val state = PdfPagesUiState(loading = false, problem = problem)
        compose.captureScreen("pdf-${problem.name.lowercase(Locale.ROOT)}") {
            PdfPagesContent(
                state = state,
                loadPreview = { _, _ -> null },
                onBack = { events += "back" },
                onPickAnother = { events += "another" },
                onToggle = { events += "toggle $it" },
                onSubmit = { events += "submit" },
            )
        }

        compose.onNodeWithText(message).assertIsDisplayed()
        compose.onNodeWithText("Başka PDF seç").performClick()
        assertEquals(listOf("another"), events)
    }

    @Test
    fun encryptedProblem() = assertProblem(PdfProblem.ENCRYPTED, "Bu PDF şifreli. Şifresiz bir kopyasını seç.")

    @Test
    fun corruptProblem() = assertProblem(PdfProblem.CORRUPT, "Bu PDF bozuk, açılamıyor. Dosyayı yeniden indirip seç.")

    @Test
    fun emptyProblem() = assertProblem(PdfProblem.EMPTY, "Bu PDF boş, içinde sayfa yok.")

    @Test
    fun missingProblem() = assertProblem(PdfProblem.MISSING, "Dosya bulunamadı. Silinmiş ya da taşınmış olabilir.")
}
