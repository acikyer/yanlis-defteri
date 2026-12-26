package com.yanlisdefteri.app.share

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import androidx.core.content.FileProvider
import com.yanlisdefteri.core.model.Subject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import java.io.File
import java.io.FileNotFoundException

@RunWith(RobolectricTestRunner::class)
class QuestionImageSharerTest {
    private val activity = Robolectric.buildActivity(Activity::class.java).setup().get()
    private val sharer = QuestionImageSharer(activity, Dispatchers.Unconfined)
    private val shared = File(activity.cacheDir, "shared")

    // FileProvider kök klasörleri süreç boyunca saklar; her testin klasörü ayrıdır.
    @After
    fun forgetProviderRoots() {
        val field = FileProvider::class.java.getDeclaredField("sCache").apply { isAccessible = true }
        (field.get(null) as MutableMap<*, *>).clear()
    }

    private fun source(
        name: String,
        content: Byte = 1,
    ) = File(activity.filesDir, name).apply { writeBytes(byteArrayOf(content, 2, 3)) }

    private fun share(
        path: String?,
        subject: String? = Subject.TURKISH.mediumName,
        topic: String? = "Cümlenin Öğeleri",
    ) = runBlocking { sharer.share(SharedQuestion("q", path, subject, topic)) }

    private fun sentIntent(): Intent {
        val chooser = shadowOf(activity).nextStartedActivity
        assertEquals(Intent.ACTION_CHOOSER, chooser.action)
        @Suppress("DEPRECATION")
        return checkNotNull(chooser.getParcelableExtra<Intent>(Intent.EXTRA_INTENT))
    }

    private fun displayName(uri: Uri): String? =
        activity.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use {
            if (it.moveToFirst()) it.getString(0) else null
        }

    @Test
    fun sor02ChooserSendsACopyOfTheQuestionImage() {
        val image = source("a.jpg")

        share(image.path)

        val send = sentIntent()
        assertEquals(Intent.ACTION_SEND, send.action)
        assertEquals("image/jpeg", send.type)
        @Suppress("DEPRECATION")
        val uri = checkNotNull(send.getParcelableExtra<Uri>(Intent.EXTRA_STREAM))
        assertEquals("content", uri.scheme)
        assertEquals("${activity.packageName}.files", uri.authority)
        assertEquals("Türkçe - Cümlenin Öğeleri.jpg", displayName(uri))
        assertEquals(uri, send.clipData?.getItemAt(0)?.uri)
        assertTrue(send.flags and Intent.FLAG_GRANT_READ_URI_PERMISSION != 0)
        assertArrayEquals(image.readBytes(), File(shared, "Turkce - Cumlenin Ogeleri.jpg").readBytes())
        assertNull(shadowOf(activity).nextStartedActivity)
    }

    @Test
    fun oldSharedImagesAreRemovedButOtherFoldersStay() {
        val paper = File(shared, "paper/a4.pdf").apply { parentFile?.mkdirs() }
        paper.writeText("pdf")
        share(source("a.jpg").path)

        share(source("b.png", content = 9).path, topic = "Fiiller")

        assertEquals("image/png", sentIntent().type)
        assertEquals(listOf("Turkce - Fiiller.png"), shared.listFiles { file -> file.isFile }?.map { it.name })
        assertTrue(paper.isFile)
    }

    @Test
    fun applicationContextOpensTheChooserInItsOwnTask() {
        val application = activity.applicationContext

        runBlocking {
            QuestionImageSharer(application, Dispatchers.Unconfined)
                .share(SharedQuestion("q", source("a.jpg").path, null, null))
        }

        val chooser = shadowOf(activity.application).nextStartedActivity
        assertTrue(chooser.flags and Intent.FLAG_ACTIVITY_NEW_TASK != 0)
    }

    @Test
    fun missingImageOpensNothing() {
        assertThrows(FileNotFoundException::class.java) { share(File(activity.filesDir, "yok.jpg").path) }
        assertThrows(FileNotFoundException::class.java) { share(null) }
        assertNull(shadowOf(activity).nextStartedActivity)
    }

    @Test
    fun fileNameIsSafeAndFallsBackWhenUnlabelled() {
        fun name(
            subject: String?,
            topic: String?,
        ) = fileName(SharedQuestion("q", null, subject, topic))

        assertEquals("Matematik - Oran Orantı", name("Matematik", "Oran/Orantı"))
        assertEquals("İngilizce", name("İngilizce", null))
        assertEquals("Soru", name(null, null))
        assertEquals("Soru", name(null, "../.."))
        assertEquals(80, name("a".repeat(200), null).length)
        assertEquals("Inkilap isigi", asciiName("İnkılap ışığı"))
    }
}
