package com.yanlisdefteri.app.ui.paper

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Intent
import android.os.SystemClock
import android.util.Log
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.app.ActivityCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.yanlisdefteri.app.paper.PaperPdf
import com.yanlisdefteri.app.ui.components.openAppSettings

private const val TAG = "PaperDestinations"

@Composable
fun A4Destination(
    dependencies: PaperDependencies,
    routeIds: List<Long>,
    onAddQuestions: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenPreview: () -> Unit,
    model: A4ViewModel = viewModel(factory = A4ViewModel.factory(dependencies, routeIds)),
) {
    val state by model.state.collectAsStateWithLifecycle()
    LaunchedEffect(model) { model.refresh() }
    A4Screen(
        state = state,
        actions =
            A4Actions(
                onOpenSettings = onOpenSettings,
                onSelectTemplate = model::selectTemplate,
                onAddQuestions = onAddQuestions,
                onCycleScale = model::cycleScale,
                onMove = model::move,
                onRemove = model::remove,
                onQrCodeChange = model::setQrCode,
                onPreview = onOpenPreview,
                onRetry = model::refresh,
            ),
    )
}

@Composable
fun PaperSettingsDestination(
    dependencies: PaperDependencies,
    onBack: () -> Unit,
    model: PaperSettingsViewModel = viewModel(factory = PaperSettingsViewModel.factory(dependencies)),
) {
    val state by model.state.collectAsStateWithLifecycle()
    val picker =
        rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
            if (uri != null) model.pickLogo(uri)
        }
    LaunchedEffect(state.saved) {
        if (state.saved) onBack()
    }
    PaperSettingsScreen(
        state = state,
        actions =
            PaperSettingsActions(
                onBack = onBack,
                onTitleChange = model::setTitle,
                onPickLogo = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                onRemoveLogo = model::removeLogo,
                onChange = model::change,
                onSave = model::save,
            ),
    )
}

@Composable
fun PreviewDestination(
    dependencies: PaperDependencies,
    fixedIds: List<Long>,
    onBack: () -> Unit,
    onPrint: (PaperPdf) -> Unit,
    onShare: ((Intent) -> Unit)? = null,
    model: PreviewViewModel = viewModel(factory = PreviewViewModel.factory(dependencies, fixedIds)),
    now: () -> Long = SystemClock::uptimeMillis,
) {
    val state by model.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val activity = LocalActivity.current
    val shareGuard = remember { LaunchGuard() }
    val printGuard = remember { LaunchGuard() }
    var pending by rememberSaveable { mutableStateOf<SaveKind?>(null) }
    val permission =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            val kind = pending ?: return@rememberLauncherForActivityResult
            pending = null
            if (granted) {
                model.save(kind)
            } else {
                val canAskAgain =
                    activity != null &&
                        ActivityCompat.shouldShowRequestPermissionRationale(activity, Manifest.permission.WRITE_EXTERNAL_STORAGE)
                model.permissionDenied(blocked = !canAskAgain)
            }
        }
    PreviewScreen(
        state = state,
        renderer = dependencies.pageRenderer,
        actions =
            PreviewActions(
                onBack = onBack,
                onToggleGrey = model::toggleGrey,
                onRetry = model::retry,
                onWhatsApp = {
                    model.whatsAppIntent()?.takeIf { shareGuard.tryLaunch(now()) }?.let { intent ->
                        try {
                            onShare?.invoke(intent) ?: context.startActivity(intent)
                        } catch (e: ActivityNotFoundException) {
                            Log.w(TAG, "Paylaşacak uygulama yok", e)
                            model.shareFailed()
                        }
                    }
                },
                onPrint = { model.readyPdf()?.takeIf { printGuard.tryLaunch(now()) }?.let(onPrint) },
                onSave = { kind ->
                    if (dependencies.needsStoragePermission()) {
                        pending = kind
                        permission.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
                    } else {
                        model.save(kind)
                    }
                },
                onOpenSettings = { openAppSettings(context) },
            ),
    )
}
