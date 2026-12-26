package com.yanlisdefteri.app.settings

import kotlinx.coroutines.flow.Flow

/** Boş alanlar "bağlantı yok" demektir. */
data class ConnectionSettings(
    val apiUrl: String = "",
    val apiKey: String = "",
    val model: String = "",
) {
    // Anahtar hiçbir günlük ya da hata metnine sızmasın.
    override fun toString(): String = "ConnectionSettings(gizli)"
}

interface ConnectionStore {
    val settings: Flow<ConnectionSettings>

    /** Çağrılar sırayla uygulanır; yazılamazsa IOException fırlatır. */
    suspend fun save(settings: ConnectionSettings)
}

enum class ConnectionError { NO_INTERNET, TIMEOUT, KEY_REJECTED, MODEL_NOT_FOUND, SERVER_ERROR, UNEXPECTED_RESPONSE }

sealed interface ConnectionTestResult {
    data object Success : ConnectionTestResult

    data class Failure(
        val error: ConnectionError,
    ) : ConnectionTestResult
}

fun interface ConnectionTester {
    /** Ağ hataları sonuç olarak döner; yalnız CancellationException fırlatılır. */
    suspend fun test(settings: ConnectionSettings): ConnectionTestResult
}
