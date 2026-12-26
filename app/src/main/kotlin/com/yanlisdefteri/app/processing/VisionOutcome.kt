package com.yanlisdefteri.app.processing

sealed interface VisionOutcome<out T> {
    data class Success<T>(
        val value: T,
    ) : VisionOutcome<T>

    data object NotConfigured : VisionOutcome<Nothing>

    data object Offline : VisionOutcome<Nothing>

    data object Temporary : VisionOutcome<Nothing>

    /** Anahtar ya da adres hatası. */
    data object Rejected : VisionOutcome<Nothing>

    /** Yalnız bu istek reddedildi. */
    data object Refused : VisionOutcome<Nothing>

    /** Cevap çözülemedi. */
    data object Unreadable : VisionOutcome<Nothing>
}
