package com.yanlisdefteri.app.e2e.topics

import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.assertHasNoClickAction
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.e2e.AppE2eTest
import com.yanlisdefteri.app.testing.Covers
import com.yanlisdefteri.app.testing.samples.SampleEntry
import com.yanlisdefteri.app.testing.seed.Seed
import com.yanlisdefteri.core.model.Subject
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

private const val BOOK = "Deneme Defteri A"

@RunWith(AndroidJUnit4::class)
@Suppress("TooManyFunctions")
class TopicsE2eTest : AppE2eTest() {
    private fun openTopics() {
        launchHome()
        tab("Konular")
        waitText("3 ve üstü")
    }

    private fun load(samples: List<SampleEntry>) = runBlocking { app.reset(samples) }

    private fun sample(
        id: Int,
        topic: String,
        streak: Int = 0,
        book: String = BOOK,
        test: Int = 1,
    ): SampleEntry {
        val base = app.samples(Seed.SMALL).first()
        return base.copy(
            id = id,
            topic = topic,
            book = book,
            test = test,
            askTeacher = false,
            addedOn = app.today.minusDays(10),
            review = base.review.copy(streak = streak, due = app.today),
        )
    }

    // Alt menüde de "Konular" vardır.
    private fun segment(name: String) =
        compose.onNode(
            hasText(name) and isSelectable() and
                !hasAnyAncestor(SemanticsMatcher.expectValue(SemanticsProperties.PaneTitle, "Ana menü")),
        )

    private fun booksSegment() = segment("Kitaplar")

    private fun openBooks() {
        openTopics()
        booksSegment().performClick()
        compose.waitForIdle()
    }

    private fun press(text: String) {
        waitText(text)
        compose.onNodeWithText(text).performScrollTo().performClick()
        compose.waitForIdle()
    }

    /** Aynı test adı iki kitapta da vardır; [nextBook] başlığının üstündeki satıra basılır. */
    private fun pressUnderFirstBook(
        row: String,
        nextBook: String,
    ) {
        waitText(nextBook)
        val rows = compose.onAllNodesWithText(row)
        val top = { node: SemanticsNode -> node.positionInRoot.y }
        val nodes = rows.fetchSemanticsNodes()
        assertEquals(2, nodes.size)
        val first = nodes.indices.minBy { top(nodes[it]) }
        assertTrue(top(nodes[first]) > top(compose.onNodeWithText(BOOK).fetchSemanticsNode()))
        assertTrue(top(nodes[first]) < top(compose.onNodeWithText(nextBook).fetchSemanticsNode()))
        rows[first].performScrollTo().performClick()
        compose.waitForIdle()
    }

    private fun stateOf(topic: String): String? {
        compose.onNodeWithText(topic).performScrollTo()
        return compose
            .onNodeWithText(topic)
            .fetchSemanticsNode()
            .config
            .getOrNull(SemanticsProperties.StateDescription)
    }

    @Test
    @Covers("KON-01", "YAN-01")
    fun listButtonOpensTheRankingAndBackReturnsToTheMap() {
        openTopics()

        tap("Liste olarak gör")
        shown("Yanlış konular")
        shown("Çoktan aza, bütün dersler")

        tap("Geri")

        waitGone("Yanlış konular")
        shown("3 ve üstü")
        bottomTab("Konular").assertIsSelected()
    }

    @Test
    @Covers("KON-02", "KTP-01")
    fun segmentsSwitchBetweenBooksAndTheMap() {
        openTopics()

        booksSegment().performClick()
        booksSegment().assertIsSelected()
        waitText(BOOK)
        absent("3 ve üstü")

        segment("Konular").performClick()

        segment("Konular").assertIsSelected()
        shown("3 ve üstü")
    }

    @Test
    @Covers("KON-03")
    fun subjectChipsShowThatSubjectsTopics() {
        openTopics()
        shown("Üçgenler")

        press(Subject.SCIENCE.shortName)

        compose.onNodeWithText(Subject.SCIENCE.shortName).assertIsSelected()
        waitText("Basınç")
        absent("Üçgenler")
        press(Subject.ENGLISH.shortName)
        waitText("Friendship")
        absent("Basınç")
        shown("Bu derste henüz kayıt yok.")
    }

    @Test
    @Covers("KON-04")
    fun topicTileOpensOnlyThatTopicAndAnEmptyTileCannotBePressed() {
        openTopics()
        val triangle = app.entries.filter { it.topic == "Üçgenler" }
        val untouched = "Doğrusal Denklemler"
        compose.onNodeWithText(untouched).performScrollTo().assertHasNoClickAction()
        compose.onNode(hasText(untouched) and hasText("Kayıt yok")).assertExists()

        press("Üçgenler")

        waitText("${triangle.size} soru gösteriliyor, toplam ${app.entries.size}")
        click("Sık liste")
        assertListed(triangle)
    }

    @Test
    @Covers("YAN-02")
    fun rankingRowOpensThatTopicsQuestions() {
        load(listOf(sample(1, "Üçgenler"), sample(2, "Üçgenler"), sample(3, "Basınç")))
        openTopics()
        tap("Liste olarak gör")

        click("Basınç")

        waitText("1 soru gösteriliyor, toplam 3")
        click("Sık liste")
        assertListed(app.entries.filter { it.topic == "Basınç" })
    }

    private fun manyTests() =
        List(7) { sample(it + 1, "Üçgenler", test = it + 1) } +
            sample(8, "Basınç", test = 1) +
            sample(9, "Paragraf", book = "Konu Testleri B", test = 2)

    private fun assertOpened(expected: List<SampleEntry>) {
        waitText("${expected.size} soru gösteriliyor, toplam ${app.entries.size}")
        click("Sık liste")
        // Aynı konulu satırlar aynı adı taşır; sayı başlıkta, dışarıda kalan konular listede denetlenir.
        (app.entries.map(::name) - expected.map(::name).toSet()).forEach {
            compose.onNodeWithText(it).assertDoesNotExist()
        }
    }

    @Test
    @Covers("KTP-02")
    fun bookHeaderOpensThatBooksQuestions() {
        load(manyTests())
        openBooks()

        press(BOOK)

        assertOpened(app.entries.filter { it.book == BOOK })
    }

    @Test
    @Covers("KTP-03")
    fun testRowOpensThatBooksTest() {
        val other = "Konu Testleri B"
        load(manyTests() + sample(10, "Olasılık", book = other, test = 1))
        openBooks()

        pressUnderFirstBook("Test 1", other)

        assertOpened(app.entries.filter { it.book == BOOK && it.test == 1 })
    }

    @Test
    @Covers("KTP-04")
    fun showAllRevealsTheRestAndIsAbsentUpToFiveTests() {
        load(manyTests().filter { it.book == BOOK })
        openBooks()
        absent("Test 6")
        absent("Test 7")

        press("7 testin hepsini göster")

        for (test in 1..7) compose.onNodeWithText("Test $test").assertExists()
        absent("7 testin hepsini göster")
    }

    @Test
    @Covers("KTP-04")
    fun fiveTestsHaveNoShowAllButton() {
        load(List(5) { sample(it + 1, "Üçgenler", test = it + 1) })
        openBooks()

        for (test in 1..5) compose.onNodeWithText("Test $test").assertExists()
        compose.onNode(hasText("testin hepsini göster", substring = true)).assertDoesNotExist()
    }

    @Test
    @Covers("AKIS-23")
    fun mapColoursFollowThePendingCounts() {
        val samples =
            List(4) { sample(it + 1, "Üçgenler") } +
                List(3) { sample(it + 11, "Olasılık") } +
                List(2) { sample(it + 21, "Üslü İfadeler") } +
                sample(31, "Basınç", streak = 3) +
                sample(41, "Mevsimler")
        load(samples)
        openTopics()
        val triangle = name(samples.first())

        assertEquals("4 yanlış bekliyor, en zayıf konu", stateOf(triangle))
        assertEquals("3 yanlış bekliyor", stateOf(topicName("mat.basit-olaylarin-olma-olasiligi")))
        assertEquals("2 yanlış bekliyor", stateOf(topicName("mat.uslu-ifadeler")))
        assertEquals(null, stateOf("Doğrusal Denklemler"))
        compose.onNode(hasText("Doğrusal Denklemler") and hasText("Kayıt yok")).assertExists()
        press(Subject.SCIENCE.shortName)
        waitText("Basınç")
        assertEquals("Bütün yanlışlar öğrenildi", stateOf("Basınç"))
        compose.onNode(hasText("Basınç") and hasText("Öğrenildi")).assertExists()
        assertEquals("1 yanlış bekliyor", stateOf(topicName("fen.mevsimlerin-olusumu")))
        listOf("En zayıf", "3 ve üstü", "1 veya 2", "Bitti", "Yok").forEach { compose.onNodeWithText(it).assertExists() }
    }
}
