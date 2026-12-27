package com.yanlisdefteri.app.share

import android.content.ClipData
import android.content.Intent
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith

private const val OWN = "com.yanlisdefteri.app"

@RunWith(AndroidJUnit4::class)
class ShareIntentParserTest {
    private val parser = ShareIntentParser(OWN) { if (it == "com.whatsapp") "WhatsApp" else null }
    private val first: Uri = Uri.parse("content://baska/1")
    private val second: Uri = Uri.parse("content://baska/2")

    private fun single(
        uri: Uri,
        type: String = "image/jpeg",
    ) = Intent(Intent.ACTION_SEND).setType(type).putExtra(Intent.EXTRA_STREAM, uri)

    private fun multiple(vararg uris: Uri) =
        Intent(Intent.ACTION_SEND_MULTIPLE)
            .setType("image/*")
            .putParcelableArrayListExtra(Intent.EXTRA_STREAM, ArrayList(uris.toList()))

    private fun images(intent: Intent) = (parser.parse(intent, null) as? SharedContent.Images)?.uris

    @Test
    fun readsSingleAndMultipleImagesWithoutDuplicates() {
        assertEquals(listOf(first), images(single(first)))
        assertEquals(listOf(first, second), images(multiple(first, second, first)))
    }

    @Test
    fun readsPdfOnlyFromSingleSend() {
        assertEquals(SharedContent.Pdf(first), parser.parse(single(first, "application/pdf"), null))
        assertNull(parser.parse(multiple(first).setType("application/pdf"), null))
    }

    @Test
    fun fallsBackToClipData() {
        val clip = ClipData.newRawUri("", first).apply { addItem(ClipData.Item(second)) }
        val intent = Intent(Intent.ACTION_SEND).setType("image/png").apply { clipData = clip }

        assertEquals(listOf(first, second), images(intent))
    }

    @Test
    fun rejectsEverythingButForeignContentUris() {
        val refused =
            listOf(
                "file:///data/data/$OWN/databases/x.db",
                "http://ornek/a.jpg",
                "content://$OWN/a",
                "content://$OWN.fileprovider/a",
                "content://10@$OWN.fileprovider/a",
                "content:///yetkisiz",
            ).map(Uri::parse)

        refused.forEach { assertNull(it.toString(), parser.parse(single(it), null)) }
        assertEquals(listOf(first), images(multiple(refused.first(), first)))
    }

    @Test
    fun brokenOrMissingExtrasGiveNull() {
        val base = Intent(Intent.ACTION_SEND).setType("image/jpeg")

        assertNull(parser.parse(base, null))
        assertNull(parser.parse(Intent(base).putExtra(Intent.EXTRA_STREAM, "metin"), null))
        assertNull(parser.parse(Intent(base).putExtra(Intent.EXTRA_STREAM, 5), null))
        assertNull(parser.parse(multiple().putExtra(Intent.EXTRA_STREAM, "metin"), null))
        assertNull(parser.parse(multiple(), null))
    }

    @Test
    fun ignoresOtherActionsAndTypes() {
        assertNull(parser.parse(Intent(Intent.ACTION_MAIN), null))
        assertNull(parser.parse(single(first, "text/plain"), null))
    }

    @Test
    fun namesSenderOnlyFromAppReferrer() {
        fun name(referrer: String?) = (parser.parse(single(first), referrer?.let(Uri::parse)) as SharedContent.Images).sourceName

        assertEquals("WhatsApp", name("android-app://com.whatsapp"))
        assertNull(name("android-app://bilinmeyen.paket"))
        assertNull(name("android-app://$OWN"))
        assertNull(name("https://com.whatsapp"))
        assertNull(name(null))
    }

    @Test
    fun factoryLooksUpLabelsAndToleratesUnknownPackages() {
        val real = ShareIntentParser.from(ApplicationProvider.getApplicationContext())

        val content = real.parse(single(first), Uri.parse("android-app://yok.boyle.paket"))

        assertNull((content as SharedContent.Images).sourceName)
    }

    @Test
    fun failingLabelLookupLeavesTheSourceUnnamed() {
        val parser = ShareIntentParser("com.yanlisdefteri.app") { throw IllegalStateException("paket yöneticisi") }
        val intent =
            Intent(Intent.ACTION_SEND)
                .setType("image/jpeg")
                .putExtra(Intent.EXTRA_STREAM, Uri.parse("content://baska/1"))

        val parsed = parser.parse(intent, Uri.parse("android-app://com.whatsapp"))

        assertEquals(SharedContent.Images(listOf(Uri.parse("content://baska/1"))), parsed)
    }
}
