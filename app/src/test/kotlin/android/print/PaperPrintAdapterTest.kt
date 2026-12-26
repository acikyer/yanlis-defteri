// Yazdırma geri çağrı sınıflarının kurucusu yalnız android.print paketine açıktır.
package android.print

import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import com.yanlisdefteri.app.paper.PaperPdf
import com.yanlisdefteri.app.paper.export.PaperPrintAdapter
import kotlinx.coroutines.Dispatchers
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.File

@RunWith(RobolectricTestRunner::class)
class PaperPrintAdapterTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val events = mutableListOf<String>()

    private val layoutCallback =
        object : PrintDocumentAdapter.LayoutResultCallback() {
            override fun onLayoutFinished(
                info: PrintDocumentInfo,
                changed: Boolean,
            ) {
                events.add("layout ${info.name} ${info.pageCount} $changed")
            }

            override fun onLayoutCancelled() {
                events.add("layout cancelled")
            }
        }

    private val writeCallback =
        object : PrintDocumentAdapter.WriteResultCallback() {
            override fun onWriteFinished(pages: Array<out PageRange>) {
                events.add("written ${pages.single() == PageRange.ALL_PAGES}")
            }

            override fun onWriteFailed(error: CharSequence?) {
                events.add("failed")
            }

            override fun onWriteCancelled() {
                events.add("cancelled")
            }
        }

    private fun pdf(file: File) = PaperPdf(file, "Deneme.pdf", 3, file.length())

    private fun write(
        source: File,
        signal: CancellationSignal = CancellationSignal(),
    ): File {
        val target = folder.newFile()
        val adapter = PaperPrintAdapter(pdf(source), Dispatchers.Unconfined)
        val descriptor = ParcelFileDescriptor.open(target, ParcelFileDescriptor.MODE_READ_WRITE)
        adapter.onWrite(arrayOf(PageRange(1, 1)), descriptor, signal, writeCallback)
        adapter.onFinish()
        return target
    }

    @Test
    fun describesDocumentAndHonoursCancelledLayout() {
        val adapter = PaperPrintAdapter(pdf(folder.newFile()))
        val attributes = PrintAttributes.Builder().setMediaSize(PrintAttributes.MediaSize.ISO_A4).build()

        adapter.onLayout(null, attributes, CancellationSignal(), layoutCallback, null)
        adapter.onLayout(attributes, attributes, CancellationSignal().apply { cancel() }, layoutCallback, null)

        assertEquals(listOf("layout Deneme.pdf 3 true", "layout cancelled"), events)
    }

    @Test
    fun copiesWholeFileAndReportsAllPages() {
        val source = folder.newFile().apply { writeBytes(ByteArray(100_000) { it.toByte() }) }

        val target = write(source)

        assertEquals(listOf("written true"), events)
        assertArrayEquals(source.readBytes(), target.readBytes())
    }

    @Test
    fun missingFileFailsAndCancelledSignalCancels() {
        write(File(folder.root, "yok.pdf"))
        write(folder.newFile(), CancellationSignal().apply { cancel() })

        assertEquals("failed", events.first())
        assertEquals("cancelled", events.last())
    }
}
