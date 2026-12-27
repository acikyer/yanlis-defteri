package com.yanlisdefteri.app.catalog

import com.yanlisdefteri.app.testing.catalog.CatalogFiles
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Kaybolursa testleri sessizce zayıflatan derleme ve CI ayarları. */
class BuildSetupTest {
    private val root = CatalogFiles.repoRoot()
    private val build = File(root, "app/build.gradle.kts").readText()

    @Test
    fun everyScannedSourceFolderIsATestInput() {
        val inputs = build.substringAfter("unitTests {").substringBefore("it.outputs.dir")

        listOf("src/androidTest", "src/sharedTest", "src/test").forEach { assertTrue(it, inputs.contains("\"$it\"")) }
    }

    @Test
    fun deviceTestsRunIsolatedAndKeepTheirOutputs() {
        listOf(
            "execution = \"ANDROIDX_TEST_ORCHESTRATOR\"",
            "testInstrumentationRunnerArguments[\"clearPackageData\"] = \"true\"",
            "testInstrumentationRunnerArguments[\"useTestStorageService\"] = \"true\"",
            "androidTestUtil(libs.androidx.test.orchestrator)",
            "androidTestUtil(libs.androidx.test.services)",
        ).forEach { assertTrue(it, build.contains(it)) }
    }

    @Test
    fun releaseRunsTheStrictCatalogBeforeBuildingTheApk() {
        val workflow = File(root, ".github/workflows/release.yml").readText()
        val strict = workflow.indexOf(":app:testDebugUnitTest --tests '*CatalogTest*' -PcatalogStrict=true")

        assertTrue(strict >= 0 && strict < workflow.indexOf(":app:assembleRelease"))
    }
}
