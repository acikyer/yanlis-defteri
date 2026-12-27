package com.yanlisdefteri.app.ui.edit

import com.yanlisdefteri.core.edit.ColorMode
import com.yanlisdefteri.core.edit.EditRecipe
import com.yanlisdefteri.core.edit.NormRect
import com.yanlisdefteri.data.files.StoreFolder
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

private val TOP = NormRect(0.05, 0.08, 0.95, 0.30)
private val BOTTOM = NormRect(0.05, 0.55, 0.95, 0.77)
private val AI = EditRecipe(crop = TOP, shadow = 60, contrast = 30, sharpness = 40, color = ColorMode.GRAY)

@RunWith(RobolectricTestRunner::class)
class DataEditGatewayTest {
    private val fixture = GatewayFixture()
    private val gateway = fixture.gateway

    @Test
    fun loadMapsRecipeToSettings() =
        runBlocking {
            val (photoId, ids) = fixture.addPhoto(AI.copy(fineRotation = 2.5, erasePen = false))

            val source = checkNotNull(gateway.load(ids.single()))

            val expected = EditSettings(tiltDegrees = 2.5f, shadow = 60, sharpness = 40)
            assertEquals(photoId, source.photoId)
            assertEquals(expected, source.settings)
            assertEquals(expected, source.automaticSettings)
            assertTrue(source.aiAdjusted)
            assertNull(gateway.load("yok"))
        }

    @Test
    fun manualOrOriginalRecipeFallsBackToStandardAutomatic() =
        runBlocking {
            val original = AI.copy(quarterTurns = 1).asOriginal()
            val (_, ids) = fixture.addPhoto(original, AI.copy(cropExact = true))

            val first = checkNotNull(gateway.load(ids[0]))
            val second = checkNotNull(gateway.load(ids[1]))

            assertEquals(EditSettings(useOriginal = true, quarterTurns = 1), first.settings)
            assertEquals(EditSettings(quarterTurns = 1, shadow = 70, sharpness = 50, erasePen = true), first.automaticSettings)
            assertFalse(second.aiAdjusted)
            assertEquals(70, second.automaticSettings.shadow)
        }

    @Test
    fun previewUsesRecordedDpiAndReusesTheSmallPhoto() =
        runBlocking {
            val (_, ids) = fixture.addPhoto(AI)
            val settings = checkNotNull(gateway.load(ids.single())).settings

            val first = gateway.preview(ids.single(), settings)
            val second = gateway.preview(ids.single(), settings.copy(shadow = 10, tiltDegrees = 5f))

            assertEquals(320, first.dpi)
            assertTrue(first.before === second.before)
            assertTrue(first.after.width > 0 && first.after.height < PHOTO_HEIGHT)
            assertEquals(1, fixture.smallOpens)
            gateway.close()
            assertTrue(fixture.opened.all { it.empty() })
        }

    @Test
    fun applyWritesOnceAndKeepsHiddenValues() =
        runBlocking {
            val (_, ids) = fixture.addPhoto(AI)
            val before = fixture.question(ids.single())
            val settings = checkNotNull(gateway.load(before.id)).settings.copy(shadow = 90)

            gateway.apply(before.id, settings)
            gateway.apply(before.id, settings)

            val after = fixture.question(before.id)
            assertEquals(AI.copy(shadow = 90), after.recipe)
            assertEquals(1, fixture.written.size)
            assertEquals(before.tagState, after.tagState)
            assertTrue(fixture.exists(after.imageFile))
            assertFalse(fixture.exists(before.imageFile))
            assertTrue(fixture.opened.all { it.empty() })
        }

    @Test
    fun originalCutsTheUprightCropWithoutCleaning() =
        runBlocking {
            val (_, ids) = fixture.addPhoto(AI)
            val id = ids.single()
            val automatic = checkNotNull(gateway.load(id)).automaticSettings

            gateway.apply(id, EditSettings(useOriginal = true))

            val saved = fixture.question(id)
            assertEquals(AI.asOriginal(), saved.recipe)
            assertEquals((0.90 * PHOTO_WIDTH).toInt(), saved.widthPx)
            assertEquals(320, saved.sourceDpi)
            assertEquals(25.8, saved.textHeightPx, 0.2)

            gateway.apply(id, automatic)
            val restored = fixture.question(id).recipe
            assertEquals("oturumdaki kontrast ve renk geri gelir", AI, restored)
        }

    @Test
    fun turningRotatesCropWithTheImage() =
        runBlocking {
            val (_, ids) = fixture.addPhoto(AI)

            gateway.apply(ids.single(), EditSettings(quarterTurns = 1, shadow = 60, sharpness = 40))

            val crop = checkNotNull(fixture.question(ids.single()).recipe.crop)
            assertTrue(crop.sameAs(NormRect(0.70, 0.05, 0.92, 0.95)))
        }

    @Test
    fun failedOrDeletedApplyLeavesNoFiles() =
        runBlocking {
            val (_, ids) = fixture.addPhoto(AI, AI.copy(crop = BOTTOM))
            val settings = EditSettings(shadow = 5)
            fixture.failWrite = 1
            assertThrows(IllegalStateException::class.java) { runBlocking { gateway.apply(ids[0], settings) } }
            fixture.failWrite = 0
            fixture.deleteBeforeReplace = ids[0]
            assertThrows(IllegalStateException::class.java) { runBlocking { gateway.apply(ids[0], settings) } }

            val written = fixture.written.single()
            assertFalse(fixture.exists(written.imageFile))
            assertFalse(fixture.exists(written.thumbFile))
            assertTrue(fixture.opened.all { it.empty() })
        }

    @Test
    fun photoFramesShareTheFirstDirection() =
        runBlocking {
            val turned = AI.copy(quarterTurns = 1, crop = NormRect(0.23, 0.05, 0.45, 0.95))
            val (photoId, ids) = fixture.addPhoto(AI, turned)

            val source = checkNotNull(gateway.loadPhoto(photoId))

            assertEquals(ids, source.frames.map { it.questionId })
            assertEquals(PHOTO_WIDTH, source.photo.width)
            assertTrue(
                source.frames[0]
                    .box
                    .toNormRect()
                    .sameAs(TOP),
            )
            assertTrue(
                source.frames[1]
                    .box
                    .toNormRect()
                    .sameAs(BOTTOM),
            )
            assertNull(gateway.loadPhoto("yok"))
        }

    @Test
    fun photoWithoutQuestionsIsReprocessed() =
        runBlocking {
            val (photoId, _) = fixture.addPhoto()
            val source = checkNotNull(gateway.loadPhoto(photoId))
            assertNotNull(source.photo)
            assertTrue(source.frames.all { it.questionId == null })
            val frames = listOf(CropFrame(null, TOP.toCropBox()))

            fixture.reprocessAnswer = false
            assertThrows(IllegalStateException::class.java) { runBlocking { gateway.split(photoId, frames) } }
            fixture.reprocessAnswer = true
            gateway.split(photoId, frames)

            assertTrue(
                fixture.reprocessed
                    .last()
                    .single()
                    .sameAs(TOP),
            )
            assertTrue(fixture.added.isEmpty())
        }

    @Test
    fun splitRedrawsChangedAddsNewAndDeletesMissing() =
        runBlocking {
            val third = AI.copy(crop = NormRect(0.1, 0.8, 0.9, 0.95))
            val (photoId, ids) = fixture.addPhoto(AI, AI.copy(crop = BOTTOM), third)
            val untouched = fixture.question(ids[1])
            val source = checkNotNull(gateway.loadPhoto(photoId))
            val wider = CropBox(0.02f, 0.05f, 0.98f, 0.40f)
            val new = CropBox(0.1f, 0.4f, 0.9f, 0.5f)

            gateway.split(photoId, listOf(CropFrame(ids[0], wider), source.frames[1], CropFrame(null, new)))

            val redrawn = fixture.question(ids[0]).recipe
            assertEquals(AI.copy(crop = wider.toNormRect(), cropExact = true), redrawn)
            assertEquals(untouched, fixture.question(ids[1]))
            assertEquals(listOf(listOf(new.toNormRect())), fixture.added)
            assertNull(fixture.data.questions.get(ids[2]))
            assertEquals(1, fixture.written.size)
        }

    @Test
    fun retryAfterFailureNeitherAddsTwiceNorLosesQuestions() =
        runBlocking {
            val (photoId, ids) = fixture.addPhoto(AI)
            checkNotNull(gateway.loadPhoto(photoId))
            val new = CropFrame(null, BOTTOM.toCropBox())

            fixture.failAddRegions = true
            assertThrows(IllegalStateException::class.java) { runBlocking { gateway.split(photoId, listOf(new)) } }
            assertNotNull(fixture.data.questions.get(ids.single()))

            fixture.failAddRegions = false
            fixture.data.files.write(StoreFolder.QUESTIONS, "png") { it.write(1) }
            gateway.split(photoId, listOf(new))
            gateway.split(photoId, listOf(new))

            assertEquals(1, fixture.added.size)
            assertNull(fixture.data.questions.get(ids.single()))
        }
}
