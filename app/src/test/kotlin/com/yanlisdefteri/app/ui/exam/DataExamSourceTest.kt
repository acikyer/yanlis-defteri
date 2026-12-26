package com.yanlisdefteri.app.ui.exam

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.testing.ExamScenario
import com.yanlisdefteri.app.testing.await
import com.yanlisdefteri.core.curriculum.CurriculumParser
import com.yanlisdefteri.core.model.Subject
import com.yanlisdefteri.data.question.AiTags
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class DataExamSourceTest {
    private val scenario = ExamScenario()
    private val topic = checkNotNull(CurriculumParser.bundled().subject(Subject.MATH)).topics.first()

    @Test
    fun namesTopicThenSubjectThenNothingAndPointsAtTheStoredImage() {
        val listed = scenario.questions(1, AiTags(Subject.MATH, topic.id)).single()
        val unlisted = scenario.questions(1, AiTags(Subject.SCIENCE, "bilinmeyen")).single()
        val untagged = scenario.questions(1, AiTags()).single()

        val found = scenario.source.questions.await { it.size == 3 }

        assertEquals(topic.name, found.getValue(listed).topicName)
        assertEquals("Fen", found.getValue(unlisted).topicName)
        assertNull(found.getValue(untagged).topicName)
        assertTrue(found.getValue(listed).image.isFile)
    }
}
