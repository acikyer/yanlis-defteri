package com.yanlisdefteri.app.testing.catalog

import androidx.test.platform.app.InstrumentationRegistry
import java.io.File

/** Düğme listesini JVM'de depodan, telefonda test paketinin varlıklarından okur. */
object CatalogFiles {
    const val BUTTONS = "dugme-listesi.md"
    const val FLOWS = "akislar.md"

    fun repoRoot(start: File = File("").absoluteFile): File =
        generateSequence(start) { it.parentFile }.firstOrNull { File(it, "docs/test/$BUTTONS").isFile }
            ?: error("Depo kökü bulunamadı: $start üstünde docs/test/$BUTTONS yok")

    fun buttons(): List<CatalogRow> = CatalogParser.parse(readButtons())

    private fun readButtons(): String {
        if (System.getProperty("java.vm.name") != "Dalvik") return File(repoRoot(), "docs/test/$BUTTONS").readText()
        val assets = InstrumentationRegistry.getInstrumentation().context.assets
        return assets.open(BUTTONS).bufferedReader().use { it.readText() }
    }
}
