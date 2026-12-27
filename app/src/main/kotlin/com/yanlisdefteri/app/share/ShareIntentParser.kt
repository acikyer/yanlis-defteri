package com.yanlisdefteri.app.share

import android.content.ContentResolver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.util.Log
import androidx.core.content.IntentCompat
import kotlinx.coroutines.CancellationException

private const val APP_REFERRER_SCHEME = "android-app"
private const val PDF_TYPE = "application/pdf"
private const val IMAGE_PREFIX = "image/"

/** Başka uygulamadan gelen intent güvenilmez girdidir; yalnız yabancı content:// adresleri geçer. */
class ShareIntentParser(
    private val ownPackage: String,
    private val appLabel: (String) -> String?,
) {
    fun isShare(intent: Intent): Boolean = intent.action == Intent.ACTION_SEND || intent.action == Intent.ACTION_SEND_MULTIPLE

    fun parse(
        intent: Intent,
        referrer: Uri?,
    ): SharedContent? {
        if (!isShare(intent)) return null
        val type = intent.type.orEmpty()
        val uris = sharedUris(intent).filter(::isAllowed).distinct()
        return when {
            uris.isEmpty() -> null
            type == PDF_TYPE && intent.action == Intent.ACTION_SEND -> SharedContent.Pdf(uris.first())
            type.startsWith(IMAGE_PREFIX) -> SharedContent.Images(uris, sourceName(referrer))
            else -> null
        }
    }

    private fun sharedUris(intent: Intent): List<Uri> {
        val extras: List<Any?> =
            if (intent.action == Intent.ACTION_SEND_MULTIPLE) {
                IntentCompat.getParcelableArrayListExtra(intent, Intent.EXTRA_STREAM, Uri::class.java).orEmpty()
            } else {
                listOf(IntentCompat.getParcelableExtra(intent, Intent.EXTRA_STREAM, Uri::class.java))
            }
        return extras.filterIsInstance<Uri>().ifEmpty { clipUris(intent) }
    }

    private fun clipUris(intent: Intent): List<Uri> {
        val clip = intent.clipData ?: return emptyList()
        return (0 until clip.itemCount).mapNotNull { clip.getItemAt(it).uri }
    }

    private fun isAllowed(uri: Uri): Boolean {
        if (uri.scheme != ContentResolver.SCHEME_CONTENT) return false
        // "10@yetkili" biçimindeki kullanıcı öneki ContentResolver tarafından atılır.
        val authority = uri.authority.orEmpty().substringAfterLast('@')
        return authority.isNotEmpty() && authority != ownPackage && !authority.startsWith("$ownPackage.")
    }

    private fun sourceName(referrer: Uri?): String? {
        val source = referrer?.takeIf { it.scheme == APP_REFERRER_SCHEME }?.host
        val foreign = source?.takeIf { it.isNotEmpty() && it != ownPackage }
        return foreign?.let(::labelOrNull)?.takeIf { it.isNotBlank() }
    }

    // Ad yalnız alt başlıktır; paket sorgusu patlarsa genel metin yazılır.
    @Suppress("TooGenericExceptionCaught") // Paket yöneticisi çağrısı her türden çalışma zamanı hatası verebilir.
    private fun labelOrNull(source: String): String? =
        try {
            appLabel(source)
        } catch (e: CancellationException) {
            throw e
        } catch (e: RuntimeException) {
            Log.w("ShareIntentParser", "Paylaşan uygulamanın adı okunamadı", e)
            null
        }

    companion object {
        fun from(context: Context): ShareIntentParser {
            val manager = context.packageManager
            return ShareIntentParser(context.packageName) { source ->
                try {
                    manager.getApplicationLabel(manager.getApplicationInfo(source, 0)).toString()
                } catch (_: PackageManager.NameNotFoundException) {
                    // Paket görünür değilse alt başlık genel metne düşer.
                    null
                }
            }
        }
    }
}
