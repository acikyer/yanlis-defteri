package com.yanlisdefteri.core.model

enum class QuestionKind(
    val displayName: String,
) {
    TEXT("Metin"),
    FIGURE("Şekil"),
    TABLE_OR_CHART("Tablo veya grafik"),
    DAILY_LIFE("Günlük hayat"),
}

enum class Difficulty(
    val displayName: String,
) {
    EASY("Kolay"),
    MEDIUM("Orta"),
    HARD("Zor"),
}

enum class MistakeReason(
    val displayName: String,
) {
    MISSING_KNOWLEDGE("Bilgi eksiği"),
    CALCULATION("İşlem hatası"),
    CARELESSNESS("Dikkatsizlik"),
    MISUNDERSTANDING("Yanlış anlama"),
    TIME("Süre"),
}

/** Yapay zekâ eminliğinin ayrı ayrı tutulduğu alanlar. */
enum class TagField {
    SUBJECT,
    TOPIC,
    KIND,
    DIFFICULTY,
    NUMBER,
}
