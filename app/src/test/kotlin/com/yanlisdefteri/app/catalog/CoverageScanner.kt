package com.yanlisdefteri.app.catalog

import java.io.File

/** `Covers` kodlarını yalnız gerçekten koşan testlerden ve onları içeren sınıflardan toplar. */
object CoverageScanner {
    /** Kod -> geçtiği dosyalar. */
    fun scan(roots: List<File>): Map<String, List<String>> {
        val found = mutableMapOf<String, MutableList<String>>()
        roots
            .flatMap { root -> root.walkTopDown().filter { it.extension == "kt" }.toList() }
            .sortedBy { it.path }
            .forEach { file ->
                codesIn(file.readText(), file.name).forEach { found.getOrPut(it) { mutableListOf() }.add(file.name) }
            }
        return found
    }

    fun codesIn(
        source: String,
        name: String,
    ): List<String> = TestDeclarations(KotlinTokens(source).read(), name).coveredCodes()
}
