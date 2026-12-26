package com.yanlisdefteri.app.ui.edit

import com.yanlisdefteri.core.edit.ColorMode
import com.yanlisdefteri.core.edit.EditRecipe
import com.yanlisdefteri.core.edit.NormRect
import com.yanlisdefteri.core.geometry.QuarterTurn
import com.yanlisdefteri.imaging.PhotoInput
import com.yanlisdefteri.imaging.ops.bytes
import com.yanlisdefteri.imaging.ops.rotateQuarter
import com.yanlisdefteri.imaging.pipeline.pixelRect
import kotlinx.coroutines.runBlocking
import nu.pattern.OpenCV
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.opencv.core.CvType
import org.opencv.core.Mat
import org.robolectric.RobolectricTestRunner

private val AUTO =
    EditRecipe(crop = NormRect(0.05, 0.08, 0.95, 0.30), shadow = 60, contrast = 30, sharpness = 40, color = ColorMode.GRAY)
private val NEW_BOX = CropBox(0.1f, 0.4f, 0.9f, 0.5f)

@RunWith(RobolectricTestRunner::class)
class DataEditRecoveryTest {
    private val fixture = GatewayFixture()
    private val gateway = fixture.gateway

    @Test
    fun newFrameOnTurnedQuestionIsSentInUnturnedCoordinates() =
        runBlocking {
            val (photoId, _) = fixture.addPhoto(AUTO.copy(quarterTurns = 1))
            val source = checkNotNull(gateway.loadPhoto(photoId))

            assertTrue(gateway.split(photoId, source.frames + CropFrame(null, NEW_BOX)))

            val sent = fixture.added.single().single()
            assertTrue(sent.sameAs(NormRect(0.4, 0.1, 0.5, 0.9)))
            assertTrue(QuarterTurn.box(sent, 1).sameAs(NEW_BOX.toNormRect()))
            assertEquals(listOf(1), fixture.sentTurns)
        }

    @Test
    fun reprocessUsesTheDirectionShownOnScreen() =
        runBlocking {
            fixture.detectedTurns = 3
            val (photoId, _) = fixture.addPhoto()
            checkNotNull(gateway.loadPhoto(photoId))

            gateway.split(photoId, listOf(CropFrame(null, NEW_BOX)))

            assertTrue(
                fixture.reprocessed
                    .single()
                    .single()
                    .sameAs(NormRect(0.5, 0.1, 0.6, 0.9)),
            )
            assertEquals(listOf(3), fixture.sentTurns)
        }

    @Test
    fun questionsPreparedMeanwhileAreLeftUntouched() =
        runBlocking {
            val (photoId, _) = fixture.addPhoto()
            checkNotNull(gateway.loadPhoto(photoId))
            val ids = fixture.data.photoQueue.complete(photoId, listOf(fixture.newQuestion(AUTO)))

            assertFalse(gateway.split(photoId, listOf(CropFrame(null, NEW_BOX))))

            assertNotNull(fixture.data.questions.get(ids.single()))
            assertTrue(fixture.added.isEmpty() && fixture.reprocessed.isEmpty() && fixture.written.isEmpty())
        }

    @Test
    fun splitWithoutAnOpenSessionChangesNothing() =
        runBlocking {
            val (photoId, ids) = fixture.addPhoto(AUTO)

            assertFalse(gateway.split(photoId, listOf(CropFrame(null, NEW_BOX))))

            assertNotNull(fixture.data.questions.get(ids.single()))
            assertTrue(fixture.added.isEmpty() && fixture.reprocessed.isEmpty())
        }

    @Test
    fun retryAfterFailedDeleteAddsOnlyOnce() =
        runBlocking {
            val (photoId, ids) = fixture.addPhoto(AUTO)
            checkNotNull(gateway.loadPhoto(photoId))
            val frames = listOf(CropFrame(null, NEW_BOX))

            fixture.failDelete = true
            assertThrows(IllegalStateException::class.java) { runBlocking { gateway.split(photoId, frames) } }
            fixture.failDelete = false
            gateway.split(photoId, frames)

            assertEquals(1, fixture.added.size)
            assertNull(fixture.data.questions.get(ids.single()))
        }

    @Test
    fun manualChangeStaysManualAfterReopeningAndAutomaticReturns() =
        runBlocking {
            val (_, ids) = fixture.addPhoto(AUTO)
            val id = ids.single()
            val automatic = checkNotNull(gateway.load(id)).automaticSettings
            gateway.apply(id, EditSettings(useOriginal = true))
            gateway.apply(id, EditSettings(shadow = 10))

            val reopened = fixture.newGateway()
            val source = checkNotNull(reopened.load(id))
            assertFalse(source.aiAdjusted)
            assertEquals(automatic, source.automaticSettings)

            reopened.apply(id, source.automaticSettings)

            assertEquals(AUTO, fixture.question(id).recipe)
            assertTrue(checkNotNull(fixture.newGateway().load(id)).aiAdjusted)
        }

    @Test
    fun redrawnFrameKeepsTheAutomaticSettings() =
        runBlocking {
            val (photoId, ids) = fixture.addPhoto(AUTO)
            checkNotNull(gateway.loadPhoto(photoId))

            gateway.split(photoId, listOf(CropFrame(ids.single(), NEW_BOX)))

            val source = checkNotNull(fixture.newGateway().load(ids.single()))
            assertFalse(source.aiAdjusted)
            assertEquals(settingsOf(AUTO), source.automaticSettings)
        }

    @Test
    fun recordsOfDeletedQuestionsAreRemovedOnWrite() =
        runBlocking {
            val (_, ids) = fixture.addPhoto(AUTO, AUTO)
            gateway.apply(ids[0], EditSettings(shadow = 10))
            fixture.data.questions.delete(listOf(ids[0]))

            gateway.apply(ids[1], EditSettings(shadow = 10))

            assertEquals(setOf(ids[1]), fixture.preferences.all.keys)
        }

    @Test
    fun brokenRecordIsDroppedAndIgnored() =
        runBlocking {
            val (_, ids) = fixture.addPhoto(AUTO)
            fixture.preferences
                .edit()
                .putString(ids.single(), "{bozuk")
                .commit()

            val source = checkNotNull(gateway.load(ids.single()))

            assertEquals(settingsOf(AUTO), source.automaticSettings)
            assertFalse(ids.single() in fixture.preferences.all)
        }

    @Test
    fun originalCutEqualsRotatingFirstForEveryQuarterTurn() {
        OpenCV.loadLocally()
        val source = Mat(31, 47, CvType.CV_8UC3)
        source.put(0, 0, ByteArray(31 * 47 * 3) { (it % 251).toByte() })
        val area = NormRect(0.11, 0.2, 0.73, 0.95)
        for (turns in 0..3) {
            val recipe = EditRecipe(quarterTurns = turns, crop = area).asOriginal()
            val upright = rotateQuarter(source, turns)
            val expected = upright.submat(pixelRect(area, upright.cols(), upright.rows())).clone()

            val actual = fixture.engine.render(PhotoInput(source, null), recipe, 300).image

            assertEquals("dönüş $turns", expected.size(), actual.size())
            assertArrayEquals("dönüş $turns", expected.bytes(), actual.bytes())
            listOf(upright, expected, actual).forEach(Mat::release)
        }
        source.release()
    }
}
