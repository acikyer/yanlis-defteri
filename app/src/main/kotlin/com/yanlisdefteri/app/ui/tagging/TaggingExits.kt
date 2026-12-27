package com.yanlisdefteri.app.ui.tagging

/** Ekrandan çıkan ya da sistem penceresi açan olaylar. */
data class TaggingExits(
    val onBack: () -> Unit,
    val onEditImage: () -> Unit,
    val onShare: () -> Unit,
    val onTakePhoto: () -> Unit,
    val onPickPhoto: () -> Unit,
    val onDuplicate: () -> Unit,
)
