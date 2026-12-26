package com.yanlisdefteri.app.testing.ui

import android.content.Intent
import android.os.Build
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.runner.intent.IntentCallback
import androidx.test.runner.intent.IntentMonitorRegistry
import androidx.test.runner.lifecycle.ActivityLifecycleMonitorRegistry
import androidx.test.runner.lifecycle.Stage
import androidx.test.uiautomator.UiDevice
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.math.abs

private val visibleKeys =
    listOf(
        SemanticsProperties.ContentDescription,
        SemanticsProperties.Text,
        SemanticsProperties.EditableText,
        SemanticsProperties.TextSelectionRange,
        SemanticsProperties.StateDescription,
        SemanticsProperties.ToggleableState,
        SemanticsProperties.Selected,
        SemanticsProperties.Disabled,
        SemanticsProperties.Heading,
        SemanticsProperties.PaneTitle,
        SemanticsProperties.ProgressBarRangeInfo,
        SemanticsProperties.Focused,
        SemanticsProperties.Error,
        SemanticsProperties.IsDialog,
        SemanticsProperties.IsPopup,
        SemanticsProperties.TestTag,
    )

// Yalnız ekran okuyucunun sunduğu durum da değişiklik sayılır: alt sayfa tutamağı açarken yalnız bunlar değişebilir.
private val stateActions = listOf(SemanticsActions.Expand, SemanticsActions.Collapse, SemanticsActions.Dismiss)

internal const val NODE = "öğe "
private const val INTENT = "niyet "

private val instanceHash = Regex("@\\d+")

/** İki parmak izi arasında eklenen (+) ve silinen (-) görünümler; kimlikler yeniden açılışta değiştiği için sayılmaz. */
internal fun changes(
    before: Map<String, String>,
    after: Map<String, String>,
    ignored: Set<String> = emptySet(),
): Map<String, Int> {
    val counts = mutableMapOf<String, Int>()

    fun count(
        snapshot: Map<String, String>,
        sign: Int,
    ) = snapshot.filterKeys { it !in ignored }.forEach { (key, value) ->
        val item = key.substringBefore(' ') + " " + value.replace(instanceHash, "")
        counts.merge(item, sign, Int::plus)
    }
    count(after, 1)
    count(before, -1)
    return counts.filterValues { it != 0 }
}

/** Her ekleme ve silme ayrı bir iz olur; farklı anlarda görülen değişiklikler birleştirilebilir. */
internal fun Map<String, Int>.marks(): List<String> =
    flatMap { (item, count) ->
        val sign = if (count > 0) "+" else "-"
        (1..abs(count)).map { "$sign$it $item" }
    }

/** İki açılış aynı ekranı mı verdi? Kendiliğinden değişen [restless] öğelerin yeri farklı olabilir. */
internal fun opensAlike(
    first: Map<String, String>,
    second: Map<String, String>,
    restless: Set<String>,
): Boolean {
    fun Map<String, String>.nodes() = filterKeys { it.startsWith(NODE) }
    val difference = changes(first.nodes().filterKeys { it !in restless }, second.nodes()).values
    return difference.all { it > 0 } && difference.sum() <= restless.size
}

/** Kullanıcının fark edebileceği her şeyin parmak izi: ekran, açılan pencere, niyet ve öndeki uygulama. */
internal class ScreenState(
    private val rule: ComposeTestRule,
) : AutoCloseable {
    private val intents = CopyOnWriteArrayList<String>()
    private val callback = IntentCallback { intent: Intent -> intents += intent.toString() }

    init {
        IntentMonitorRegistry.getInstance().addIntentCallback(callback)
    }

    override fun close() {
        IntentMonitorRegistry.getInstance().removeIntentCallback(callback)
    }

    /** Anahtar "öğe <id>" ya da pencere dışı bir iz; değer o anki görünümüdür. */
    fun snapshot(): Map<String, String> =
        buildMap {
            rule.onAllNodes(isRoot()).fetchSemanticsNodes(atLeastOneRootRequired = false).forEach { dump(it) }
            intents.forEachIndexed { index, intent -> put("$INTENT$index", intent) }
            put("etkinlikler", resumedActivities().toString())
            if (Build.FINGERPRINT != "robolectric") {
                put("paket", UiDevice.getInstance(InstrumentationRegistry.getInstrumentation()).currentPackageName.orEmpty())
            }
        }

    private fun MutableMap<String, String>.dump(node: SemanticsNode) {
        put("$NODE${node.id}", describe(node))
        node.children.forEach { dump(it) }
    }

    private fun describe(node: SemanticsNode): String =
        buildString {
            append(node.boundsInRoot)
            visibleKeys.forEach { key -> node.config.getOrNull(key)?.let { append(' ').append(key.name).append('=').append(it) } }
            stateActions.filter { it in node.config }.forEach { append(" eylem=").append(it.name) }
            node.config.getOrNull(SemanticsProperties.VerticalScrollAxisRange)?.let { append(" dikey=").append(it.value()) }
            node.config.getOrNull(SemanticsProperties.HorizontalScrollAxisRange)?.let { append(" yatay=").append(it.value()) }
        }

    private fun resumedActivities(): List<String> {
        var names = emptyList<String>()
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            names =
                ActivityLifecycleMonitorRegistry
                    .getInstance()
                    .getActivitiesInStage(Stage.RESUMED)
                    .map { "${it.javaClass.name}@${System.identityHashCode(it)} kapanıyor=${it.isFinishing}" }
        }
        return names
    }
}
