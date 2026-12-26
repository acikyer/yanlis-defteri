package com.yanlisdefteri.app.widget

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.view.View
import android.widget.FrameLayout
import android.widget.TextView
import androidx.core.graphics.createBitmap
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.MainActivity
import com.yanlisdefteri.app.R
import org.junit.Assert.assertEquals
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
        compact: Boolean = false,
    ): View {
        val activity = Robolectric.buildActivity(Activity::class.java).setup().get()
        return widgetViews(activity, state, compact).apply(activity, FrameLayout(activity))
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
        compact: Boolean,
    ) {
        // Ekrana bağlı görünüm yeniden yerleşir; her biri çizilmeden hemen önce ölçülür.
        val views = states.map { inflate(it, compact) }.onEach { it.layoutDp(width, 100) }
        val gap = 20
        val sheet = createBitmap(views[0].width + 2 * gap, views.size * (views[0].height + gap) + gap)
        val canvas = Canvas(sheet)
        canvas.drawColor(Color.rgb(0x1C, 0x2A, 0x86))
        canvas.translate(gap.toFloat(), gap.toFloat())
        for (view in views) {
            view.draw(canvas)
            canvas.translate(0f, (view.height + gap).toFloat())
        }
        val directory = File("build/screenshots").apply { mkdirs() }
        File(directory, "$name.png").outputStream().use { sheet.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private fun setNight(night: Boolean) = RuntimeEnvironment.setQualifiers(if (night) "+night" else "+notnight")

    @Test
    fun screenshotsInBothThemesAndSizes() {
        for (theme in listOf("light", "dark")) {
            setNight(theme == "dark")
            capture("widget-wide-$theme", 360, compact = false)
            capture("widget-narrow-wide-$theme", wideMinWidthDp(context), compact = false)
            capture("widget-compact-$theme", 140, compact = true)
        }
    }

    @Test
    fun screenshotWithLargeFont() {
        RuntimeEnvironment.setFontScale(2f)

        capture("widget-large-font", wideMinWidthDp(context), compact = false)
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
        val view = inflate(WidgetState.Pending(5_000, 10, 4), compact = true)

        assertEquals("999+", view.text(R.id.widget_number))
        assertNull(view.findViewById<View>(R.id.widget_title))
        assertTrue(view.findViewById<View>(R.id.widget_review_area).contentDescription.contains("10 sorudan 4’ü bitti"))
    }

    @Test
    fun touchTargetsAreLargeEnough() {
        val density = context.resources.displayMetrics.density
        for (compact in listOf(true, false)) {
            val view = inflate(states.first(), compact).apply { layoutDp(if (compact) 130 else 360, 64) }
            for (id in listOf(R.id.widget_review_area, R.id.widget_camera)) {
                val target = view.findViewById<View>(id)
                assertTrue(target.width >= 48 * density && target.height >= 48 * density)
            }
        }
    }

    @Test
    fun eachButtonOpensItsOwnDestination() {
        val activity = Robolectric.buildActivity(Activity::class.java).setup().get()
        val view = widgetViews(activity, states.first(), false).apply(activity, FrameLayout(activity))
        activity.setContentView(view)
        val application = shadowOf(RuntimeEnvironment.getApplication())

        val opened =
            listOf(R.id.widget_review_area, R.id.widget_camera).map { id ->
                view.findViewById<View>(id).performClick()
                shadowOf(android.os.Looper.getMainLooper()).idle()
                application.nextStartedActivity
            }

        assertEquals(listOf(WidgetDestination.REVIEW, WidgetDestination.CAMERA), opened.map(::widgetDestination))
        assertTrue(opened.all { it.component?.className == MainActivity::class.java.name })
    }

    @Test
    fun pendingIntentsAreImmutableAndDistinct() {
        val pending = WidgetDestination.entries.map { shadowOf(widgetPendingIntent(context, it)) }

        assertTrue(pending.all { it.flags and android.app.PendingIntent.FLAG_IMMUTABLE != 0 })
        assertNotEquals(pending[0].requestCode, pending[1].requestCode)
    }

    @Test
    fun ordinaryLaunchesHaveNoDestination() {
        assertNull(widgetDestination(null))
        assertNull(widgetDestination(Intent(Intent.ACTION_MAIN)))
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
