package com.yanlisdefteri.app.paper.export

import android.content.Context
import android.os.Bundle
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import android.util.Log
import com.yanlisdefteri.app.paper.PaperPdf
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import java.io.FileOutputStream
import java.io.IOException

private const val TAG = "PaperPrinting"

/** Hazır PDF'i olduğu gibi yazıcı hizmetine kopyalar. */
class PaperPrintAdapter(
    private val pdf: PaperPdf,
    dispatcher: CoroutineDispatcher = Dispatchers.IO,
) : PrintDocumentAdapter() {
    private val scope = CoroutineScope(SupervisorJob() + dispatcher)

    override fun onLayout(
        oldAttributes: PrintAttributes?,
        newAttributes: PrintAttributes?,
        cancellationSignal: CancellationSignal?,
        callback: LayoutResultCallback,
        extras: Bundle?,
    ) {
        if (cancellationSignal?.isCanceled == true) {
            callback.onLayoutCancelled()
            return
        }
        val info =
            PrintDocumentInfo
                .Builder(pdf.displayName)
                .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                .setPageCount(pdf.pageCount)
                .build()
        callback.onLayoutFinished(info, oldAttributes != newAttributes)
    }

    // Belge hep bütün yazılır; istenen sayfa aralığını yazdırma hizmeti kendisi ayıklar.
    override fun onWrite(
        pages: Array<out PageRange>,
        destination: ParcelFileDescriptor,
        cancellationSignal: CancellationSignal?,
        callback: WriteResultCallback,
    ) {
        val job =
            scope.launch(start = CoroutineStart.LAZY) {
                try {
                    FileOutputStream(destination.fileDescriptor).use { output ->
                        pdf.file.inputStream().use { input ->
                            val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                            var read = input.read(buffer)
                            while (read >= 0) {
                                ensureActive()
                                output.write(buffer, 0, read)
                                read = input.read(buffer)
                            }
                        }
                    }
                    ensureActive()
                    callback.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
                } catch (error: IOException) {
                    Log.w(TAG, "Yazdırma dosyası yazılamadı", error)
                    callback.onWriteFailed(null)
                }
            }
        job.invokeOnCompletion { if (job.isCancelled) callback.onWriteCancelled() }
        // Dinleyici bağlanmadan iş başlamamalı; iptal edilmiş sinyal yazmayı engeller.
        cancellationSignal?.setOnCancelListener { job.cancel() }
        job.start()
    }

    override fun onFinish() {
        scope.cancel()
    }
}

/** Android yazdırma ekranını A4 ve kenar boşluksuz açar; [activityContext] bir Activity olmalıdır. */
fun printPaper(
    activityContext: Context,
    pdf: PaperPdf,
) {
    val manager = activityContext.getSystemService(PrintManager::class.java)
    val attributes =
        PrintAttributes
            .Builder()
            .setMediaSize(PrintAttributes.MediaSize.ISO_A4)
            .setMinMargins(PrintAttributes.Margins.NO_MARGINS)
            .build()
    manager.print(pdf.displayName, PaperPrintAdapter(pdf), attributes)
}
