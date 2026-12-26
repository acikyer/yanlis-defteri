package com.yanlisdefteri.app.widget

import android.content.Context
import android.util.TypedValue
import android.view.View
import android.widget.RemoteViews
import com.yanlisdefteri.app.R

private const val MAX_SHOWN = 999

// Widget yüksekliği sabit olduğundan yazı büyütme burada sınırlanır.
private const val MAX_FONT_SCALE = 1.3f
private const val TITLE_SIZE = 16f
private const val MESSAGE_SIZE = 14f

// Halka, boşluklar ve kamera düğmesinin kapladığı yer ile başlığın normal genişliği.
private const val FIXED_WIDTH_DP = 156f
private const val TEXT_WIDTH_DP = 126f

private fun fontScale(context: Context): Float =
    context.resources.configuration.fontScale
        .coerceAtMost(MAX_FONT_SCALE)

// Üst ve alt boşluk ile iki satırlık mesajın yüksekliği.
private const val FIXED_HEIGHT_DP = 8f
private const val TWO_LINE_TEXT_HEIGHT_DP = 58f

enum class WidgetSize {
    /** Dar: yazılar yok. */
    COMPACT,

    /** Alçak: mesaj tek satır. */
    LOW,
    TALL,
}

/** Bu yüksekliğin altında mesaj tek satıra iner. */
internal fun tallMinHeightDp(context: Context): Int = (FIXED_HEIGHT_DP + TWO_LINE_TEXT_HEIGHT_DP * fontScale(context)).toInt()

/** Bu genişliğin altında yazılara yer kalmaz. */
internal fun wideMinWidthDp(context: Context): Int = (FIXED_WIDTH_DP + TEXT_WIDTH_DP * fontScale(context)).toInt()

private data class WidgetTexts(
    val number: String,
    val ringed: Boolean,
    val title: String,
    val message: String,
)

private fun texts(
    context: Context,
    state: WidgetState,
): WidgetTexts {
    val today = context.getString(R.string.widget_title)
    return when (state) {
        is WidgetState.Pending -> {
            WidgetTexts(
                number = if (state.due > MAX_SHOWN) "$MAX_SHOWN+" else state.due.toString(),
                ringed = true,
                title = today,
                message = context.getString(R.string.widget_progress, state.goal, withPossessiveSuffix(state.done)),
            )
        }

        WidgetState.NothingDue -> {
            WidgetTexts("0", false, today, context.getString(R.string.widget_nothing_due))
        }

        is WidgetState.GoalDone -> {
            WidgetTexts("✓", false, today, context.getString(R.string.widget_goal_done, state.done))
        }

        WidgetState.EmptyNotebook -> {
            WidgetTexts(
                "0",
                false,
                context.getString(R.string.widget_empty_title),
                context.getString(R.string.widget_empty_message),
            )
        }

        WidgetState.Unavailable -> {
            WidgetTexts(
                context.getString(R.string.widget_unknown_count),
                false,
                context.getString(R.string.app_name),
                context.getString(R.string.widget_unavailable),
            )
        }
    }
}

/** Dar boyutta yazılar gizlenir, ekran okuyucu yine hepsini okur. */
fun widgetViews(
    context: Context,
    state: WidgetState,
    size: WidgetSize,
): RemoteViews {
    val texts = texts(context, state)
    val compact = size == WidgetSize.COMPACT
    val layout = if (compact) R.layout.widget_review_compact else R.layout.widget_review
    val views = RemoteViews(context.packageName, layout)
    views.setTextViewText(R.id.widget_number, texts.number)
    views.setViewVisibility(R.id.widget_ring, if (texts.ringed) View.VISIBLE else View.INVISIBLE)
    if (!compact) {
        views.setTextViewText(R.id.widget_title, texts.title)
        views.setTextViewText(R.id.widget_message, texts.message)
        views.setInt(R.id.widget_message, "setMaxLines", if (size == WidgetSize.TALL) 2 else 1)
        val scale = fontScale(context)
        views.setTextViewTextSize(R.id.widget_title, TypedValue.COMPLEX_UNIT_DIP, TITLE_SIZE * scale)
        views.setTextViewTextSize(R.id.widget_message, TypedValue.COMPLEX_UNIT_DIP, MESSAGE_SIZE * scale)
    }
    val count = if (texts.ringed) "${texts.number}. " else ""
    views.setContentDescription(R.id.widget_review_area, "$count${texts.title}. ${texts.message}")
    views.setOnClickPendingIntent(R.id.widget_review_area, widgetPendingIntent(context, WidgetDestination.REVIEW))
    views.setOnClickPendingIntent(R.id.widget_camera, widgetPendingIntent(context, WidgetDestination.CAMERA))
    return views
}
