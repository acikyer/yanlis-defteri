package com.yanlisdefteri.app.ui.gallery

import android.net.Uri
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.core.app.ActivityCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.yanlisdefteri.app.R
import com.yanlisdefteri.app.ui.system.appSettingsIntent
import com.yanlisdefteri.app.ui.system.launchOrExplain
import com.yanlisdefteri.app.ui.system.showLongToast

@Composable
fun GalleryScreen(
    viewModel: GalleryViewModel,
    onBack: () -> Unit,
    onOpenCamera: () -> Unit,
    onPdfPicked: (Uri) -> Unit,
    onImported: () -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val resources = LocalResources.current
    val activity = LocalActivity.current
    var permanentlyDenied by rememberSaveable { mutableStateOf(false) }

    val permissionLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result ->
            val access = galleryAccess(context)
            permanentlyDenied = access == GalleryAccess.NONE && result.isNotEmpty() && activity != null &&
                result.keys.none { ActivityCompat.shouldShowRequestPermissionRationale(activity, it) }
            viewModel.onAccessChanged(access)
        }
    val photoPicker =
        rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia()) { viewModel.onPicked(it) }
    val pdfPicker =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> uri?.let(onPdfPicked) }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { viewModel.onAccessChanged(galleryAccess(context)) }

    LaunchedEffect(state.finishedUnreadable) {
        val unreadable = state.finishedUnreadable ?: return@LaunchedEffect
        if (unreadable > 0) {
            val message = resources.getString(R.string.gallery_some_unreadable, unreadable)
            showLongToast(context, message)
        }
        viewModel.onImportHandled()
        onImported()
    }

    GalleryContent(
        state = state,
        permanentlyDenied = permanentlyDenied,
        loadThumbnail = viewModel.thumbnail,
        actions =
            GalleryActions(
                onBack = onBack,
                onOpenCamera = onOpenCamera,
                onPickPdf = { launchOrExplain(context) { pdfPicker.launch(arrayOf("application/pdf")) } },
                onToggle = viewModel::toggle,
                onRequestPermission = { launchOrExplain(context) { permissionLauncher.launch(galleryPermissions()) } },
                onOpenSettings = { launchOrExplain(context) { context.startActivity(appSettingsIntent(context)) } },
                onPickFromSystem = {
                    val request = PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                    launchOrExplain(context) { photoPicker.launch(request) }
                },
                onRetry = viewModel::reload,
                onSubmit = viewModel::submit,
            ),
    )
}
