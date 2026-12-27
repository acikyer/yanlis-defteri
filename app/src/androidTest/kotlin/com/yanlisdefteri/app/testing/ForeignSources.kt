package com.yanlisdefteri.app.testing

import android.annotation.SuppressLint
import android.content.Context
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import com.yanlisdefteri.app.testing.samples.SampleFiles
import com.yanlisdefteri.app.testing.samples.SamplePage

/** Başka uygulamanın paylaştığı dosyalar; telefonda MediaStore'a yazılır. */
@SuppressLint("NewApi") // Emülatör koşuları Android 10 ve üstündedir.
class ForeignSources : AutoCloseable {
    private val files = SampleFiles(ApplicationProvider.getApplicationContext<Context>())

    fun images(count: Int): List<Uri> = SamplePage.entries.take(count).map(files::image)

    override fun close() = files.close()
}
