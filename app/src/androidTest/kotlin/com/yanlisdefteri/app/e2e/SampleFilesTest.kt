package com.yanlisdefteri.app.e2e

import android.content.Intent
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.SdkSuppress
import androidx.test.platform.app.InstrumentationRegistry
import com.yanlisdefteri.app.testing.pdf.PdfInspector
import com.yanlisdefteri.app.testing.samples.SampleFiles
import com.yanlisdefteri.app.testing.samples.SamplePage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
@SdkSuppress(minSdkVersion = 29)
class SampleFilesTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    @Test
    fun publishedImagesCanBeReadThroughAShareIntent() {
        SampleFiles(context).use { files ->
            val uris = listOf(files.image(SamplePage.CLEAN), files.image(SamplePage.BLURRED))

            val intent = files.shareIntent(uris)

            assertEquals(Intent.ACTION_SEND_MULTIPLE, intent.action)
            assertEquals("image/jpeg", intent.type)
            uris.forEach { uri ->
                context.contentResolver.openInputStream(uri).use { assertTrue(checkNotNull(it).read() >= 0) }
            }
        }
    }

    @Test
    fun publishedPdfOpensFromItsUri() {
        SampleFiles(context).use { files ->
            PdfInspector(context, files.pdf()).use { assertEquals(3, it.pageCount) }
        }
    }
}
