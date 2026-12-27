package com.yanlisdefteri.app.catalog

import com.yanlisdefteri.app.testing.catalog.CatalogFiles
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class InternetPermissionTest {
    @get:Rule
    val folder = TemporaryFolder()

    private fun check(
        source: String,
        manifestBody: String,
    ): Boolean {
        val sources = folder.newFolder()
        File(sources, "A.kt").writeText(source)
        val manifest = folder.newFile()
        manifest.writeText("<manifest xmlns:android=\"http://schemas.android.com/apk/res/android\">$manifestBody</manifest>")
        return InternetPermission.isMissing(listOf(sources), manifest)
    }

    @Test
    fun okHttpWithoutThePermissionIsCaught() {
        val permission = "<uses-permission android:name=\"android.permission.INTERNET\" />"

        assertTrue(check("import okhttp3.OkHttpClient", ""))
        assertTrue(check("import okhttp3.OkHttpClient", "<!-- $permission -->"))
        assertFalse(check("import okhttp3.OkHttpClient", permission))
        assertFalse(check("// okhttp3 ileride", ""))
    }

    @Test
    fun releaseManifestCoversTheAppsNetworkUse() {
        val root = CatalogFiles.repoRoot()
        val sources = listOf("app/src/main", "core/src/main").map { File(root, it) }
        assertTrue(sources.all { it.isDirectory })

        assertFalse(InternetPermission.isMissing(sources, File(root, "app/src/main/AndroidManifest.xml")))
    }
}
