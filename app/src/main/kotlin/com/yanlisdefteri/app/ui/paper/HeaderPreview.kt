package com.yanlisdefteri.app.ui.paper

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yanlisdefteri.app.R
import com.yanlisdefteri.app.paper.PaperSettings
import com.yanlisdefteri.app.ui.components.LocalImageDispatcher
import com.yanlisdefteri.app.ui.theme.AppTheme
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.format.DateTimeFormatter

private val dateFormat = DateTimeFormatter.ofPattern("dd.MM.yyyy")

/** Basılacak kâğıdın başlık satırının örneği. */
@Composable
internal fun HeaderPreview(
    settings: PaperSettings,
    title: String,
    date: LocalDate,
    modifier: Modifier = Modifier,
) {
    Box(modifier.fillMaxWidth().background(AppTheme.colors.tint, RoundedCornerShape(12.dp)).padding(16.dp)) {
        Column(
            Modifier
                .fillMaxWidth()
                .shadow(4.dp)
                .background(PaperColors.paper)
                .padding(start = 14.dp, end = 14.dp, top = 14.dp, bottom = 22.dp),
        ) {
            FlowRow(
                modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(9.dp),
                itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                if (settings.showLogo) Logo(settings)
                PaperText(title.takeIf { settings.showTitle }.orEmpty(), Modifier.weight(1f), bold = true, size = 12)
                if (settings.showName) PaperText(stringResource(R.string.paper_header_name), size = 8)
                if (settings.showDate) PaperText(date.format(dateFormat), size = 9)
            }
            Box(Modifier.fillMaxWidth().height(1.5.dp).background(PaperColors.ink))
        }
    }
}

@Composable
private fun Logo(settings: PaperSettings) {
    val file = settings.logo ?: return
    val dispatcher = LocalImageDispatcher.current
    val logo by produceState<ImageBitmap?>(null, file) {
        value = withContext(dispatcher) { BitmapFactory.decodeFile(file.path)?.asImageBitmap() }
    }
    logo?.let { Image(it, stringResource(R.string.paper_logo), Modifier.size(26.dp)) }
}

@Composable
private fun PaperText(
    text: String,
    modifier: Modifier = Modifier,
    size: Int,
    bold: Boolean = false,
) {
    Text(
        text = text,
        modifier = modifier,
        color = PaperColors.ink,
        fontFamily = FontFamily.SansSerif,
        fontSize = size.sp,
        lineHeight = (size + 2).sp,
        fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal,
    )
}
