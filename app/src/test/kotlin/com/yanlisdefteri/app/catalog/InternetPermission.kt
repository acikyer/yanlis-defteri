package com.yanlisdefteri.app.catalog

import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

/** OkHttp kullanan uygulamanın izni yalnız debug manifestinde kalırsa sürümde ağ çalışmaz. */
object InternetPermission {
    private const val INTERNET = "android.permission.INTERNET"

    fun isMissing(
        sourceRoots: List<File>,
        manifest: File,
    ): Boolean {
        val usesOkHttp =
            sourceRoots
                .flatMap { root -> root.walkTopDown().filter { it.extension == "kt" }.toList() }
                .any { file -> KotlinTokens(file.readText()).read().any { it.kind == TokenKind.WORD && it.text == "okhttp3" } }
        return usesOkHttp && INTERNET !in permissions(manifest)
    }

    private fun permissions(manifest: File): List<String> {
        val builder = DocumentBuilderFactory.newInstance().newDocumentBuilder()
        val elements = builder.parse(manifest).getElementsByTagName("uses-permission")
        return (0 until elements.length).map { index ->
            elements
                .item(index)
                .attributes
                .getNamedItem("android:name")
                .nodeValue
        }
    }
}
