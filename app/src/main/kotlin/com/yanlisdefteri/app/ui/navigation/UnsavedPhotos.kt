package com.yanlisdefteri.app.ui.navigation

import androidx.navigation.NavController

/** Eklenmemiş paylaşım, galeri ve PDF seçimi ekran yığından çıkınca silinir; üstü örtülü olanlar da sayılır. */
fun NavController.holdsUnsavedPhotos(): Boolean =
    onStack<SharedPhotosRoute>() || onStack<GalleryRoute>() || onStack<PdfPagesRoute>()

private inline fun <reified T : Any> NavController.onStack(): Boolean =
    try {
        getBackStackEntry<T>()
        true
    } catch (_: IllegalArgumentException) {
        false
    }
