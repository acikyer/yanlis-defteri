package com.yanlisdefteri.app.ui.settings

import com.yanlisdefteri.app.settings.ConnectionError
import com.yanlisdefteri.app.settings.ConnectionSettings
import java.net.URI
import java.net.URISyntaxException

sealed interface ConnectionCheck {
    data object Idle : ConnectionCheck

    data object Running : ConnectionCheck

    data object Success : ConnectionCheck

    data class Failed(
        val error: ConnectionError,
    ) : ConnectionCheck
}

enum class StorageError { LOAD, SAVE }

data class ConnectionUiState(
    val apiUrl: String = "",
    val apiKey: String = "",
    val model: String = "",
    val loaded: Boolean = false,
    val check: ConnectionCheck = ConnectionCheck.Idle,
    val storageError: StorageError? = null,
) {
    val urlInvalid: Boolean get() = apiUrl.isNotBlank() && !isHttpsAddress(apiUrl.trim())

    val canTest: Boolean
        get() = loaded && apiUrl.isNotBlank() && !urlInvalid && check != ConnectionCheck.Running

    fun settings() = ConnectionSettings(apiUrl.trim(), apiKey.trim(), model.trim())

    override fun toString(): String = "ConnectionUiState(loaded=$loaded, check=$check, storageError=$storageError)"
}

internal fun isHttpsAddress(address: String): Boolean =
    try {
        val uri = URI(address)
        uri.scheme.equals("https", ignoreCase = true) && !uri.host.isNullOrEmpty()
    } catch (expected: URISyntaxException) {
        false
    }
