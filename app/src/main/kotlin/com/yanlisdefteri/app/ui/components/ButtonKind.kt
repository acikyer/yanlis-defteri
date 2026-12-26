package com.yanlisdefteri.app.ui.components

import androidx.compose.ui.graphics.Color
import com.yanlisdefteri.app.ui.theme.AppColors

/** Kırmızı yalnız yanlış ve uyarı içindir; çekim düğmesi mavi (Primary) kalır. */
enum class ButtonKind { PRIMARY, SECONDARY, TONAL, LIGHT, OUTLINED, DANGER, SUCCESS }

fun AppColors.buttonColors(kind: ButtonKind): Pair<Color, Color> =
    when (kind) {
        ButtonKind.PRIMARY -> brand to onBrand
        ButtonKind.SECONDARY -> brandDeep to onBrand
        ButtonKind.TONAL -> tint to onTint
        ButtonKind.LIGHT -> light to onLight
        ButtonKind.OUTLINED -> background to accent
        ButtonKind.DANGER -> dangerFill to onDangerFill
        ButtonKind.SUCCESS -> successFill to onSuccessFill
    }
