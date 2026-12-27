package com.yanlisdefteri.app.paper

import android.content.ComponentName
import android.content.Intent
import android.content.IntentFilter
import android.net.Uri
import com.yanlisdefteri.app.paper.export.FileProviderPaperSharer
import com.yanlisdefteri.app.testing.forgetFileProviderRoots
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import java.io.File

@RunWith(RobolectricTestRunner::class)
class PaperSharerTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val sharer get() = FileProviderPaperSharer(context)

    @Before
    fun forgetProviderRoots() = forgetFileProviderRoots()

    private fun install(packageName: String) {
        val manager = shadowOf(context.packageManager)
        val activity = ComponentName(packageName, "$packageName.Share")
        manager.addActivityIfNotPresent(activity)
        val filter =
            IntentFilter(Intent.ACTION_SEND).apply {
                addCategory(Intent.CATEGORY_DEFAULT)
                addDataType("application/pdf")
            }
        manager.addIntentFilterForActivity(activity, filter)
    }

    private fun pdf(): PaperPdf = runBlocking { maker(context.cacheDir).make(PaperFixtures.request(images(folder.root, 1))) }

    @Suppress("DEPRECATION")
    private fun Intent.stream(): Uri? = getParcelableExtra(Intent.EXTRA_STREAM)

    private fun assertSharesPdf(
        intent: Intent,
        pdf: PaperPdf,
    ) {
        assertEquals(Intent.ACTION_SEND, intent.action)
        assertEquals("application/pdf", intent.type)
        assertTrue(intent.flags and Intent.FLAG_GRANT_READ_URI_PERMISSION != 0)
        val uri = requireNotNull(intent.stream())
        assertEquals("com.yanlisdefteri.app.files", uri.authority)
        assertEquals(uri, requireNotNull(intent.clipData).getItemAt(0).uri)
        context.contentResolver.query(uri, null, null, null, null).use { cursor ->
            requireNotNull(cursor).moveToFirst()
            assertEquals(pdf.displayName, cursor.getString(cursor.getColumnIndexOrThrow("_display_name")))
        }
    }

    @Test
    fun prefersWhatsAppThenBusinessThenChooserAndSharesOnlyPdfCache() {
        val pdf = pdf()

        val none = sharer.whatsAppIntent(pdf)
        assertEquals(Intent.ACTION_CHOOSER, none.action)
        @Suppress("DEPRECATION")
        assertSharesPdf(requireNotNull(none.getParcelableExtra<Intent>(Intent.EXTRA_INTENT)), pdf)

        install("com.whatsapp.w4b")
        assertEquals("com.whatsapp.w4b", sharer.whatsAppIntent(pdf).`package`)

        install("com.whatsapp")
        val whatsApp = sharer.whatsAppIntent(pdf)
        assertEquals("com.whatsapp", whatsApp.`package`)
        assertSharesPdf(whatsApp, pdf)

        val chooser = sharer.shareIntent(pdf)
        assertEquals(Intent.ACTION_CHOOSER, chooser.action)
        assertNull(chooser.`package`)

        val outside = File(context.cacheDir, "gizli.pdf").apply { writeText("x") }
        assertThrows(IllegalArgumentException::class.java) { sharer.shareIntent(pdf.copy(file = outside)) }
    }
}
