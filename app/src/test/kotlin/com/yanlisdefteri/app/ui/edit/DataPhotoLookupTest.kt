package com.yanlisdefteri.app.ui.edit

import com.yanlisdefteri.app.testing.StoredNotebook
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class DataPhotoLookupTest {
    private val notebook = StoredNotebook()
    private val lookup = DataPhotoLookup(notebook.data.photoQueue)

    @Test
    fun returnsTheStoredOriginalPathOfAQueuedPhoto() =
        runBlocking {
            val id = notebook.enqueue(1).single()

            val path = checkNotNull(lookup.originalFile(id))

            assertTrue(
                notebook.data.files
                    .file(path)
                    .isFile,
            )
            assertEquals(
                notebook.data.photoQueue
                    .get(id)
                    ?.originalFile,
                path,
            )
            assertNull(lookup.originalFile("yok"))
        }
}
