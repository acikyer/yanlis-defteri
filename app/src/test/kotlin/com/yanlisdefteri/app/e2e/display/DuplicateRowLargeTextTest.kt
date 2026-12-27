package com.yanlisdefteri.app.e2e.display

import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.flow.correction.CorrectionHost
import com.yanlisdefteri.app.ui.navigation.ResultsRoute
import com.yanlisdefteri.app.ui.results.FakeResultsGateway
import com.yanlisdefteri.app.ui.results.PAST_DAY
import com.yanlisdefteri.app.ui.results.ResultsSnapshot
import com.yanlisdefteri.app.ui.results.draft
import com.yanlisdefteri.app.ui.results.pair
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

private const val ROW = "2 soru zaten eklenmiş"

@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w360dp-h640dp-xhdpi", fontScale = 2.0f)
class DuplicateRowLargeTextTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun duplicateRowOpensTheDuplicateScreen() {
        val host = CorrectionHost(compose)
        val drafts = listOf(draft("1"), draft("3", duplicateOf = "1"), draft("2", duplicateOf = "50"))
        host.results = {
            FakeResultsGateway(ResultsSnapshot(drafts)).also { it.pairs.value = mapOf("3" to pair(addedOn = PAST_DAY)) }
        }
        host.show(ResultsRoute)
        compose.onNode(hasScrollToNodeAction()).performScrollToNode(hasText(ROW))

        compose.onNodeWithText(ROW).performClick()

        compose.onNodeWithText("Yeni fotoğraf").assertExists()
    }
}
