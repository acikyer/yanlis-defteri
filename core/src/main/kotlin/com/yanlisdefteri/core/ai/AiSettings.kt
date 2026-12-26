package com.yanlisdefteri.core.ai

import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

/** Adres, anahtar ve model hiçbir günlük ya da hata metnine girmesin diye [toString] gizlidir. */
class AiSettings(
    val baseUrl: String,
    val apiKey: String,
    val model: String,
) {
    override fun toString(): String = "AiSettings(gizli)"
}

internal object AiEndpoint {
    private const val SUFFIX = "chat/completions"
    private val versionSegment = Regex("v\\d.*")
    private val localHosts = setOf("localhost", "127.0.0.1", "::1")

    /** Kök adres, "/v1" ve tam yol biçimlerinin hepsini tek uç noktaya çevirir. */
    fun resolve(
        baseUrl: String,
        allowInsecureLocalhost: Boolean,
    ): HttpUrl? {
        val trimmed = baseUrl.trim()
        val full = if ("://" in trimmed) trimmed else "https://$trimmed"
        return full
            .toHttpUrlOrNull()
            ?.takeIf { trimmed.isNotEmpty() && isAllowed(it, allowInsecureLocalhost) }
            ?.let(::completionsUrl)
    }

    private fun isAllowed(
        url: HttpUrl,
        allowInsecureLocalhost: Boolean,
    ): Boolean {
        val secure = url.isHttps || (allowInsecureLocalhost && url.host in localHosts)
        return secure && url.username.isEmpty() && url.password.isEmpty()
    }

    private fun completionsUrl(url: HttpUrl): HttpUrl {
        var path = url.pathSegments.filter { it.isNotEmpty() }.joinToString("/")
        path = path.removeSuffix(SUFFIX).trimEnd('/')
        if (path.split('/').none(versionSegment::matches)) path = if (path.isEmpty()) "v1" else "$path/v1"
        return url
            .newBuilder()
            .encodedPath("/")
            .addPathSegments("$path/$SUFFIX")
            .query(null)
            .fragment(null)
            .build()
    }
}
