package com.yanlisdefteri.app.ui.settings

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.yanlisdefteri.app.R
import com.yanlisdefteri.app.settings.ConnectionError
import com.yanlisdefteri.app.ui.components.AppButton
import com.yanlisdefteri.app.ui.components.AppTextField
import com.yanlisdefteri.app.ui.components.ButtonKind
import com.yanlisdefteri.app.ui.icons.AppIcons
import com.yanlisdefteri.app.ui.theme.AppTheme

@Composable
internal fun ConnectionSection(
    state: ConnectionUiState,
    actions: SettingsActions,
) {
    Column {
        ConnectionFields(state, actions)
        TestRow(state, actions.onTest)
        state.storageError?.let { error ->
            val message =
                if (error == StorageError.LOAD) R.string.settings_load_failed else R.string.settings_save_failed
            Text(
                stringResource(message),
                Modifier.padding(bottom = 6.dp).semantics { liveRegion = LiveRegionMode.Polite },
                style = AppTheme.typography.bodyMedium,
                color = AppTheme.colors.danger,
            )
        }
        if (state.storageError == StorageError.LOAD) {
            AppButton(
                stringResource(R.string.settings_reload),
                actions.onReload,
                Modifier.padding(bottom = 10.dp),
                ButtonKind.TONAL,
            )
        }
        Text(
            stringResource(R.string.settings_privacy),
            Modifier.padding(bottom = 14.dp),
            style = AppTheme.typography.bodyMedium,
            color = AppTheme.colors.muted,
        )
    }
}

@Composable
private fun ConnectionFields(
    state: ConnectionUiState,
    actions: SettingsActions,
) {
    Column(Modifier.padding(top = 12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        AppTextField(
            state.apiUrl,
            actions.onUrlChange,
            stringResource(R.string.settings_api_url),
            keyboardOptions = fieldKeyboard(KeyboardType.Uri),
            errorText = if (state.urlInvalid) stringResource(R.string.settings_url_invalid) else null,
            enabled = state.loaded,
        )
        AppTextField(
            state.apiKey,
            actions.onKeyChange,
            stringResource(R.string.settings_api_key),
            keyboardOptions = fieldKeyboard(KeyboardType.Password),
            visualTransformation = PasswordVisualTransformation(),
            enabled = state.loaded,
        )
        AppTextField(
            state.model,
            actions.onModelChange,
            stringResource(R.string.settings_model),
            keyboardOptions = fieldKeyboard(KeyboardType.Ascii, ImeAction.Done),
            enabled = state.loaded,
        )
    }
}

private fun fieldKeyboard(
    type: KeyboardType,
    action: ImeAction = ImeAction.Next,
) = KeyboardOptions(
    capitalization = KeyboardCapitalization.None,
    autoCorrectEnabled = false,
    keyboardType = type,
    imeAction = action,
)

@Composable
private fun TestRow(
    state: ConnectionUiState,
    onTest: () -> Unit,
) {
    Row(
        Modifier.padding(top = 14.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        TestStatus(state.check, Modifier.weight(1f))
        val label = if (state.check == ConnectionCheck.Running) R.string.settings_testing else R.string.settings_test
        AppButton(stringResource(label), onTest, kind = ButtonKind.TONAL, enabled = state.canTest)
    }
}

@Composable
private fun TestStatus(
    check: ConnectionCheck,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier.semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        when (check) {
            ConnectionCheck.Success -> {
                StatusText(AppIcons.Check, R.string.settings_test_success, AppTheme.colors.success)
            }

            is ConnectionCheck.Failed -> {
                StatusText(AppIcons.Close, errorMessage(check.error), AppTheme.colors.danger)
            }

            ConnectionCheck.Idle, ConnectionCheck.Running -> {
                Unit
            }
        }
    }
}

@Composable
private fun StatusText(
    icon: ImageVector,
    @StringRes message: Int,
    color: Color,
) {
    Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp), tint = color)
    Text(stringResource(message), style = AppTheme.typography.titleSmall, color = color)
}

@StringRes
private fun errorMessage(error: ConnectionError): Int =
    when (error) {
        ConnectionError.NO_INTERNET -> R.string.settings_error_no_internet
        ConnectionError.TIMEOUT -> R.string.settings_error_timeout
        ConnectionError.KEY_REJECTED -> R.string.settings_error_key
        ConnectionError.MODEL_NOT_FOUND -> R.string.settings_error_model
        ConnectionError.SERVER_ERROR -> R.string.settings_error_server
        ConnectionError.UNEXPECTED_RESPONSE -> R.string.settings_error_response
    }
