@file:Suppress("InvalidPackageDeclaration", "ktlint:standard:package-name")

package com.yanlisdefteri.app.flow.correction

import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.flow.see
import com.yanlisdefteri.app.flow.tap
import com.yanlisdefteri.app.flow.waitFor
import com.yanlisdefteri.app.testing.Covers
import com.yanlisdefteri.app.testing.ai.AiReply
import com.yanlisdefteri.app.testing.ai.AiRequestKind
import com.yanlisdefteri.app.testing.ai.FakeAiServer
import com.yanlisdefteri.app.testing.samples.SamplePage
import com.yanlisdefteri.data.db.QuestionStatus
import com.yanlisdefteri.data.db.TagState
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ThreeQuestionsFlowTest {
    @get:Rule
    val compose = createEmptyComposeRule()

    private val flow by lazy { CorrectionFlow(compose) }

    @Before
    fun setUp() = flow.setUp()

    @After
    fun tearDown() = flow.tearDown()

    @Test
    @Covers("AKIS-06")
    fun onePageBecomesThreeQuestionsEachWithItsOwnTag() {
        FakeAiServer(fallback = AiReply(answer = analysisOf("Üslü İfadeler", "Üçgenler", "Veri Analizi"))).use { server ->
            flow.connect(server.baseUrl, FakeAiServer.MODEL)
            flow.shareAndProcess(flow.sample(SamplePage.THREE_QUESTIONS))
            val robot = flow.robot

            robot.see("3 soru hazır")
            listOf("Soru 1, Üslü İfadeler", "Soru 2, Üçgenler", "Soru 3, Veri Analizi").forEach {
                robot.waitFor(hasContentDescription(it))
            }
            val drafts = flow.drafts()
            assertEquals(listOf(1, 2, 3), drafts.map { it.questionNo })
            assertEquals(3, drafts.map { it.topicId }.toSet().size)
            assertEquals(3, drafts.map { it.imageFile }.toSet().size)
            assertEquals(listOf(TagState.DONE, TagState.DONE, TagState.DONE), drafts.map { it.tagState })
            assertEquals(1, server.requests.count { it.kind == AiRequestKind.ANALYSIS })

            robot.tap("3 soruyu deftere kaydet")

            robot.see("Defter")
            listOf("Üslü İfadeler", "Üçgenler", "Veri Analizi").forEach(robot::see)
            assertEquals(List(3) { QuestionStatus.SAVED }, flow.saved().map { it.status })
        }
    }
}
