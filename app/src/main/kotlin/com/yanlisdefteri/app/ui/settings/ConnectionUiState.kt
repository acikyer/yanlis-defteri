package com.yanlisdefteri.app.ui.settings

import com.yanlisdefteri.core.ai.AiError
import java.net.URI
import java.net.URISyntaxException

sealed interface ConnectionCheck {
    data object Idle : ConnectionCheck

    data object Running : ConnectionCheck

    data object Success : ConnectionCheck

    data class Failed(
        val error: AiError,
    ) : ConnectionCheck
}

/** Kayıtlı anahtarın yerinde görünen noktalar; gerçek anahtar ekrana hiç yüklenmez. */
internal const val KEY_MASK = "••••••••••••••••"

enum class StorageError { LOAD, SAVE }

data class ConnectionUiState(
    val apiUrl: String = "",
    /** Kullanıcının bu oturumda yazdığı anahtar; null ise alana dokunulmadı. */
    val apiKey: String? = null,
    val model: String = "",
    val loaded: Boolean = false,
    val check: ConnectionCheck = ConnectionCheck.Idle,
    val storageError: StorageError? = null,
    val hasSavedKey: Boolean = false,
) {
    val keyMasked: Boolean get() = apiKey == null && hasSavedKey

    val keyText: String get() = apiKey ?: if (hasSavedKey) KEY_MASK else ""

    val urlInvalid: Boolean get() = apiUrl.isNotBlank() && !isHttpsAddress(apiUrl.trim())

    val canTest: Boolean
        get() = loaded && apiUrl.isNotBlank() && !urlInvalid && check != ConnectionCheck.Running

    override fun toString(): String = "ConnectionUiState(loaded=$loaded, check=$check, storageError=$storageError)"
}

internal fun isHttpsAddress(address: String): Boolean =
    try {
        val uri = URI(address)
        uri.scheme.equals("https", ignoreCase = true) && !uri.host.isNullOrEmpty()
    } catch (expected: URISyntaxException) {
        false
    }
