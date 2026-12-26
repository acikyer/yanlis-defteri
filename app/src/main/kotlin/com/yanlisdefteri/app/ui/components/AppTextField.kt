package com.yanlisdefteri.app.ui.components

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.yanlisdefteri.app.ui.theme.AppColors
import com.yanlisdefteri.app.ui.theme.AppTheme

@Composable
fun AppTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    errorText: String? = null,
    enabled: Boolean = true,
    placeholder: String? = null,
) {
    val colors = AppTheme.colors
    var focused by remember { mutableStateOf(false) }
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        enabled = enabled,
        modifier =
            modifier
                .fillMaxWidth()
                .onFocusChanged { focused = it.isFocused }
                .semantics { if (errorText != null) error(errorText) },
        textStyle = AppTheme.typography.bodyLarge.copy(color = colors.ink),
        keyboardOptions = keyboardOptions,
        visualTransformation = visualTransformation,
        singleLine = true,
        cursorBrush = SolidColor(colors.accent),
        // Etiket süslemenin içinde olduğu için ekran okuyucu alanla birlikte okur.
        decorationBox = { field ->
            Column {
                Text(label, style = AppTheme.typography.bodyMedium, color = colors.muted)
                Box(
                    modifier =
                        Modifier
                            .padding(top = 5.dp)
                            .fillMaxWidth()
                            .heightIn(min = 50.dp)
                            .border(
                                width = if (focused) 2.dp else 1.5.dp,
                                color = fieldBorderColor(colors, focused, errorText != null),
                                shape = RoundedCornerShape(12.dp),
                            ).padding(horizontal = 14.dp, vertical = 10.dp),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    if (value.isEmpty() && placeholder != null) {
                        Text(placeholder, style = AppTheme.typography.bodyLarge, color = colors.muted)
                    }
                    field()
                }
                if (errorText != null) {
                    Text(
                        errorText,
                        Modifier.padding(top = 4.dp),
                        style = AppTheme.typography.bodyMedium,
                        color = colors.danger,
                    )
                }
            }
        },
    )
}

private fun fieldBorderColor(
    colors: AppColors,
    focused: Boolean,
    invalid: Boolean,
): Color =
    when {
        invalid -> colors.danger
        focused -> colors.accent
        else -> colors.fieldBorder
    }
