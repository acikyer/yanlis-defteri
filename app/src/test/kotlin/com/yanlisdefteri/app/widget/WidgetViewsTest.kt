package com.yanlisdefteri.app.widget

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Rect
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.TextView
import androidx.core.graphics.createBitmap
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.MainActivity
import com.yanlisdefteri.app.R
import com.yanlisdefteri.app.review.asksForReview
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import java.io.File

@RunWith(AndroidJUnit4::class)
class WidgetViewsTest {
    private val backdrop = Color.rgb(0x1C, 0x2A, 0x86)
    private val context = ApplicationProvider.getApplicationContext<Context>()

    private val states =
        listOf(
            WidgetState.Pending(6, 10, 4),
            WidgetState.NothingDue,
            WidgetState.GoalDone(10),
            WidgetState.EmptyNotebook,
            WidgetState.Unavailable,
        )

    private fun inflate(
        state: WidgetState,
        size: WidgetSize = WidgetSize.TALL,
    ): View {
        val activity = Robolectric.buildActivity(Activity::class.java).setup().get()
        return widgetViews(activity, state, size).apply(activity, FrameLayout(activity))
    }

    private fun View.text(id: Int) = findViewById<TextView>(id).text.toString()

    private fun View.layoutDp(
        width: Int,
        height: Int,
    ) {
        val density = resources.displayMetrics.density
        measure(
            View.MeasureSpec.makeMeasureSpec((width * density).toInt(), View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec((height * density).toInt(), View.MeasureSpec.EXACTLY),
        )
        layout(0, 0, measuredWidth, measuredHeight)
    }

    private fun capture(
        name: String,
        width: Int,
        size: WidgetSize,
        height: Int = 100,
    ): Bitmap {
        // Ekrana bağlı görünüm yeniden yerleşir; her biri çizilmeden hemen önce ölçülür.
        val views = states.map { inflate(it, size) }.onEach { it.layoutDp(width, height) }
        val gap = 20
        val sheet = createBitmap(views[0].width + 2 * gap, views.size * (views[0].height + gap) + gap)
        val canvas = Canvas(sheet)
        canvas.drawColor(backdrop)
        canvas.translate(gap.toFloat(), gap.toFloat())
        for (view in views) {
            if (size != WidgetSize.COMPACT) assertTextsFit(view)
            view.draw(canvas)
            // Her widget zeminin üstüne gerçekten bir şey çizmiş olmalı.
            assertNotEquals(backdrop, sheet.getPixel(gap + view.width / 2, gap + views.indexOf(view) * (view.height + gap) + 1))
            canvas.translate(0f, (view.height + gap).toFloat())
        }
        val directory = File("build/screenshots").apply { mkdirs() }
        File(directory, "$name.png").outputStream().use { sheet.compress(Bitmap.CompressFormat.PNG, 100, it) }
        return sheet
    }

    private fun setNight(night: Boolean) = RuntimeEnvironment.setQualifiers(if (night) "+night" else "+notnight")

    @Test
    fun screenshotsInBothThemesAndSizes() {
        val sheets =
            listOf("light", "dark").map { theme ->
                setNight(theme == "dark")
                capture("widget-compact-$theme", 140, WidgetSize.COMPACT)
                capture("widget-low-$theme", wideMinWidthDp(context), WidgetSize.LOW, 64)
                capture("widget-narrow-wide-$theme", wideMinWidthDp(context), WidgetSize.TALL)
                capture("widget-wide-$theme", 360, WidgetSize.TALL)
            }

        assertFalse("açık ve koyu aynı çizildi", sheets[0].sameAs(sheets[1]))
    }

    @Test
    fun screenshotWithLargeFont() {
        RuntimeEnvironment.setFontScale(2f)

        capture("widget-large-font", wideMinWidthDp(context), WidgetSize.TALL, tallMinHeightDp(context))
        capture("widget-large-font-low", wideMinWidthDp(context), WidgetSize.LOW, 64)
    }

    @Test
    fun pendingShowsTheRingedCountAndProgress() {
        val view = inflate(WidgetState.Pending(6, 10, 4))

        assertEquals("6", view.text(R.id.widget_number))
        assertEquals("Bugünkü tekrar", view.text(R.id.widget_title))
        assertEquals("10 sorudan 4’ü bitti", view.text(R.id.widget_message))
        assertEquals(View.VISIBLE, view.findViewById<View>(R.id.widget_ring).visibility)
        assertEquals(
            "6. Bugünkü tekrar. 10 sorudan 4’ü bitti",
            view.findViewById<View>(R.id.widget_review_area).contentDescription,
        )
        assertEquals("Soru çek", view.findViewById<View>(R.id.widget_camera).contentDescription)
    }

    @Test
    fun otherStatesHaveNoRing() {
        val expected =
            listOf(
                Triple("0", "Bugünkü tekrar", "Bugün tekrar yok"),
                Triple("✓", "Bugünkü tekrar", "Hedef bitti: 10 soru"),
                Triple("0", "Defterin boş", "İlk yanlışını çek"),
                Triple("–", "Yanlış defteri", "Görmek için dokun"),
            )

        states.drop(1).zip(expected).forEach { (state, texts) ->
            val view = inflate(state)
            assertEquals(View.INVISIBLE, view.findViewById<View>(R.id.widget_ring).visibility)
            assertEquals(
                texts,
                Triple(view.text(R.id.widget_number), view.text(R.id.widget_title), view.text(R.id.widget_message)),
            )
        }
    }

    @Test
    fun hugeCountIsCappedAndCompactHidesTheTexts() {
        val view = inflate(WidgetState.Pending(5_000, 10, 4), WidgetSize.COMPACT)

        assertEquals("999+", view.text(R.id.widget_number))
        assertNull(view.findViewById<View>(R.id.widget_title))
        assertTrue(view.findViewById<View>(R.id.widget_review_area).contentDescription.contains("10 sorudan 4’ü bitti"))
    }

    @Test
    fun touchTargetsAreLargeEnough() {
        val density = context.resources.displayMetrics.density
        for (compact in listOf(true, false)) {
            val size = if (compact) WidgetSize.COMPACT else WidgetSize.LOW
            val view = inflate(states.first(), size).apply { layoutDp(if (compact) 130 else 360, 64) }
            for (id in listOf(R.id.widget_review_area, R.id.widget_camera)) {
                val target = view.findViewById<View>(id)
                assertTrue(target.width >= 48 * density && target.height >= 48 * density)
            }
        }
    }

    private fun assertTextsFit(root: View) {
        val bounds = Rect(0, 0, root.width, root.height)
        listOf(R.id.widget_title, R.id.widget_message).forEach { id ->
            val text = root.findViewById<TextView>(id)
            val lines = minOf(text.layout.lineCount, text.maxLines)
            val needed = text.layout.getLineBottom(lines - 1) + text.compoundPaddingTop + text.compoundPaddingBottom
            assertTrue("yazı kesiliyor: ${text.text} $needed > ${text.height}", needed <= text.height)
            val place = Rect(0, 0, text.width, text.height)
            (root as ViewGroup).offsetDescendantRectToMyCoords(text, place)
            assertTrue("yazı dışarı taşıyor: ${text.text}", bounds.contains(place))
        }
    }

    @Test
    fun textsFitAtEveryHeightAlsoWithLargeFont() {
        for (fontScale in listOf(1f, 2f)) {
            RuntimeEnvironment.setFontScale(fontScale)
            val heights = listOf(64 to WidgetSize.LOW, tallMinHeightDp(context) to WidgetSize.TALL)
            for ((height, size) in heights) {
                for (state in states) {
                    assertTextsFit(inflate(state, size).apply { layoutDp(wideMinWidthDp(context), height) })
                }
            }
        }
    }

    @Test
    fun eachButtonOpensItsOwnDestination() {
        val activity = Robolectric.buildActivity(Activity::class.java).setup().get()
        val view = widgetViews(activity, states.first(), WidgetSize.LOW).apply(activity, FrameLayout(activity))
        activity.setContentView(view)
        val application = shadowOf(RuntimeEnvironment.getApplication())

        val opened =
            listOf(R.id.widget_review_area, R.id.widget_camera).map { id ->
                view.findViewById<View>(id).performClick()
                shadowOf(android.os.Looper.getMainLooper()).idle()
                application.nextStartedActivity
            }

        val (review, camera) = opened
        assertTrue(review.asksForReview())
        assertFalse(review.asksForCamera())
        assertTrue(camera.asksForCamera())
        assertFalse(camera.asksForReview())
        assertTrue(opened.all { it.component?.className == MainActivity::class.java.name })
    }

    @Test
    fun pendingIntentsAreImmutableAndDistinct() {
        val pending = WidgetDestination.entries.map { shadowOf(widgetPendingIntent(context, it)) }

        assertTrue(pending.all { it.flags and android.app.PendingIntent.FLAG_IMMUTABLE != 0 })
        assertNotEquals(pending[0].requestCode, pending[1].requestCode)
    }

    @Test
    fun openingFromTheWidgetKeepsTheRunningActivity() {
        val wanted = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP

        for (destination in WidgetDestination.entries) {
            val intent = shadowOf(widgetPendingIntent(context, destination)).savedIntent
            assertEquals(wanted, intent.flags and wanted)
        }
    }

    @Test
    fun ordinaryAndRecentsLaunchesDoNotAskForTheCamera() {
        val tap = Intent(WidgetDestination.CAMERA.action)

        assertFalse(Intent(Intent.ACTION_MAIN).asksForCamera())
        assertFalse(tap.addFlags(Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY).asksForCamera())
    }

    @Test
    fun nightColorsDiffer() {
        setNight(false)
        val light = context.getColor(R.color.widget_background)
        setNight(true)

        assertNotEquals(light, context.getColor(R.color.widget_background))
        assertEquals(Configuration.UI_MODE_NIGHT_YES, context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK)
    }
}
