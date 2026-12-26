package com.yanlisdefteri.app.catalog

import java.io.File

/** Kaynaklardaki `Covers` kullanımlarını toplar; yorum satırındakiler sayılmaz. */
object CoverageScanner {
    private val annotation = Regex("@(?:[\\w.]*\\.)?Covers\\b\\s*(?:\\(([^)]*)\\))?")
    private val literal = Regex("\"([^\"]*)\"")
    private val blockComment = Regex("/\\*.*?\\*/", RegexOption.DOT_MATCHES_ALL)
    private val lineComment = Regex("(?m)^\\s*//.*$")

    /** Kod -> geçtiği dosyalar. */
    fun scan(roots: List<File>): Map<String, List<String>> {
        val found = mutableMapOf<String, MutableList<String>>()
        roots
            .flatMap { root -> root.walkTopDown().filter { it.extension == "kt" }.toList() }
            .sortedBy { it.path }
            .forEach { file -> record(found, file) }
        return found
    }

    private fun record(
        found: MutableMap<String, MutableList<String>>,
        file: File,
    ) {
        codesIn(file.readText(), file.name).forEach { found.getOrPut(it) { mutableListOf() }.add(file.name) }
    }

    fun codesIn(
        source: String,
        name: String,
    ): List<String> {
        val code = lineComment.replace(blockComment.replace(source, ""), "")
        return annotation
            .findAll(code)
            .filterNot { isDeclaration(code, it.range.first) }
            .flatMap { match ->
                val codes = literal.findAll(match.groupValues[1]).map { it.groupValues[1] }.toList()
                require(codes.isNotEmpty()) { "$name: Covers kodları düz yazı olarak verilmeli: ${match.value}" }
                codes
            }.toList()
    }

    // Metin içinde geçen örnek, ek açıklama kullanımı değildir.
    private fun isDeclaration(
        source: String,
        index: Int,
    ): Boolean = source.substring(source.lastIndexOf('\n', index) + 1, index).count { it == '"' } % 2 != 0
}
