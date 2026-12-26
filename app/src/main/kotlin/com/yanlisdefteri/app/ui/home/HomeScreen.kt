package com.yanlisdefteri.app.ui.home

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.yanlisdefteri.app.R
import com.yanlisdefteri.app.ui.components.EmptyState
import com.yanlisdefteri.app.ui.components.StatusBarIcons
import com.yanlisdefteri.app.ui.components.gridBackground
import com.yanlisdefteri.app.ui.icons.AppIcons
import com.yanlisdefteri.app.ui.theme.AppTheme

@Composable
fun HomeScreen(modifier: Modifier = Modifier) {
    StatusBarIcons(darkIcons = false)
    Column(modifier.fillMaxSize()) {
        Text(
            text = stringResource(R.string.app_name),
            style = AppTheme.typography.headlineSmall,
            color = AppTheme.colors.onHero,
            modifier =
                Modifier
                    .fillMaxWidth()
                    .gridBackground(AppTheme.colors.hero)
                    .statusBarsPadding()
                    .padding(start = 20.dp, end = 20.dp, top = 18.dp, bottom = 22.dp)
                    .semantics { heading() },
        )
        Box(
            modifier = Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),
            contentAlignment = Alignment.Center,
        ) {
            EmptyState(
                icon = AppIcons.Book,
                title = stringResource(R.string.home_empty_title),
                message = stringResource(R.string.home_empty_message),
                modifier = Modifier.padding(vertical = 64.dp),
            )
        }
    }
}
