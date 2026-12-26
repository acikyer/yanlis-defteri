package com.yanlisdefteri.app.ui.exam

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.yanlisdefteri.app.R
import com.yanlisdefteri.app.ui.components.AppButton
import com.yanlisdefteri.app.ui.components.EmptyState
import com.yanlisdefteri.app.ui.components.TopHeader
import com.yanlisdefteri.app.ui.icons.AppIcons

@Composable
internal fun ExamBusyScreen() {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
}

@Composable
internal fun ExamLoadFailedScreen(
    onBack: () -> Unit,
    onRetry: () -> Unit,
) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        TopHeader(stringResource(R.string.exam_setup_title), onBack = onBack)
        EmptyState(
            icon = AppIcons.Clock,
            title = stringResource(R.string.exam_load_error),
            message = stringResource(R.string.exam_load_error_message),
            action = { AppButton(stringResource(R.string.exam_retry), onRetry) },
        )
    }
}

@Composable
internal fun ExamDeletedScreen(onBack: () -> Unit) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        TopHeader(stringResource(R.string.exam_setup_title), onBack = onBack)
        EmptyState(
            icon = AppIcons.Clock,
            title = stringResource(R.string.exam_deleted_title),
            message = stringResource(R.string.exam_deleted_message),
        )
    }
}
