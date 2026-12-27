package com.yanlisdefteri.app.e2e

import android.content.Context
import android.content.Intent
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.espresso.intent.Intents
import com.yanlisdefteri.app.MainActivity
import com.yanlisdefteri.app.testing.samples.SampleEntry
import com.yanlisdefteri.app.testing.seed.SampleTags
import com.yanlisdefteri.app.testing.seed.SeededApp
import com.yanlisdefteri.app.testing.ui.DeadButtonProbe
import com.yanlisdefteri.app.testing.ui.reactionWindow
import com.yanlisdefteri.core.curriculum.CurriculumParser
import com.yanlisdefteri.data.db.QuestionEntity
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.hamcrest.Matcher
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import kotlin.math.abs

private const val WAIT_MS = 10_000L
private const val REACTION_MILLIS = 300L
private const val PLACEHOLDER_RATIO = 0.6f
private const val IMAGE = "Soru görseli"

/** Gerçek etkinlik, gerçek veritabanı ve gerçek gezinme. */
@Suppress("TooManyFunctions")
abstract class AppE2eTest {
    @get:Rule(order = 0)
    val app = SeededApp()

    @get:Rule(order = 1)
    val compose = createEmptyComposeRule()

    private var scenario: ActivityScenario<MainActivity>? = null

    @After
    fun closeApp() {
        scenario?.close()
    }

    protected fun probe(
        allowed: Map<String, String>,
        open: () -> Unit,
    ) {
        pressAll(allowed, open)
    }

    protected fun pressAll(
        allowed: Map<String, String>,
        open: () -> Unit,
    ): List<String> {
        val pressed = DeadButtonProbe(compose, open, allowed, waitMillis = reactionWindow(REACTION_MILLIS)).probe()

        assertTrue("Hiçbir düğmeye basılmadı", pressed.isNotEmpty())
        return pressed
    }

    /** Açık etkinlik varsa kapatır; yeni etkinlik [intent] yoksa ana ekrandan başlar. */
    protected fun launch(intent: Intent? = null) {
        scenario?.close()
        scenario =
            if (intent == null) {
                ActivityScenario.launch(MainActivity::class.java)
            } else {
                val context = ApplicationProvider.getApplicationContext<Context>()
                ActivityScenario.launch(Intent(intent).setClass(context, MainActivity::class.java))
            }
        compose.waitForIdle()
    }

    protected fun onActivity(block: (MainActivity) -> Unit) {
        checkNotNull(scenario).onActivity(block)
        compose.waitForIdle()
    }

    /** Yapılandırma değişikliğinde sistemin yaptığı gibi etkinliği yeniden kurar. */
    protected fun recreate() {
        checkNotNull(scenario).recreate()
        compose.waitForIdle()
    }

    /** Basışın kalıcı değiştirdiği veriyi geri getirir. */
    protected fun resetData(samples: List<SampleEntry> = app.entries) {
        scenario?.close()
        runBlocking { app.reset(samples) }
    }

    protected fun launchHome() {
        launch()
        waitText(if (app.entries.isEmpty()) "İlk yanlışını ekle" else "A4 hazırla")
    }

    protected fun launchNotebook() {
        launchHome()
        tab("Defter")
        waitText("${app.entries.size} soru")
        waitImages()
    }

    protected fun systemBack() {
        checkNotNull(scenario).onActivity { it.onBackPressedDispatcher.onBackPressed() }
        compose.waitForIdle()
    }

    /** Android 12'den beri kökteki geri, etkinliği bitirmeden arkaya atabilir. */
    protected fun hasLeftApp(): Boolean {
        val current = checkNotNull(scenario)
        if (current.state != Lifecycle.State.RESUMED) return true
        var finishing = false
        current.onActivity { finishing = it.isFinishing }
        return finishing
    }

    // Robolectric'te compose.waitUntil ana kuyruğu işletmez; yalnız veriye bakan koşul arka plan işinin dönüşünü bekletir.
    protected fun waitUntil(condition: () -> Boolean) =
        compose.waitUntil(WAIT_MS) {
            compose.waitForIdle()
            condition()
        }

    /** Espresso `intended` pencere odağı ister; gönderilen niyet odaksız da beklenebilir. Tam bir eşleşme olmalı. */
    protected fun awaitIntent(matcher: Matcher<Intent>): Intent {
        fun matches() = Intents.getIntents().filter(matcher::matches)
        compose.waitUntil("Beklenen niyet gönderilmedi: $matcher", WAIT_MS) {
            compose.waitForIdle()
            matches().isNotEmpty()
        }
        val found = matches()
        assertEquals("Niyet bir kez gönderilmeliydi: $matcher", 1, found.size)
        return found.single()
    }

    private fun texts(text: String) = compose.onAllNodesWithText(text).fetchSemanticsNodes()

    private fun descriptions(text: String) = compose.onAllNodesWithContentDescription(text).fetchSemanticsNodes()

    protected fun waitText(text: String) = waitUntil { texts(text).isNotEmpty() }

    protected fun waitDescription(text: String) = waitUntil { descriptions(text).isNotEmpty() }

    protected fun waitGone(text: String) = waitUntil { texts(text).isEmpty() }

    /** Geniş kartlar görseli gelince uzar; tek kartınki yetmez, yoksa alttaki düğmeler dokunurken kayar. */
    protected fun waitImages() {
        if (app.entries.isNotEmpty()) {
            val names = app.entries.map(::name)
            val card =
                SemanticsMatcher("soru kartı") { node ->
                    node.config.getOrNull(SemanticsProperties.Text).orEmpty().any { it.text in names }
                }
            waitUntil {
                // Önden hazırlanıp yerleştirilmeyen kart görselini hiç çözmez.
                val cards = compose.onAllNodes(card and hasClickAction()).fetchSemanticsNodes().filter { it.layoutInfo.isPlaced }
                cards.isNotEmpty() && cards.all { IMAGE in it.config.getOrNull(SemanticsProperties.ContentDescription).orEmpty() }
            }
        }
        waitCards()
    }

    // Geç gelen görsel altındaki düğmeleri basış sırasında kaydırır; listedeki her geniş kart beklenir.
    private fun waitCards() {
        val boxes = isToggleable() and hasContentDescription(" seç", substring = true)
        waitUntil { compose.onAllNodes(boxes).fetchSemanticsNodes().all { isSettled(it) } }
        compose.waitForIdle()
    }

    /** Sık liste satırı yer tutucudan bile kısadır; geniş kart görseli ya da hatası gelene kadar oturmamıştır. */
    private fun isSettled(box: SemanticsNode): Boolean {
        val card = checkNotNull(box.parent)
        // Sık satırda onay kutusu dikeyde ortadadır; büyük yazıda satır yer tutucu oranını aşar.
        val compact = abs(box.middle() - card.middle()) <= 1f
        val descriptions = card.config.getOrNull(SemanticsProperties.ContentDescription).orEmpty()
        // Tembel liste yerleştirmediği öğeleri de ağaçta tutar.
        return !card.layoutInfo.isPlaced ||
            compact ||
            card.size.height < card.size.width * PLACEHOLDER_RATIO ||
            descriptions.any { it == IMAGE || it == "Görsel açılamadı" }
    }

    // Sınırlar görünür alana kırpılır; yarım satırda ortası kayar.
    private fun SemanticsNode.middle() = positionInRoot.y + size.height / 2f

    /** Ekran geçişinde aynı yazı iki ekranda birden durabilir; teke inmesi beklenir. */
    protected fun shown(text: String) {
        waitUntil { texts(text).size == 1 }
        compose.onNodeWithText(text).assertIsDisplayed()
    }

    protected fun absent(text: String) = compose.onNodeWithText(text).assertDoesNotExist()

    protected fun click(text: String) {
        waitText(text)
        compose.onNodeWithText(text).performClick()
        compose.waitForIdle()
    }

    /** Kaydırılan sayfada görünmeyen yazıya önce gidilir. */
    protected fun scrollClick(text: String) {
        waitText(text)
        compose.onNodeWithText(text).performScrollTo().performClick()
        compose.waitForIdle()
    }

    protected fun tap(description: String) {
        waitDescription(description)
        compose.onNodeWithContentDescription(description).performClick()
        compose.waitForIdle()
    }

    protected fun bottomTab(name: String) =
        compose.onNode(
            hasText(name) and isSelectable() and
                hasAnyAncestor(SemanticsMatcher.expectValue(SemanticsProperties.PaneTitle, "Ana menü")),
        )

    protected fun tab(name: String) {
        // Tema tercihi okunana kadar içerik çizilmez.
        waitUntil {
            val node = hasText(name) and isSelectable()
            compose.onAllNodes(node).fetchSemanticsNodes().isNotEmpty()
        }
        bottomTab(name).performClick()
        compose.waitForIdle()
        bottomTab(name).assertIsSelected()
    }

    /** Defter ve arama listesinde ekran dışında kalan öğeyi görünür yapar; yatay ders çipleri listeden önce gelir. */
    private fun scrollList(matcher: SemanticsMatcher) {
        val lists = compose.onAllNodes(hasScrollToNodeAction())
        val last = lists.fetchSemanticsNodes().lastIndex
        check(last >= 0) { "Kaydırılan liste yok" }
        lists[last].performScrollToNode(matcher)
        compose.waitForIdle()
    }

    protected fun reveal(description: String) = scrollList(hasContentDescription(description))

    protected fun revealText(text: String) = scrollList(hasText(text))

    protected fun name(entry: SampleEntry): String = topicName(SampleTags.topicId(entry.topic))

    protected fun topicName(id: String): String =
        checkNotNull(CurriculumParser.bundled().topic(id)) { "Konu yok: $id" }.topic.name

    /** Defterde başlığın saydığı ve listede görünen sorular tam olarak [expected] olmalı. */
    protected fun assertListed(expected: List<SampleEntry>) {
        val total = app.entries.size
        shown(if (expected.size == total) "$total soru" else "${expected.size} soru gösteriliyor, toplam $total")
        expected.forEach {
            reveal("${name(it)} seç")
            compose.onNodeWithContentDescription("${name(it)} seç").assertExists()
        }
        (app.entries - expected.toSet()).forEach { compose.onNodeWithContentDescription("${name(it)} seç").assertDoesNotExist() }
    }

    /** Seçim arka planda hesaplanır; alt çubuk yerleşimi kaydırmadan sonraki dokunuşa geçilmez. */
    protected fun select(entry: SampleEntry) {
        val description = "${name(entry)} seç"
        reveal(description)
        waitCards()
        val before = toggleState(description)
        tap(description)
        waitUntil { toggleState(description) != before }
        compose.waitForIdle()
    }

    private fun toggleState(description: String) =
        descriptions(description).singleOrNull()?.config?.getOrNull(SemanticsProperties.ToggleableState)

    protected fun stored(entry: SampleEntry): QuestionEntity =
        runBlocking { checkNotNull(app.data.questions.get(app.ids.getValue(entry.id))) }

    protected fun allStored(): Map<Int, QuestionEntity> = app.entries.associate { it.id to stored(it) }

    protected fun bookName(id: String?): String? =
        runBlocking {
            app.data.books
                .observe()
                .first()
                .firstOrNull { it.id == id }
                ?.name
        }
}
