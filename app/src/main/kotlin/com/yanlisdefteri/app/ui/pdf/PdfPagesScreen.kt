package com.yanlisdefteri.app.ui.pdf

import android.content.ActivityNotFoundException
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.yanlisdefteri.app.R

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
            Toast.makeText(context, message, Toast.LENGTH_LONG).show()
        }
        viewModel.onImportHandled()
        onImported()
    }

    PdfPagesContent(
        state = state,
        loadPreview = viewModel::preview,
        onBack = onBack,
        onPickAnother = {
            try {
                picker.launch(arrayOf("application/pdf"))
            } catch (_: ActivityNotFoundException) {
                Toast.makeText(context, R.string.gallery_no_app, Toast.LENGTH_LONG).show()
            }
        },
        onToggle = viewModel::toggle,
        onSubmit = viewModel::submit,
    )
}
