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
    /** Yalnız hata ayıklama sürümünde: telefonun kendisindeki sunucuya düz HTTP. */
    val localHttpAllowed: Boolean = false,
) {
    val keyMasked: Boolean get() = apiKey == null && hasSavedKey

    val keyText: String get() = apiKey ?: if (hasSavedKey) KEY_MASK else ""

    val urlInvalid: Boolean get() = apiUrl.isNotBlank() && !isAllowedAddress(apiUrl.trim(), localHttpAllowed)

    val canTest: Boolean
        get() = loaded && apiUrl.isNotBlank() && !urlInvalid && check != ConnectionCheck.Running

    override fun toString(): String = "ConnectionUiState(loaded=$loaded, check=$check, storageError=$storageError)"
}

private val localHosts = setOf("localhost", "127.0.0.1")

private fun isAllowedAddress(
    address: String,
    localHttpAllowed: Boolean,
): Boolean = isHttpsAddress(address) || (localHttpAllowed && isLocalHttpAddress(address))

internal fun isHttpsAddress(address: String): Boolean = hasSchemeAndHost(address, "https") { !it.isNullOrEmpty() }

private fun isLocalHttpAddress(address: String): Boolean = hasSchemeAndHost(address, "http") { it in localHosts }

private fun hasSchemeAndHost(
    address: String,
    scheme: String,
    hostAllowed: (String?) -> Boolean,
): Boolean =
    try {
        val uri = URI(address)
        uri.scheme.equals(scheme, ignoreCase = true) && hostAllowed(uri.host)
    } catch (expected: URISyntaxException) {
        false
    }
