package com.yanlisdefteri.app.ui.report

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.yanlisdefteri.app.R
import com.yanlisdefteri.app.ui.components.AppButton
import com.yanlisdefteri.app.ui.components.ButtonKind
import com.yanlisdefteri.app.ui.components.EmptyState
import com.yanlisdefteri.app.ui.icons.AppIcons

@Composable
internal fun LoadingMessage() {
    val label = stringResource(R.string.report_loading)
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        CircularProgressIndicator(Modifier.semantics { contentDescription = label })
    }
}

@Composable
internal fun ScrollingMessage(content: @Composable () -> Unit) {
    Box(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(vertical = 64.dp),
        contentAlignment = Alignment.TopCenter,
    ) {
        content()
    }
}

@Composable
internal fun LoadFailed(onRetry: () -> Unit) {
    ScrollingMessage {
        EmptyState(
            icon = AppIcons.Chart,
            title = stringResource(R.string.report_load_error_title),
            message = stringResource(R.string.report_load_error_message),
            action = { AppButton(stringResource(R.string.report_retry), onRetry, kind = ButtonKind.TONAL) },
        )
    }
}
