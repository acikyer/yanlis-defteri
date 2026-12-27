package com.yanlisdefteri.app.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import androidx.navigation.NavDestination.Companion.hasRoute
import com.yanlisdefteri.app.share.SharedContent
import com.yanlisdefteri.app.share.SharedInbox

/** Paylaşımla gelen içeriği ilgili ekrana götürür; fotoğrafları o ekranın ViewModel'i tüketir. */
@Composable
fun SharedContentNavigator(
    inbox: SharedInbox,
    navController: NavController,
) {
    val content by inbox.content.collectAsStateWithLifecycle()
    LaunchedEffect(content) {
        when (val shared = content) {
            is SharedContent.Images -> {
                navController.openSharedPhotos()
            }

            is SharedContent.Pdf -> {
                navController.openPdf(shared.uri.toString())
                inbox.consume(shared)
            }

            null -> {
                Unit
            }
        }
    }
}

// launchSingleTop aynı girdinin ViewModel'ini korur; yeni PDF için eski ekran yığından çıkarılır.
internal fun NavController.openPdf(uri: String) {
    navigate(PdfPagesRoute(uri)) { popUpTo<PdfPagesRoute> { inclusive = true } }
}

// Görünen paylaşım ekranı yeniyi kendi alır; altta kalan eskisi üstündekilerle birlikte kaldırılır.
private fun NavController.openSharedPhotos() {
    if (currentDestination?.hasRoute<SharedPhotosRoute>() == true) return
    navigate(SharedPhotosRoute) { popUpTo<SharedPhotosRoute> { inclusive = true } }
}
