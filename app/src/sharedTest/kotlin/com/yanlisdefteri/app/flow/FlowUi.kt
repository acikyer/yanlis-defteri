package com.yanlisdefteri.app.flow

import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isEnabled
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput

private const val WAIT_MILLIS = 60_000L

// Robolectric'te compose.waitUntil ana kuyruğu işletmez; yalnız veriye bakan koşul arka plan işinin dönüşünü bekletir.
internal fun FlowRobot.waitUntil(condition: () -> Boolean) =
    compose.waitUntil(WAIT_MILLIS) {
        compose.waitForIdle()
        condition()
    }

internal fun FlowRobot.waitFor(matcher: SemanticsMatcher) =
    // Bildirim ya da widget ile soğuk açılışta ilk kök henüz kurulmamış olabilir.
    waitUntil { compose.onAllNodes(matcher).fetchSemanticsNodes(atLeastOneRootRequired = false).isNotEmpty() }

internal fun FlowRobot.see(text: String) = waitFor(hasText(text))

/** Görünene ve etkinleşene kadar bekler, gerekiyorsa kaydırır. */
internal fun FlowRobot.node(matcher: SemanticsMatcher): SemanticsNodeInteraction {
    waitFor(matcher and isEnabled())
    val target = matcher and isEnabled()
    val scrollable = compose.onAllNodes(target and hasAnyAncestor(hasScrollAction()))
    if (scrollable.fetchSemanticsNodes().isNotEmpty()) compose.onNode(target).performScrollTo()
    return compose.onNode(target)
}

internal fun FlowRobot.tap(matcher: SemanticsMatcher) {
    node(matcher).performClick()
    compose.waitForIdle()
}

internal fun FlowRobot.tap(text: String) = tap(hasText(text) and hasClickAction())

internal fun FlowRobot.tapDescription(description: String) = tap(hasContentDescription(description) and hasClickAction())

internal fun FlowRobot.type(
    label: String,
    value: String,
) {
    node(hasSetTextAction() and hasText(label)).performTextInput(value)
    compose.waitForIdle()
}
