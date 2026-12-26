package com.yanlisdefteri.app.paper

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.yanlisdefteri.app.paper.export.AssetFontSource
import com.yanlisdefteri.app.paper.export.CachedPaperPdfMaker
import kotlinx.coroutines.Dispatchers
import java.io.File

val context: Context get() = ApplicationProvider.getApplicationContext()

fun maker(
    cacheDir: File,
    layout: PaperLayoutEngine = PaperFixtures.twoColumns(),
) = CachedPaperPdfMaker(layout, cacheDir, Dispatchers.Default, AssetFontSource(context.assets))

fun images(
    directory: File,
    count: Int,
): List<File> =
    (0 until count).map {
        PaperFixtures.questionImage(File(directory, "question$it.png"), seed = it, colored = it % 3 == 0)
    }
