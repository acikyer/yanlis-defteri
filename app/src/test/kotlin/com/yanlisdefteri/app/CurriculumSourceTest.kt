package com.yanlisdefteri.app

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.core.curriculum.CurriculumParser
import com.yanlisdefteri.data.settings.AppSettings
import com.yanlisdefteri.data.settings.UserPreferences
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.shadows.ShadowLog

private const val CUSTOM =
    """{"version":7,"subjects":[{"id":"MATH","units":[{"id":"u","name":"Ünite","topics":[{"id":"t","name":"Konu"}]}]}]}"""

@RunWith(AndroidJUnit4::class)
class CurriculumSourceTest {
    @get:Rule
    val folder = TemporaryFolder()

    private fun source(path: String?) =
        CurriculumSource(flowOf(AppSettings(preferences = UserPreferences(curriculumFile = path)))) { folder.root.resolve(it) }

    private fun read(source: CurriculumSource) = runBlocking { source.curriculum.first() }

    @Test
    fun withoutAFileTheBundledListIsUsed() {
        assertEquals(CurriculumParser.bundled(), read(source(null)))
    }

    @Test
    fun theUploadedFileIsReadAndParsedOnlyOnce() {
        folder.root.resolve("list.json").writeText(CUSTOM)
        val source = source("list.json")

        val first = read(source)

        assertEquals(7, first.version)
        assertSame(first, read(source))
    }

    @Test
    fun brokenOrMissingFileFallsBackToTheBundledListAndIsLogged() {
        folder.root.resolve("bad.json").writeText("{")

        listOf("bad.json", "missing.json").forEach {
            ShadowLog.clear()
            assertEquals(CurriculumParser.bundled(), read(source(it)))
            assertTrue(ShadowLog.getLogsForTag("YanlisDefteri").isNotEmpty())
        }
    }
}
