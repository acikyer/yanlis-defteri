package com.yanlisdefteri.core.ai

/** [userMessage] adres, anahtar ya da sunucu yanıtı içermez; ekranda ve günlükte güvenle kullanılır. */
sealed class AiError(
    val userMessage: String,
) {
    data object NoNetwork : AiError("İnternete ya da sunucuya ulaşılamadı. Bağlantını ve adresi kontrol et.")

    data object Timeout : AiError("Yapay zekâ zamanında yanıt vermedi. Biraz sonra yeniden dene.")

    data object InsecureConnection : AiError("Güvenli bağlantı kurulamadı. Adresin sertifikasını kontrol et.")

    data object InvalidSettings :
        AiError("Yapay zekâ ayarları eksik ya da geçersiz. Adres https olmalı, model yazılmalı.")

    data object Unauthorized : AiError("Anahtar kabul edilmedi. Ayarlardaki anahtarı kontrol et.")

    data object NotFound : AiError("Model ya da adres bulunamadı. Ayarları kontrol et.")

    data object RateLimited : AiError("Çok fazla istek gönderildi. Biraz bekleyip yeniden dene.")

    data class Server(
        val code: Int,
    ) : AiError("Sunucuda hata var ($code). Biraz sonra yeniden dene.")

    data class Rejected(
        val code: Int,
    ) : AiError("Sunucu isteği kabul etmedi ($code). Adresi ve modelin görsel kabul ettiğini kontrol et.")

    data object BadResponse : AiError("Yapay zekâdan anlaşılır bir yanıt gelmedi. Yeniden dene.")

    data object NoVision : AiError("Model görseli okuyamıyor. Görsel kabul eden bir model seç.")
}

sealed interface AiResult<out T> {
    data class Success<T>(
        val value: T,
    ) : AiResult<T>

    data class Failure(
        val error: AiError,
    ) : AiResult<Nothing>
}
