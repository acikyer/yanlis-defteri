package com.yanlisdefteri.app.catalog

import com.yanlisdefteri.app.testing.catalog.CatalogFiles
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Sürüm APK'sına giren kaynaklarda düz HTTP izni bulunmamalı; izin yalnız src/debug altındadır. */
class ReleaseCleartextTest {
    @Test
    fun releaseSourcesDoNotAllowCleartext() {
        val app = File(CatalogFiles.repoRoot(), "app/src")
        val sources = listOf("main", "release").map { File(app, it) }.filter { it.isDirectory }
        val forbidden = listOf("usesCleartextTraffic", "networkSecurityConfig", "cleartextTrafficPermitted")

        val offenders =
            sources
                .flatMap { root -> root.walkTopDown().filter { it.extension == "xml" }.toList() }
                .filter { file -> forbidden.any { it in file.readText() } }

        assertTrue(File(app, "main/AndroidManifest.xml").isFile)
        assertEquals(emptyList<File>(), offenders)
    }
}
