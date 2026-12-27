package com.yanlisdefteri.app.processing

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.core.ai.CorrectionCheck
import com.yanlisdefteri.core.ai.EditCommands
import com.yanlisdefteri.core.model.RetakeReason
import com.yanlisdefteri.data.db.PhotoSource
import com.yanlisdefteri.data.db.PhotoState
import com.yanlisdefteri.data.db.QuestionStatus
import com.yanlisdefteri.data.db.TagState
import com.yanlisdefteri.data.queue.NewPhoto
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** Kullanıcı çerçeveleri ve aynı orijinali paylaşan kayıtlar. */
@RunWith(AndroidJUnit4::class)
class UserRegionsTest {
    private val harness = Harness()
    private val editor = harness.editor
    private val vision = harness.vision

    @Test
    fun userRegionsKeepEngineRotationAndTakeLabelsFromTheOverlappingQuestion() =
        runBlocking<Unit> {
            // Çerçeveler çevrilmemiş fotoğraftadır; yarım dönüşte yer değiştirir.
            val top = box(0.0, 0.0, 1.0, 0.4)
            val bottom = box(0.0, 0.6, 1.0, 1.0)
            harness.add(regions = listOf(bottom, top))
            editor.turns = 2
            // Yapay zekâ döndürme istemedi: kutusu motorun düzleminde alt taraftadır.
            vision.fallback =
                analysis(
                    aiQuestion(box = box(0.0, 0.0, 1.0, 0.4), number = 7),
                    commands = EditCommands(quarterTurns = 0, shadow = 90, contrast = 70, sharpness = 60),
                )

            harness.run()

            val saved = harness.questions()
            assertEquals(listOf(top, bottom), saved.map { it.recipe.crop })
            assertEquals(listOf(2, 2), saved.map { it.recipe.quarterTurns })
            assertEquals(listOf(true, true), saved.map { it.recipe.cropExact })
            assertEquals(listOf(90, 70, 60), saved[0].recipe.run { listOf(shadow, contrast, sharpness) })
            assertEquals(listOf(null, 7), saved.map { it.questionNo })
            assertEquals(listOf(TagState.PENDING, TagState.DONE), saved.map { it.tagState })
            assertEquals(listOf(QuestionStatus.DRAFT, QuestionStatus.DRAFT), saved.map { it.status })
        }

    @Test
    fun userRegionsOfASidewaysPhotoAreTurnedIntoTheEnginePlane() =
        runBlocking<Unit> {
            editor.turns = 1
            val drawn = box(0.0, 0.0, 0.5, 1.0)
            val upright = box(0.0, 0.0, 1.0, 0.5)
            // Yapay zekâ kutusu, kendi istediği dönüş uygulanmış düzlemdedir.
            listOf(0 to drawn, 1 to upright).forEach { (turns, seen) ->
                harness.add(regions = listOf(drawn))
                vision.fallback = analysis(aiQuestion(box = seen), commands = EditCommands(quarterTurns = turns))

                harness.run()

                val saved = harness.questions().last()
                assertEquals(upright, saved.recipe.crop)
                assertEquals(1, saved.recipe.quarterTurns)
                assertEquals("$turns", TagState.DONE, saved.tagState)
            }
        }

    @Test
    fun theDirectionTheUserSawWinsOverTheEngine() =
        runBlocking<Unit> {
            editor.turns = 0
            val drawn = box(0.0, 0.0, 0.5, 1.0)
            val upright = box(0.0, 0.0, 1.0, 0.5)
            harness.add(regions = listOf(drawn), regionTurns = 1)
            // Yapay zekâ kutusu döndürülmemiş düzlemdedir; eşleme yine kullanıcının yönünde yapılır.
            vision.fallback = analysis(aiQuestion(box = drawn, number = 7), commands = EditCommands(quarterTurns = 0))

            harness.run()

            val saved = harness.questions().single()
            assertEquals(1, saved.recipe.quarterTurns)
            assertEquals(upright, saved.recipe.crop)
            assertEquals(7, saved.questionNo)
        }

    @Test
    fun withoutAUserDirectionTheEngineDecides() =
        runBlocking<Unit> {
            editor.turns = 0
            val drawn = box(0.0, 0.0, 0.5, 1.0)
            harness.add(regions = listOf(drawn), regionTurns = null)

            harness.run()

            val saved = harness.questions().single()
            assertEquals(0, saved.recipe.quarterTurns)
            assertEquals(drawn, saved.recipe.crop)
        }

    @Test
    fun theCheckRoundNeverTurnsAwayFromTheUserDirection() =
        runBlocking<Unit> {
            val drawn = box(0.0, 0.0, 0.5, 1.0)
            val turnAgain =
                VisionOutcome.Success(
                    CorrectionCheck(false, EditCommands(quarterTurns = 1, fineRotation = 3.0, shadow = 90)),
                )
            vision.checkFallback = turnAgain
            harness.add(regions = listOf(drawn), regionTurns = 1)

            harness.run()

            val saved = harness.questions().single()
            assertEquals(1, saved.recipe.quarterTurns)
            assertEquals(0.0, saved.recipe.fineRotation, 0.0)
            assertEquals(box(0.0, 0.0, 1.0, 0.5), saved.recipe.crop)
            assertEquals(90, saved.recipe.shadow)
        }

    @Test
    fun theCheckRoundStillStraightensASmallTilt() =
        runBlocking<Unit> {
            vision.checkFallback = VisionOutcome.Success(CorrectionCheck(false, EditCommands(fineRotation = 2.0)))
            harness.add(regions = listOf(box(0.0, 0.0, 0.5, 1.0)), regionTurns = 1)

            harness.run()

            val saved = harness.questions().single()
            assertEquals(1, saved.recipe.quarterTurns)
            assertEquals(2.0, saved.recipe.fineRotation, 0.0)
        }

    @Test
    fun sharedOriginalLivesUntilItsLastRecordIsGone() =
        runBlocking<Unit> {
            vision.fallback = VisionOutcome.NotConfigured
            val first = harness.add().single()
            val original = harness.photo(first).originalFile
            val region = listOf(box(0.0, 0.0, 1.0, 0.5))
            harness.queue.enqueue(listOf(NewPhoto(original, PhotoSource.CAMERA, regions = region)))
            val unused =
                harness.queue
                    .enqueue(listOf(NewPhoto(original, PhotoSource.CAMERA)))
                    .single()
            harness.queue.claimNext()
            harness.queue.claimNext()
            harness.queue.claimNext()
            harness.queue.markRetake(unused, RetakeReason.Blurry)
            harness.queue.recoverInterrupted()
            harness.run()
            val file = harness.data.files.file(original)
            val (one, two) = harness.questions()

            check(harness.queue.discard(unused))
            assertTrue(file.exists())
            harness.data.questions.delete(listOf(one.id))
            assertTrue(file.exists())
            harness.data.questions.delete(listOf(two.id))
            assertFalse(file.exists())
        }

    @Test
    fun userRegionsAreNeverSentBackForRetake() =
        runBlocking<Unit> {
            val drawn = harness.add(regions = listOf(box(0.0, 0.0, 1.0, 0.4))).single()
            editor.inspection = { RetakeReason.Blurry }
            vision.fallback = analysis(retake = RetakeReason.Unclear)

            harness.run()

            assertEquals(PhotoState.DONE, harness.photo(drawn).state)

            // Boş listede motor da çerçeve bulamazsa bütün sayfa işlenir.
            editor.frames = emptyList()
            vision.fallback = VisionOutcome.NotConfigured
            val empty = harness.add(regions = emptyList()).single()
            harness.run()

            assertEquals(PhotoState.DONE, harness.photo(empty).state)
        }

    @Test
    fun weakOverlapGivesNoLabels() =
        runBlocking<Unit> {
            harness.add(regions = listOf(box(0.0, 0.0, 1.0, 0.5)))
            vision.fallback = analysis(aiQuestion(box = box(0.0, 0.4, 1.0, 1.0)))

            harness.run()

            val question = harness.questions().single()
            assertEquals(TagState.PENDING, question.tagState)
            assertEquals(QuestionStatus.DRAFT, question.status)
        }
}
