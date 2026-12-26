package com.yanlisdefteri.app.paper

import com.yanlisdefteri.core.sheet.SheetLayout
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.File

/** Gözle denetim için her düzenden bir örneği build/paper-samples altına yazar. */
@RunWith(RobolectricTestRunner::class)
class PaperSamplesTest {
    @get:Rule
    val folder = TemporaryFolder()

    @Test
    fun writesOneSamplePerTemplate() =
        runBlocking {
            val output = File("build/paper-samples").apply { mkdirs() }
            val questions = images(folder.root, 8)
            val logo = PaperFixtures.logoImage(folder.newFile("logo.png"))
            SheetLayout.entries.forEach { layout ->
                val settings = PaperSettings(layout = layout, logo = logo)
                val pdf = maker(folder.newFolder()).make(PaperFixtures.request(questions, settings))
                val copy = pdf.file.copyTo(File(output, "${layout.name}.pdf"), overwrite = true)

                assertEquals(pdf.pageCount, PdfReading(copy).dictionaries("/Type /Page ").size)
            }
            val letters = "ğĞıİşŞçÇöÖüÜâ yanlışları"
            val request = PaperFixtures.request(questions.take(1), title = letters)
            val turkish = maker(folder.newFolder()).make(request).file.copyTo(File(output, "turkish.pdf"), overwrite = true)

            assertEquals(letters, PdfReading(turkish).pageTexts().single().first { it.startsWith("ğ") })
        }
}
