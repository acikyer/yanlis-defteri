package com.yanlisdefteri.app.settings

import com.yanlisdefteri.core.ai.AiResult
import kotlinx.coroutines.flow.Flow

/** Boş alanlar "bağlantı yok" demektir. */
data class ConnectionSettings(
    val apiUrl: String = "",
    /** Yazarken null "değişmedi", boş "sil" demektir; kayıttan okurken hep null'dır. */
    val apiKey: String? = null,
    val model: String = "",
    val hasApiKey: Boolean = false,
) {
    // Anahtar hiçbir günlük ya da hata metnine sızmasın.
    override fun toString(): String = "ConnectionSettings(gizli)"
}

interface ConnectionStore {
    val settings: Flow<ConnectionSettings>

    /** Çağrılar sırayla uygulanır; okunamaz ya da yazılamazsa IOException fırlatır. */
    suspend fun save(settings: ConnectionSettings)
}

fun interface ConnectionTester {
    /** Kayıtlı bağlantıyı dener; ağ hataları sonuç olarak döner, ayar okunamazsa IOException fırlatır. */
    suspend fun test(): AiResult<Unit>
}
