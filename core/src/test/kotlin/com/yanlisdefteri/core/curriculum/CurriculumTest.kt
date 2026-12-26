package com.yanlisdefteri.core.curriculum

import com.yanlisdefteri.core.model.Subject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class CurriculumTest {
    private val curriculum = CurriculumParser.bundled()

    @Test
    fun bundledListIsComplete() {
        assertEquals(1, curriculum.version)
        assertEquals(Subject.entries, curriculum.subjects.map { it.subject })
        assertEquals(listOf(12, 22, 21, 39, 25, 10), curriculum.subjects.map { it.topics.size })
        assertEquals(listOf(6, 7, 6, 7, 5, 10), curriculum.subjects.map { it.units.size })
    }

    @Test
    fun historyUnitsHaveOutcomeCounts() {
        val units = curriculum.subject(Subject.HISTORY)?.units.orEmpty()
        assertEquals(listOf(4, 8, 7, 9, 3, 3, 5), units.map { it.topics.size })
    }

    @Test
    fun topicIdsAreStable() {
        assertEquals("Çarpanlar ve Katlar", curriculum.topic("mat.carpanlar-ve-katlar")?.topic?.name)
        assertEquals(Subject.SCIENCE, curriculum.topic("fen.basinc")?.subject)
        assertNull(curriculum.topic("yok"))
    }

    @Test
    fun findsNamesDespiteCaseApostropheAndSpacing() {
        assertNotNull(curriculum.findTopic(Subject.SCIENCE, "  TÜRKİYE'DE   kimya ENDÜSTRİSİ "))
        assertNotNull(curriculum.findTopic(Subject.HISTORY, "lozan antlaşması"))
        assertNotNull(curriculum.findTopic(Subject.RELIGION, "DİN, BİREY VE TOPLUM"))
        assertNotNull(curriculum.findTopic(Subject.TURKISH, "BAŞLIK"))
        assertNotNull(curriculum.findTopic(Subject.ENGLISH, "IN THE KITCHEN"))
        assertNotNull(curriculum.findTopic(Subject.ENGLISH, "ın the kitchen"))
        assertNull(curriculum.findTopic(Subject.MATH, "Basınç"))
        assertNull(curriculum.findTopic(Subject.MATH, ""))
        assertEquals(Subject.HISTORY, curriculum.findSubject("t.c. inkılap tarihi ve atatürkçülük"))
        assertEquals(Subject.ENGLISH, curriculum.findSubject("İNGİLİZCE"))
        assertNull(curriculum.findSubject("Almanca"))
    }

    private fun json(
        subject: String = "MATH",
        units: String = unit("u1", "t1", "Konu"),
        version: Int = 2,
    ) = """{"version":$version,"subjects":[{"id":"$subject","units":[$units]}]}"""

    private fun unit(
        id: String,
        topicId: String,
        topicName: String,
    ) = """{"id":"$id","name":"Ünite","topics":[{"id":"$topicId","name":"$topicName"}]}"""

    private fun failure(text: String): String =
        assertThrows(CurriculumException::class.java) { CurriculumParser.parse(text) }.message.orEmpty()

    @Test
    fun parsesAnUpdatedFile() {
        val parsed = CurriculumParser.parse(json())
        assertEquals(2, parsed.version)
        assertEquals(
            "t1",
            parsed.subjects
                .single()
                .topics
                .single()
                .id,
        )
    }

    @Test
    fun rejectsBrokenFiles() {
        assertTrue(failure(json(subject = "LATIN")).startsWith("Bilinmeyen ders"))
        assertTrue(failure(json(units = unit("t1", "t1", "A"))).startsWith("Yinelenen kimlik"))
        val sameId = unit("u1", "a", "A") + "," + unit("u2", "a", "B")
        val sameName = unit("u1", "a", "A") + "," + unit("u2", "b", "a")
        assertTrue(failure(json(units = sameId)).startsWith("Yinelenen kimlik"))
        assertTrue(failure(json(units = sameName)).startsWith("Yinelenen konu"))
        assertTrue(failure(json(units = unit("u1", "a", " "))).startsWith("Boş ad"))
        assertTrue(failure(json(units = unit("u1", "", "A"))).startsWith("Boş kimlik"))
        assertTrue(failure(json(units = "")).startsWith("Derste ünite yok"))
        assertTrue(failure(json(units = """{"id":"u","name":"Ü","topics":[]}""")).startsWith("Ünitede konu yok"))
        assertTrue(failure(json(version = 0)).contains("sürümü"))
        assertTrue(failure("""{"version":1,"subjects":[]}""").contains("ders yok"))
        assertTrue(failure("bozuk").contains("biçim"))
        assertTrue(failure("""{"subjects":[]}""").contains("biçim"))
        val first = """{"id":"MATH","units":[${unit("u1", "a", "A")}]}"""
        val twice = first + "," + """{"id":"MATH","units":[${unit("u2", "b", "B")}]}"""
        assertTrue(failure("""{"version":1,"subjects":[$twice]}""").startsWith("Ders iki kez"))
    }
}
