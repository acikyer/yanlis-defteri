package com.yanlisdefteri.app.e2e

import androidx.compose.material3.DatePickerDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import com.yanlisdefteri.app.ui.notebook.pickerMillis
import java.time.LocalDate
import java.util.Locale

/** Material tarih seçicisinde bir güne dokunur; gün adı seçicinin kendi biçimleyicisinden gelir. */
internal class DatePickerDriver(
    private val rule: ComposeTestRule,
) {
    @OptIn(ExperimentalMaterial3Api::class)
    fun click(day: LocalDate) {
        val formatter = DatePickerDefaults.dateFormatter()
        val name = checkNotNull(formatter.formatDate(pickerMillis(day), Locale.getDefault(), forContentDescription = true))
        val matcher: SemanticsMatcher =
            hasClickAction() and (hasText(name, substring = true) or hasContentDescription(name, substring = true))
        if (rule.onAllNodes(matcher).fetchSemanticsNodes().isEmpty()) {
            rule.onNode(hasScrollToNodeAction()).performScrollToNode(matcher)
        }
        rule.onNode(matcher).performScrollTo().performClick()
        rule.waitForIdle()
    }
}
