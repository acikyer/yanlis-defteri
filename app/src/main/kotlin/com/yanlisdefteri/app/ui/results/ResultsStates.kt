package com.yanlisdefteri.app.ui.results

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.yanlisdefteri.app.R
import com.yanlisdefteri.app.ui.components.AppButton
import com.yanlisdefteri.app.ui.components.AppIconButton
import com.yanlisdefteri.app.ui.components.EmptyState
import com.yanlisdefteri.app.ui.icons.AppIcons
import com.yanlisdefteri.app.ui.theme.AppTheme

/** `TopHeader` ile aynı görünür; ondan farkı geri düğmesinin pasifleşebilmesidir. */
@Composable
internal fun ResultsHeader(
    title: String,
    subtitle: String?,
    backEnabled: Boolean,
    onBack: () -> Unit,
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(start = 8.dp, end = 12.dp, top = 14.dp, bottom = 10.dp)
                .heightIn(min = 48.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        AppIconButton(AppIcons.Back, stringResource(R.string.action_back), onBack, enabled = backEnabled)
        Column(Modifier.weight(1f)) {
            Text(
                text = title,
                style = AppTheme.typography.headlineSmall,
                color = AppTheme.colors.ink,
                modifier = Modifier.semantics { heading() },
            )
            if (subtitle != null) {
                Text(subtitle, style = AppTheme.typography.bodyMedium, color = AppTheme.colors.muted)
            }
        }
    }
}

@Composable
internal fun ColumnScope.CenteredState(content: @Composable () -> Unit) {
    Column(
        modifier =
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(vertical = 48.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        content()
    }
}

@Composable
internal fun ColumnScope.LoadingState() {
    val label = stringResource(R.string.results_loading)
    CenteredState {
        CircularProgressIndicator(Modifier.semantics { contentDescription = label })
    }
}

@Composable
internal fun ColumnScope.LoadErrorState(
    error: ResultsError,
    onRetry: () -> Unit,
) {
    CenteredState {
        EmptyState(
            icon = AppIcons.Offline,
            title = stringResource(R.string.results_load_error_title),
            message = stringResource(error.message),
            action = { AppButton(stringResource(R.string.results_retry), onRetry) },
        )
    }
}

@Composable
internal fun ErrorText(error: ResultsError) {
    Text(
        text = stringResource(error.message),
        style = AppTheme.typography.bodyMedium,
        color = AppTheme.colors.danger,
        modifier = Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite },
    )
}
