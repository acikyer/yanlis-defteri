package com.yanlisdefteri.app.e2e

import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.junit4.ComposeTestRule
import com.yanlisdefteri.app.testing.ui.displayName
import com.yanlisdefteri.core.model.MistakeReason
import com.yanlisdefteri.core.model.Subject

internal val subjectValues = Subject.entries.flatMap { listOf(it.shortName, it.displayName) }.toSet()
internal val reasonValues = MistakeReason.entries.map { it.displayName }.toSet()

/** Adı listedeki sabit yazıyla bilinemeyen satırlar (soru satırları) için ekrandaki gerçek adlar. */
internal fun ComposeTestRule.clickableNamesStartingWith(titles: Set<String>): Set<String> =
    onAllNodes(hasClickAction())
        .fetchSemanticsNodes()
        .map { it.displayName }
        .filter { name -> titles.any { name.startsWith("$it, ") } }
        .toSet()
