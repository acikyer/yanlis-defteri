package com.yanlisdefteri.data

import com.yanlisdefteri.data.files.FileStore
import com.yanlisdefteri.data.files.StoreFolder
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.util.concurrent.Callable
import java.util.concurrent.CyclicBarrier
import java.util.concurrent.Executors

class FileStoreConcurrencyTest {
    @get:Rule
    val temporary = TemporaryFolder()

    @Test
    fun simultaneousFirstWritesShareTheNewFolders() {
        val pool = Executors.newFixedThreadPool(THREADS)
        try {
            repeat(ROUNDS) { round ->
                val root = temporary.root.resolve("round-$round/files")
                val store = FileStore(root, temporary.root.resolve("cache"))
                val barrier = CyclicBarrier(THREADS)
                val writer =
                    Callable {
                        barrier.await()
                        store.write(StoreFolder.ORIGINALS, "jpg") { it.write(1) }
                    }
                val paths = pool.invokeAll(List(THREADS) { writer }).map { it.get() }
                assertEquals(THREADS, paths.count { store.file(it).isFile })
            }
        } finally {
            pool.shutdown()
        }
    }

    private companion object {
        const val THREADS = 8
        const val ROUNDS = 300
    }
}
