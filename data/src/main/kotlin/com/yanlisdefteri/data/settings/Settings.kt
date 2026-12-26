package com.yanlisdefteri.data.settings

import com.yanlisdefteri.core.sheet.SheetLayout
import kotlinx.serialization.Serializable

@Serializable
data class SheetPreferences(
    /** Boşsa başlığı çıktı hazırlayan taraf dersten üretir. */
    val title: String = "",
    val logoFile: String? = null,
    val showTitle: Boolean = true,
    val showLogo: Boolean = true,
    val showDate: Boolean = true,
    val showName: Boolean = true,
    val showPageNumbers: Boolean = true,
    val showCaptions: Boolean = true,
    val showSubject: Boolean = true,
    val showQr: Boolean = true,
    val gapMm: Double = 8.0,
    val marginMm: Double = 12.0,
    val layout: SheetLayout = SheetLayout.TWO_COLUMN,
)

private const val DEFAULT_REMINDER_MINUTES = 1080

enum class ThemeMode { SYSTEM, LIGHT, DARK }

/** Gizli olmayan ve yedeğe giren ayarlar. */
@Serializable
data class UserPreferences(
    val sheet: SheetPreferences = SheetPreferences(),
    val dailyGoal: Int = 10,
    val reminderEnabled: Boolean = true,
    /** Gece yarısından beri dakika; 18:00. */
    val reminderMinutes: Int = DEFAULT_REMINDER_MINUTES,
    val lastBookId: String? = null,
    val lastTestName: String? = null,
    /** Kullanıcının yüklediği konu listesi dosyası; null ise uygulamayla gelen liste. */
    val curriculumFile: String? = null,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
) {
    internal val files: List<String> get() = listOfNotNull(sheet.logoFile, curriculumFile)
}

/** API anahtarı burada tutulmaz; adres de günlüğe düşmesin diye [toString] gizler. */
data class AppSettings(
    val apiUrl: String = "",
    val model: String = "",
    val hasApiKey: Boolean = false,
    val lastBackupAt: Long? = null,
    val preferences: UserPreferences = UserPreferences(),
) {
    override fun toString(): String = "AppSettings(model=$model, hasApiKey=$hasApiKey, preferences=$preferences)"
}
