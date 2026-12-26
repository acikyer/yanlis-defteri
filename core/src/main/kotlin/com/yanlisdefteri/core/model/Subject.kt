package com.yanlisdefteri.core.model

enum class Subject(
    val displayName: String,
    val mediumName: String,
    val shortName: String,
) {
    MATH("Matematik", "Matematik", "Matematik"),
    SCIENCE("Fen Bilimleri", "Fen Bilimleri", "Fen"),
    TURKISH("Türkçe", "Türkçe", "Türkçe"),
    HISTORY("T.C. İnkılap Tarihi ve Atatürkçülük", "İnkılap Tarihi", "İnkılap"),
    RELIGION("Din Kültürü ve Ahlak Bilgisi", "Din Kültürü", "Din Kültürü"),
    ENGLISH("İngilizce", "İngilizce", "İngilizce"),
}
