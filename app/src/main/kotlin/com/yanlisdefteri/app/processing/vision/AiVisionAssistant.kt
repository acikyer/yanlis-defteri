package com.yanlisdefteri.app.processing.vision

import com.yanlisdefteri.app.processing.VisionAssistant
import com.yanlisdefteri.app.processing.VisionOutcome
import com.yanlisdefteri.core.ai.AiError
import com.yanlisdefteri.core.ai.AiResult
import com.yanlisdefteri.core.ai.AiSettings
import com.yanlisdefteri.core.ai.AiTimeouts
import com.yanlisdefteri.core.ai.CorrectionCheck
import com.yanlisdefteri.core.ai.PhotoAnalysis
import com.yanlisdefteri.core.ai.VisionAi
import com.yanlisdefteri.core.curriculum.Curriculum
import com.yanlisdefteri.data.settings.SettingsRepository
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

private data class ClientKey(
    val baseUrl: String,
    val apiKey: String,
    val model: String,
    val curriculum: Curriculum,
) {
    // Adres ve anahtar günlüğe düşmesin.
    override fun toString(): String = "ClientKey(gizli)"
}

class AiVisionAssistant(
    private val settings: SettingsRepository,
    private val curriculum: suspend () -> Curriculum,
    private val allowInsecureLocalhost: Boolean,
    private val timeouts: AiTimeouts = AiTimeouts(),
) : VisionAssistant {
    private val lock = Mutex()
    private var client: Pair<ClientKey, VisionAi>? = null

    override suspend fun analyze(jpeg: ByteArray): VisionOutcome<PhotoAnalysis> =
        client()?.analyze(jpeg)?.toOutcome() ?: VisionOutcome.NotConfigured

    override suspend fun check(jpeg: ByteArray): VisionOutcome<CorrectionCheck> =
        client()?.check(jpeg)?.toOutcome() ?: VisionOutcome.NotConfigured

    private suspend fun client(): VisionAi? {
        val current: AiSettings = settings.aiSettings() ?: return null
        return lock.withLock {
            val key = ClientKey(current.baseUrl, current.apiKey, current.model, curriculum())
            client?.takeIf { it.first == key }?.second
                ?: VisionAi(current, key.curriculum, allowInsecureLocalhost, timeouts).also { client = key to it }
        }
    }
}

private fun <T> AiResult<T>.toOutcome(): VisionOutcome<T> =
    when (this) {
        is AiResult.Success -> VisionOutcome.Success(value)
        is AiResult.Failure -> error.toOutcome()
    }

internal fun AiError.toOutcome(): VisionOutcome<Nothing> =
    when (this) {
        AiError.NoNetwork -> VisionOutcome.Offline
        AiError.Timeout, AiError.RateLimited, is AiError.Server -> VisionOutcome.Temporary
        AiError.BadResponse -> VisionOutcome.Unreadable
        AiError.InsecureConnection, AiError.InvalidSettings, AiError.Unauthorized -> VisionOutcome.Rejected
        AiError.NotFound, AiError.NoVision -> VisionOutcome.Rejected
        is AiError.Rejected -> VisionOutcome.Refused
    }
