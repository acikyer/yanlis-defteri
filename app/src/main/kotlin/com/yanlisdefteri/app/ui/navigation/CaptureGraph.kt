package com.yanlisdefteri.app.ui.navigation

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.core.net.toUri
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import androidx.navigation.toRoute
import com.yanlisdefteri.app.share.SharedContent
import com.yanlisdefteri.app.share.SharedInbox
import com.yanlisdefteri.app.ui.camera.CameraScreen
import com.yanlisdefteri.app.ui.camera.CameraViewModel
import com.yanlisdefteri.app.ui.gallery.GalleryScreen
import com.yanlisdefteri.app.ui.gallery.GalleryViewModel
import com.yanlisdefteri.app.ui.pdf.PdfPagesScreen
import com.yanlisdefteri.app.ui.pdf.PdfPagesViewModel
import com.yanlisdefteri.app.ui.queue.OfflineQueueScreen
import com.yanlisdefteri.app.ui.queue.OfflineQueueViewModel
import com.yanlisdefteri.app.ui.queue.QueueScreen
import com.yanlisdefteri.app.ui.queue.QueueViewModel
import com.yanlisdefteri.app.ui.share.SharedPhotosScreen
import com.yanlisdefteri.app.ui.share.SharedPhotosViewModel

/** Soru ekleme ekranları; [HomeRoute] başlangıç hedefi olarak grafikte bulunmalıdır. */
fun NavGraphBuilder.captureGraph(
    navController: NavController,
    dependencies: CaptureDependencies,
    onOpenResults: () -> Unit,
    onLabelManually: (Long) -> Unit,
) {
    composable<CameraRoute> { CameraDestination(it, navController, dependencies) }
    composable<GalleryRoute> { GalleryDestination(navController, dependencies) }
    composable<PdfPagesRoute> { PdfPagesDestination(it, navController, dependencies) }
    composable<SharedPhotosRoute> { SharedPhotosDestination(navController, dependencies) }
    composable<QueueRoute> { QueueDestination(navController, dependencies, onOpenResults) }
    composable<OfflineQueueRoute> { OfflineQueueDestination(navController, dependencies, onLabelManually) }
}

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
                navController.navigate(SharedPhotosRoute) { launchSingleTop = true }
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
private fun NavController.openPdf(uri: String) {
    navigate(PdfPagesRoute(uri)) { popUpTo<PdfPagesRoute> { inclusive = true } }
}

/** Yığında sıra ekranı varsa ona dönülür, yoksa açılır. */
private fun NavController.openQueue() {
    if (!popBackStack<QueueRoute>(inclusive = false)) navigate(QueueRoute) { launchSingleTop = true }
}

@Composable
private fun CameraDestination(
    entry: NavBackStackEntry,
    navController: NavController,
    dependencies: CaptureDependencies,
) {
    val model =
        viewModel {
            CameraViewModel(
                savedState = createSavedStateHandle(),
                route = entry.toRoute<CameraRoute>(),
                intake = dependencies.intake,
                appScope = dependencies.appScope,
                captureDir = dependencies.captureDir,
                loadThumbnail = dependencies.loadThumbnail,
            )
        }
    val retake = entry.toRoute<CameraRoute>().retakePhotoId != null
    CameraScreen(
        viewModel = model,
        onClose = { navController.popBackStack<CameraRoute>(inclusive = true) },
        onFinished = {
            if (navController.popBackStack<CameraRoute>(inclusive = true) && !retake) navController.openQueue()
        },
        onCaptured = { path ->
            navController.previousBackStackEntry?.savedStateHandle?.set(CAPTURED_PHOTO_PATH, path)
            navController.popBackStack<CameraRoute>(inclusive = true)
        },
        camera = dependencies.cameraDevice(),
        permission = dependencies.cameraPermission(),
    )
}

@Composable
private fun GalleryDestination(
    navController: NavController,
    dependencies: CaptureDependencies,
) {
    val model =
        viewModel {
            GalleryViewModel(
                savedState = createSavedStateHandle(),
                gallery = dependencies.gallery,
                sharpness = dependencies.sharpness,
                intake = dependencies.intake,
                appScope = dependencies.appScope,
            )
        }
    GalleryScreen(
        viewModel = model,
        onBack = { navController.popBackStack<GalleryRoute>(inclusive = true) },
        onOpenCamera = { navController.navigate(CameraRoute()) { launchSingleTop = true } },
        onPdfPicked = { navController.openPdf(it.toString()) },
        onImported = {
            navController.popBackStack<GalleryRoute>(inclusive = true)
            navController.openQueue()
        },
    )
}

@Composable
private fun PdfPagesDestination(
    entry: NavBackStackEntry,
    navController: NavController,
    dependencies: CaptureDependencies,
) {
    val model =
        viewModel {
            PdfPagesViewModel(
                savedState = createSavedStateHandle(),
                uri = entry.toRoute<PdfPagesRoute>().uri.toUri(),
                reader = dependencies.pdfReader,
                exporter = dependencies.pdfExporter,
                intake = dependencies.intake,
                appScope = dependencies.appScope,
            )
        }
    PdfPagesScreen(
        viewModel = model,
        onBack = { navController.popBackStack<PdfPagesRoute>(inclusive = true) },
        onPickAnother = { navController.openPdf(it.toString()) },
        onImported = {
            navController.popBackStack<PdfPagesRoute>(inclusive = true)
            navController.popBackStack<GalleryRoute>(inclusive = true)
            navController.openQueue()
        },
    )
}

@Composable
private fun SharedPhotosDestination(
    navController: NavController,
    dependencies: CaptureDependencies,
) {
    val model =
        viewModel { SharedPhotosViewModel(dependencies.inbox, dependencies.intake, dependencies.appScope) }
    val goHome: () -> Unit = { navController.popBackStack<HomeRoute>(inclusive = false) }
    BackHandler(onBack = goHome)
    SharedPhotosScreen(
        viewModel = model,
        onBack = goHome,
        onImported = {
            navController.popBackStack<SharedPhotosRoute>(inclusive = true)
            navController.openQueue()
        },
    )
}

@Composable
private fun QueueDestination(
    navController: NavController,
    dependencies: CaptureDependencies,
    onOpenResults: () -> Unit,
) {
    val model = viewModel { QueueViewModel(dependencies.queue, dependencies.connectivity, dependencies.notifications) }
    QueueScreen(
        viewModel = model,
        onBack = { navController.popBackStack<QueueRoute>(inclusive = true) },
        onAddPhotos = { navController.navigate(GalleryRoute) { launchSingleTop = true } },
        onOpenResults = onOpenResults,
        onOpenOffline = { navController.navigate(OfflineQueueRoute) { launchSingleTop = true } },
    )
}

@Composable
private fun OfflineQueueDestination(
    navController: NavController,
    dependencies: CaptureDependencies,
    onLabelManually: (Long) -> Unit,
) {
    val model = viewModel { OfflineQueueViewModel(dependencies.queue, dependencies.connectivity, dependencies.clock) }
    OfflineQueueScreen(
        viewModel = model,
        onBack = { navController.popBackStack<OfflineQueueRoute>(inclusive = true) },
        onLabelManually = onLabelManually,
        onOpenCamera = { navController.navigate(CameraRoute()) { launchSingleTop = true } },
    )
}
