package com.yanlisdefteri.app.testing

import androidx.compose.runtime.Composable
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.FontScale
import androidx.compose.ui.test.ForcedSize
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp

@Composable
fun LargeFont(content: @Composable () -> Unit) =
    DeviceConfigurationOverride(DeviceConfigurationOverride.FontScale(2f), content)

@Composable
fun Landscape(content: @Composable () -> Unit) =
    DeviceConfigurationOverride(DeviceConfigurationOverride.ForcedSize(DpSize(844.dp, 390.dp)), content)

@Composable
fun Narrow(content: @Composable () -> Unit) =
    DeviceConfigurationOverride(DeviceConfigurationOverride.ForcedSize(DpSize(320.dp, 640.dp)), content)
