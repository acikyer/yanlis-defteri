package com.yanlisdefteri.app.ui.pdf

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.yanlisdefteri.app.R
import com.yanlisdefteri.app.ui.system.launchOrExplain
import com.yanlisdefteri.app.ui.system.showLongToast

@Composable
fun PdfPagesScreen(
    viewModel: PdfPagesViewModel,
    onBack: () -> Unit,
    onPickAnother: (Uri) -> Unit,
    onImported: () -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val resources = LocalResources.current
    val picker =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> uri?.let(onPickAnother) }

    val import = state.import
    LaunchedEffect(import) {
        if (import !is PdfImport.Finished) return@LaunchedEffect
        if (import.unreadable > 0) {
            val message = resources.getString(R.string.pdf_some_unreadable, import.unreadable)
            showLongToast(context, message)
        }
        viewModel.onImportHandled()
        onImported()
    }

    PdfPagesContent(
        state = state,
        loadPreview = viewModel::preview,
        onBack = onBack,
        onPickAnother = { launchOrExplain(context) { picker.launch(arrayOf("application/pdf")) } },
        onToggle = viewModel::toggle,
        onSubmit = viewModel::submit,
    )
}
