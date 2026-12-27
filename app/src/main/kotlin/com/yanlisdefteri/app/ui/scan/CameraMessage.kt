package com.yanlisdefteri.app.ui.scan

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.yanlisdefteri.app.R
import com.yanlisdefteri.app.ui.components.AppButton
import com.yanlisdefteri.app.ui.components.EmptyState
import com.yanlisdefteri.app.ui.icons.AppIcons

private class Explanation(
    val title: Int,
    val message: Int,
    val button: Int? = null,
    val onClick: () -> Unit = {},
)

/** Kamera kullanılamıyorken neden ve varsa çözüm düğmesi; izin sorulurken boş kalır. */
@Composable
internal fun CameraMessage(
    status: CameraStatus,
    actions: ScanActions,
    modifier: Modifier = Modifier,
) {
    val explanation =
        when (status) {
            CameraStatus.DENIED -> {
                Explanation(
                    R.string.scan_permission_title,
                    R.string.scan_permission_message,
                    R.string.scan_permission_allow,
                    actions.onRequestPermission,
                )
            }

            CameraStatus.BLOCKED -> {
                Explanation(
                    R.string.scan_permission_title,
                    R.string.scan_permission_blocked,
                    R.string.scan_permission_settings,
                    actions.onOpenSettings,
                )
            }

            CameraStatus.NO_CAMERA -> {
                Explanation(R.string.scan_no_camera_title, R.string.scan_no_camera_message)
            }

            CameraStatus.FAILED -> {
                Explanation(
                    R.string.scan_camera_failed_title,
                    R.string.scan_camera_failed_message,
                    R.string.scan_camera_retry,
                    actions.onRetryCamera,
                )
            }

            CameraStatus.REQUESTING, CameraStatus.READY -> {
                null
            }
        }
    Box(modifier.verticalScroll(rememberScrollState()), contentAlignment = Alignment.Center) {
        if (explanation != null) {
            EmptyState(
                icon = AppIcons.Camera,
                title = stringResource(explanation.title),
                message = stringResource(explanation.message),
                modifier = Modifier.padding(vertical = 40.dp),
                action = explanation.button?.let { label -> { AppButton(stringResource(label), explanation.onClick) } },
            )
        }
    }
}
