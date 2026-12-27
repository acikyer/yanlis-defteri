package com.yanlisdefteri.app.ui.queue

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.yanlisdefteri.app.R
import com.yanlisdefteri.app.ui.components.AppIconButton
import com.yanlisdefteri.app.ui.components.gridBackground
import com.yanlisdefteri.app.ui.icons.AppIcons
import com.yanlisdefteri.app.ui.theme.AppTheme

/** Liste kayınca durum çubuğunun arkası mavi kalsın diye başlıktan ayrı durur. */
@Composable
internal fun HeroStatusStrip() {
    Column(Modifier.fillMaxWidth().gridBackground(AppTheme.colors.hero).statusBarsPadding()) {}
}

@Composable
internal fun HeroHeader(
    onBack: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        Modifier
            .fillMaxWidth()
            .gridBackground(AppTheme.colors.hero)
            .padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 24.dp),
    ) {
        AppIconButton(
            icon = AppIcons.Back,
            contentDescription = stringResource(R.string.action_back),
            onClick = onBack,
            modifier = Modifier.offset(x = (-12).dp),
            tint = AppTheme.colors.onHero,
        )
        content()
    }
}
