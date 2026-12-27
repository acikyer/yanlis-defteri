package com.yanlisdefteri.core.ai

import com.yanlisdefteri.core.curriculum.CurriculumParser
import com.yanlisdefteri.core.edit.NormPoint
import com.yanlisdefteri.core.edit.NormRect
import com.yanlisdefteri.core.geometry.QuarterTurn
import com.yanlisdefteri.core.model.Difficulty
import com.yanlisdefteri.core.model.PageEdge
import com.yanlisdefteri.core.model.QuestionKind
import com.yanlisdefteri.core.model.RetakeReason
import com.yanlisdefteri.core.model.Subject
import com.yanlisdefteri.core.model.TagField
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AnalysisParserTest {
    private val parser = AnalysisParser(CurriculumParser.bundled())

    private val full = """{"sorular":[{"ana":true,"no":7,"kutu":[100,200,900,600],"tam":true,"eksik":null,
        "gorunen_siklar":["A","b","A","Z"],"ders":"matematik","konu":"ÜÇGENLER","tip":"sekil","zorluk":"Zor",
        "emin":{"ders":99,"konu":90,"tip":80,"zorluk":50,"no":95}}],
        "komutlar":{"dondur":-92,"golge":"orta","golge_yeri":"alt","kontrast":"hafif","netlik":"hafif",
        "koseler":null},"tekrar_cek":false,"tekrar_cek_nedeni":null}"""

    private fun NormRect.turned(turns: Int) = QuarterTurn.box(this, turns)

    private fun analysis(content: String) = requireNotNull(parser.analysis(content))

    private fun question(fields: String) = analysis("""{"sorular":[{$fields}]}""").questions.single()

    @Test
    fun readsEveryField() {
        val result = analysis(full)
        val question = result.questions.single()
        assertTrue(question.main && question.complete)
        assertEquals(7, question.number)
        assertEquals(NormRect(0.1, 0.2, 0.9, 0.6).turned(3), question.box)
        assertNull(question.missing)
        assertEquals(listOf("A", "B"), question.visibleOptions)
        assertEquals(Subject.MATH, question.subject)
        assertEquals("mat.ucgenler", question.topicId)
        assertEquals(QuestionKind.FIGURE, question.kind)
        assertEquals(Difficulty.HARD, question.difficulty)
        assertEquals(setOf(TagField.DIFFICULTY), question.uncertainFields)
        assertEquals(EditCommands(3, -2.0, 90, 65, 65, null), result.commands)
        assertNull(result.retake)
    }

    @Test
    fun skipsFencesAndSurroundingText() {
        val wrapped = "Elbette {not json}. İşte sonuç:\n```json\n$full\n```\nBaşka {\"a\":1}"
        assertEquals(analysis(full), analysis(wrapped))
    }

    @Test
    fun rejectsContentWithoutTheExpectedShape() {
        val noJson = listOf("", "Üzgünüm, yardımcı olamam.", "{\"a\":1}", "{\"sorular\":[")
        val wrongShape = listOf("{\"sorular\":[1,2]}", "{\"sorular\":null}")
        (noJson + wrongShape).forEach { assertNull(it, parser.analysis(it)) }
    }

    @Test
    fun toleratesMissingFieldsAndWrongTypes() {
        val question = question(""""no":"12","kutu":"yok","tam":"evet","gorunen_siklar":"A","ders":5,"emin":"abc"""")
        assertNull(question.box)
        assertNull(question.number)
        assertNull(question.subject)
        assertTrue(question.complete)
        assertTrue(question.visibleOptions.isEmpty())
        assertEquals(TagField.entries.toSet(), question.uncertainFields)
    }

    @Test
    fun readsTurkishNoInAnyCase() {
        listOf("hayır", "HAYIR", "Hayir").forEach { assertFalse(it, question(""""ana":"$it"""").main) }
    }

    @Test
    fun topicOutsideTheListIsNotCertain() {
        val question = question(""""ders":"Matematik","konu":"Trigonometri","emin":95""")
        assertNull(question.topicId)
        assertTrue(question.isCertain(TagField.SUBJECT))
        assertFalse(question.isCertain(TagField.TOPIC))
    }

    @Test
    fun unsureNumberStaysBlank() {
        assertNull(question(""""no":3,"emin":{"no":40}""").number)
        assertNull(question(""""no":3""").number)
        assertNull(question(""""no":3.5,"emin":99""").number)
        assertNull(question(""""no":0,"emin":99""").number)
        assertEquals(3, question(""""no":"3","emin":99""").number)
    }

    @Test
    fun numberNeedsMoreCertaintyThanOtherFields() {
        val low = question(""""no":3,"ders":"Matematik","emin":{"no":89,"ders":70}""")
        assertNull(low.number)
        assertFalse(low.isCertain(TagField.NUMBER))
        assertTrue(low.isCertain(TagField.SUBJECT))
        assertEquals(3, question(""""no":3,"emin":{"no":90}""").number)
    }

    @Test
    fun mapsRetakeClasses() {
        fun retake(fields: String) = analysis("""{"sorular":[{}],"tekrar_cek":true,$fields}""").retake
        assertEquals(
            RetakeReason.EdgeCut(PageEdge.TOP),
            retake(""""tekrar_cek_nedeni":"kenar_kesik","kesik_kenar":"üst""""),
        )
        assertEquals(RetakeReason.EdgeCut(null), retake(""""tekrar_cek_nedeni":"kenar_kesik""""))
        assertEquals(RetakeReason.HandCovering, retake(""""tekrar_cek_nedeni":"el""""))
        assertEquals(RetakeReason.Blurry, retake(""""tekrar_cek_nedeni":"bulanık""""))
        assertEquals(RetakeReason.Glare, retake(""""tekrar_cek_nedeni":"parlama""""))
        assertEquals(RetakeReason.LowResolution, retake(""""tekrar_cek_nedeni":"cozunurluk""""))
        assertEquals(RetakeReason.NoQuestion, retake(""""tekrar_cek_nedeni":"soru_yok""""))
        assertEquals(RetakeReason.Unclear, retake(""""tekrar_cek_nedeni":"sayfa kıvrık""""))
        assertEquals(RetakeReason.NoQuestion, analysis("""{"sorular":[]}""").retake)
    }

    @Test
    fun dropsUnknownCommandsAndClipsValues() {
        val commands =
            analysis(
                """{"sorular":[],"komutlar":{"dondur":500,"golge":250,"kontrast":"güçlü","netlik":-5,"sil":"hepsi"}}""",
            ).commands
        assertEquals(EditCommands(shadow = 100, contrast = 95, sharpness = 50), commands)
        assertEquals(EditCommands(), analysis("""{"sorular":[],"komutlar":"yok"}""").commands)
        val half = analysis("""{"sorular":[],"komutlar":{"dondur":180,"golge":"çok","kontrast":"orta"}}""").commands
        assertEquals(EditCommands(quarterTurns = 2, contrast = 80), half)
    }

    @Test
    fun validatesBoxes() {
        fun box(values: String) = question(""""kutu":$values""").box
        assertEquals(NormRect(0.0, 0.0, 1.0, 1.0), box("[-20,0,1010,1000]"))
        assertNull(box("[500,0,100,900]"))
        assertNull(box("[0,0,10,900]"))
        assertNull(box("[0,0,5000,900]"))
        assertNull(box("[0,0,900]"))
        assertNull(box("[0,0,\"x\",900]"))
    }

    @Test
    fun ordersAndValidatesPageCorners() {
        fun corners(values: String) = analysis("""{"sorular":[],"komutlar":{"koseler":$values}}""").commands.corners
        assertEquals(
            listOf(NormPoint(0.1, 0.1), NormPoint(0.9, 0.12), NormPoint(0.95, 0.9), NormPoint(0.05, 0.88)),
            corners("[[950,900],[100,100],[50,880],[900,120]]"),
        )
        assertNull(corners("[[0,0],[100,0],[100,100],[0,100]]"))
        assertNull(corners("[[0,0],[1000,0],[500,200],[0,1000]]"))
        assertNull(corners("[[0,0],[1000,0],[1000,1000]]"))
        assertNull(corners("[[0,0],[1000,0],[1000,1000],[0,9000]]"))
    }

    @Test
    fun readsTheSecondLook() {
        assertEquals(CorrectionCheck(true, EditCommands()), parser.check("""{"tamam":true,"komutlar":{"dondur":3}}"""))
        assertEquals(
            CorrectionCheck(false, EditCommands(quarterTurns = 0, fineRotation = 3.0)),
            parser.check("""```json{"tamam":"false","komutlar":{"dondur":3}}```"""),
        )
        assertNull(parser.check("""{"tamam":"belki"}"""))
        assertNull(parser.check("tamam"))
    }
}
