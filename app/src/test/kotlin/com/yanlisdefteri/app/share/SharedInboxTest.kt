package com.yanlisdefteri.app.share

import android.content.Intent
import android.net.Uri
import android.os.Parcel
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.io.Serializable

private class ForeignPayload : Serializable {
    companion object {
        private const val serialVersionUID = 1L
    }
}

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

    // API 33 altında bilinmeyen Serializable, extra'lar açılırken düz RuntimeException atar.
    @Test
    @Config(sdk = [32])
    fun unknownSerializableExtraIsUnreadable() {
        val intent = foreignIntent(share().putExtra("yabanci", ForeignPayload()))

        assertEquals(ShareResult.UNREADABLE, inbox.accept(intent, null))
        assertNull(inbox.content.value)
    }

    private fun foreignIntent(source: Intent): Intent {
        val written = Parcel.obtain()
        source.writeToParcel(written, 0)
        val name = ForeignPayload::class.java.name.toByteArray()
        val bytes = written.marshall()
        val starts = (0..bytes.size - name.size).filter { at -> name.indices.all { bytes[at + it] == name[it] } }
        assertTrue(starts.isNotEmpty())
        starts.forEach { bytes[it + name.size - 1] = 'X'.code.toByte() }
        written.recycle()
        val read = Parcel.obtain()
        read.unmarshall(bytes, 0, bytes.size)
        read.setDataPosition(0)
        return Intent.CREATOR.createFromParcel(read).apply { setExtrasClassLoader(javaClass.classLoader) }
    }

    @Test
    fun shareWithNothingUsableIsReported() {
        assertEquals(ShareResult.UNREADABLE, inbox.accept(share(Uri.parse("file:///x.jpg")), null))
        assertNull(inbox.content.value)
    }
}
