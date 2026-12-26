package com.yanlisdefteri.app.share

import android.content.Intent
import android.net.Uri
import android.util.Log
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

private const val EXTRA_HANDLED = "com.yanlisdefteri.app.SHARE_HANDLED"

enum class ShareResult { ACCEPTED, UNREADABLE, IGNORED }

/** Paylaşılan içeriği ilgili ekran açılıp alana kadar tutar. */
class SharedInbox(
    private val parser: ShareIntentParser,
) {
    private val pending = MutableStateFlow<SharedContent?>(null)
    val content: StateFlow<SharedContent?> = pending.asStateFlow()

    @Suppress("TooGenericExceptionCaught") // API 33 altında bozuk extra düz RuntimeException atar.
    fun accept(
        intent: Intent,
        referrer: Uri?,
    ): ShareResult =
        try {
            if (isNewShare(intent)) take(intent, referrer) else ShareResult.IGNORED
        } catch (e: CancellationException) {
            throw e
        } catch (e: RuntimeException) {
            Log.w("SharedInbox", "Paylaşım okunamadı: ${e.javaClass.simpleName}")
            ShareResult.UNREADABLE
        }

    /** Yalnız verilen içerik hâlâ bekliyorsa siler; arada gelen yeni paylaşım kaybolmaz. */
    fun consume(content: SharedContent) {
        pending.compareAndSet(content, null)
    }

    private fun isNewShare(intent: Intent): Boolean =
        parser.isShare(intent) &&
            // Son uygulamalardan açılınca eski paylaşım yeniden teslim edilir.
            intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY == 0 &&
            !intent.getBooleanExtra(EXTRA_HANDLED, false)

    private fun take(
        intent: Intent,
        referrer: Uri?,
    ): ShareResult {
        val parsed = parser.parse(intent, referrer)
        intent.putExtra(EXTRA_HANDLED, true)
        if (parsed == null) return ShareResult.UNREADABLE
        pending.value = parsed
        return ShareResult.ACCEPTED
    }
}
