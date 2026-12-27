package com.yanlisdefteri.app.e2e

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.provider.MediaStore
import androidx.activity.ComponentActivity
import androidx.activity.result.ActivityResult
import androidx.activity.result.contract.ActivityResultContracts.StartActivityForResult
import androidx.test.core.app.ActivityScenario
import androidx.test.espresso.intent.rule.IntentsRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.yanlisdefteri.app.testing.system.IntentStubs
import com.yanlisdefteri.app.testing.system.ShareSheet
import com.yanlisdefteri.app.testing.system.device
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit

@RunWith(AndroidJUnit4::class)
class IntentStubsTest {
    @get:Rule
    val intents = IntentsRule()

    private val uris = listOf(Uri.parse("content://ornek/1"), Uri.parse("content://ornek/2"))

    /** Niyeti gerçek bir etkinlikten başlatıp dönen sonucu verir. */
    private fun resultOf(
        intent: Intent,
        whileOpen: () -> Unit = {},
    ): ActivityResult {
        val results = LinkedBlockingQueue<ActivityResult>()
        ActivityScenario.launch(ComponentActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                activity.activityResultRegistry.register("sonuc", StartActivityForResult()) { results.add(it) }.launch(intent)
            }
            val result = checkNotNull(results.poll(TIMEOUT, TimeUnit.SECONDS)) { "Sonuç gelmedi: $intent" }
            whileOpen()
            return result
        }
    }

    private fun pickedUris(result: ActivityResult): List<Uri> {
        assertEquals(Activity.RESULT_OK, result.resultCode)
        val clip = checkNotNull(result.data?.clipData)
        return (0 until clip.itemCount).map { clip.getItemAt(it).uri }
    }

    private fun assertCancelled(
        intent: Intent,
        whileOpen: () -> Unit = {},
    ) = assertEquals(Activity.RESULT_CANCELED, resultOf(intent, whileOpen).resultCode)

    // Etkinlik kapanınca öne başlatıcı gelir; denetim o açıkken yapılır.
    private fun assertNoShareSheet() {
        assertFalse(ShareSheet.isShown())
        assertEquals(InstrumentationRegistry.getInstrumentation().targetContext.packageName, device.currentPackageName)
    }

    @Test
    fun externalIntentsAreSwallowed() {
        IntentStubs.blockExternal()

        assertCancelled(Intent(Intent.ACTION_VIEW, Uri.parse("https://example.com")))
    }

    @Test
    fun photoPickerReturnsTheGivenPhotos() {
        IntentStubs.photoPicker(uris)

        assertEquals(uris, pickedUris(resultOf(Intent(MediaStore.ACTION_PICK_IMAGES))))
    }

    @Test
    fun documentStubsReturnTheGivenFiles() {
        IntentStubs.openDocument(uris)
        IntentStubs.createDocument(uris.last())

        assertEquals(uris, pickedUris(resultOf(Intent(Intent.ACTION_OPEN_DOCUMENT).setType("application/pdf"))))
        assertEquals(listOf(uris.last()), pickedUris(resultOf(Intent(Intent.ACTION_CREATE_DOCUMENT).setType("application/pdf"))))
    }

    @Test
    fun shareSheetIsNotOpened() {
        IntentStubs.share()
        val send = Intent(Intent.ACTION_SEND).setType("text/plain")

        assertCancelled(send, ::assertNoShareSheet)
        assertCancelled(Intent.createChooser(send, null), ::assertNoShareSheet)
    }

    private companion object {
        const val TIMEOUT = 10L
    }
}
