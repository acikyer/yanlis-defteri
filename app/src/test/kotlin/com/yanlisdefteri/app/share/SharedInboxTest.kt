package com.yanlisdefteri.app.share

import android.content.Intent
import android.net.Uri
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SharedInboxTest {
    private val inbox = SharedInbox(ShareIntentParser("com.yanlisdefteri.app") { null })
    private val uri: Uri = Uri.parse("content://baska/1")

    private fun share(target: Uri = uri) = Intent(Intent.ACTION_SEND).setType("image/jpeg").putExtra(Intent.EXTRA_STREAM, target)

    @Test
    fun sameIntentIsTakenOnlyOnce() {
        val intent = share()

        assertEquals(ShareResult.ACCEPTED, inbox.accept(intent, null))
        inbox.consume(checkNotNull(inbox.content.value))

        assertEquals(ShareResult.IGNORED, inbox.accept(intent, null))
        assertNull(inbox.content.value)
    }

    @Test
    fun consumingOldContentKeepsNewerShare() {
        inbox.accept(share(), null)
        val old = checkNotNull(inbox.content.value)
        inbox.accept(share(Uri.parse("content://baska/2")), null)

        inbox.consume(old)

        assertEquals(SharedContent.Images(listOf(Uri.parse("content://baska/2"))), inbox.content.value)
    }

    @Test
    fun launcherHistoryAndPlainStartsAreIgnored() {
        val replayed = share().addFlags(Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY)

        assertEquals(ShareResult.IGNORED, inbox.accept(replayed, null))
        assertEquals(ShareResult.IGNORED, inbox.accept(Intent(Intent.ACTION_MAIN), null))
        assertNull(inbox.content.value)
    }

    @Test
    fun shareWithNothingUsableIsReported() {
        assertEquals(ShareResult.UNREADABLE, inbox.accept(share(Uri.parse("file:///x.jpg")), null))
        assertNull(inbox.content.value)
    }
}
