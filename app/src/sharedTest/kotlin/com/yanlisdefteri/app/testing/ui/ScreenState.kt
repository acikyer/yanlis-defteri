package com.yanlisdefteri.app.testing.ui

import android.content.Intent
import android.os.Build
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

internal const val NODE = "öğe "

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
            put("niyetler", intents.toString())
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
