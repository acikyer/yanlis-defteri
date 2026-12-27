package com.yanlisdefteri.app.e2e.correction // kural-muaf(KT_EMPTY_TEST): assert ScreenAuditor.audit içindedir

import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.testing.ui.ScreenAuditor
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

private val ROW_CODES = setOf("SOR-03", "SOR-04", "SOR-05", "SOR-06", "SOR-07", "SOR-08", "SOR-09")
private val INFO_CODES =
    listOf("SOR-01", "SOR-02", "SOR-10", "SOR-11", "SOR-13", "SOR-14", "SOR-24") + ROW_CODES

@Suppress("TooManyFunctions") // Her test bir ekran durumudur.
@RunWith(AndroidJUnit4::class)
open class InfoAuditTest {
    @get:Rule
    val compose = createComposeRule()

    private fun audit(
        screens: InfoScreens,
        section: String,
        expected: List<String>,
    ) {
        screens.open()
        val fragments =
            when (section) {
                INFO_SECTION -> ROW_CODES
                BOOK_SECTION -> setOf("KIT-02")
                else -> emptySet()
            }
        val result = ScreenAuditor(compose, listOf(section), expected, CATALOG_VALUES, fragments).audit()
        assertEquals(emptyList<String>(), expected - result.matched.map { it.code }.toSet())
    }

    @Test
    fun info() = audit(compose.plainInfo(), INFO_SECTION, INFO_CODES + "SOR-12")

    @Test
    fun infoWithSolution() = audit(compose.solvedInfo(), INFO_SECTION, INFO_CODES + "SOR-17")

    @Test
    fun infoWithDuplicate() = audit(compose.duplicateInfo(), INFO_SECTION, INFO_CODES + "SOR-25")

    @Test
    fun deleteConfirmation() = audit(compose.deleteDialog(), INFO_SECTION, listOf("SOR-20", "SOR-21"))

    @Test
    fun discardConfirmation() = audit(compose.discardDialog(), INFO_SECTION, listOf("SOR-21", "SOR-22"))

    @Test
    fun solutionSourceDialog() = audit(compose.sourceDialog(), INFO_SECTION, listOf("SOR-15", "SOR-16", "SOR-21"))

    @Test
    fun solutionViewer() = audit(compose.solutionViewer(), INFO_SECTION, listOf("SOR-18", "SOR-19"))

    @Test
    fun removeSolutionConfirmation() =
        audit(compose.removeSolutionDialog(), INFO_SECTION, listOf("SOR-20", "SOR-21"))

    @Test
    fun rejectedSolution() = audit(compose.failedSolution(), INFO_SECTION, listOf("SOR-23", "SOR-21", "SOR-13"))

    @Test
    fun failedSave() = audit(compose.failedSave(), INFO_SECTION, INFO_CODES)

    @Test
    fun failedLoad() = audit(compose.failedLoad(), INFO_SECTION, listOf("SOR-01", "SOR-23"))

    @Test
    fun missingQuestion() = audit(InfoScreens(compose, info = { null }), INFO_SECTION, listOf("SOR-01"))

    @Test
    fun lesson() =
        audit(compose.lessonPage(), LESSON_SECTION, listOf("DER-01", "DER-02", "DER-03", "DER-04", "DER-05", "DER-06", "DER-07"))

    @Test
    fun lessonWithEveryTopic() =
        audit(compose.fullTopicList(), LESSON_SECTION, listOf("DER-01", "DER-02", "DER-03", "DER-07"))

    @Test
    fun lessonWithoutSubject() =
        audit(compose.unchosenLesson(), LESSON_SECTION, listOf("DER-01", "DER-02", "DER-05", "DER-06", "DER-07"))

    @Test
    fun book() =
        audit(compose.bookPage(), BOOK_SECTION, listOf("KIT-01", "KIT-02", "KIT-03", "KIT-04", "KIT-05", "KIT-06"))

    @Test
    fun emptyBookDialog() = audit(compose.newBookDialog(), BOOK_SECTION, listOf("KIT-07", "KIT-08", "KIT-09"))

    @Test
    fun filledBookDialog() =
        audit(compose.newBookDialog("Deneme seti"), BOOK_SECTION, listOf("KIT-07", "KIT-08", "KIT-09"))
}
