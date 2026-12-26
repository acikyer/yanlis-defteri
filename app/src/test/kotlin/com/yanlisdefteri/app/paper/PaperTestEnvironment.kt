package com.yanlisdefteri.app.paper

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.yanlisdefteri.app.paper.export.AssetFontSource
import com.yanlisdefteri.app.paper.export.CachedPaperPdfMaker
import com.yanlisdefteri.core.sheet.SheetLayoutEngine
import com.yanlisdefteri.core.sheet.SheetOptions
import com.yanlisdefteri.core.sheet.SheetPlan
import com.yanlisdefteri.core.sheet.SheetQuestion
import kotlinx.coroutines.Dispatchers
import java.io.File

val context: Context get() = ApplicationProvider.getApplicationContext()

fun maker(
    cacheDir: File,
    layout: (List<SheetQuestion>, SheetOptions) -> SheetPlan = SheetLayoutEngine::layout,
) = CachedPaperPdfMaker(cacheDir, Dispatchers.Default, AssetFontSource(context.assets), layout)

fun images(
    directory: File,
    count: Int,
): List<File> =
    (0 until count).map {
        PaperFixtures.questionImage(File(directory, "question$it.png"), seed = it, colored = it % 3 == 0)
    }
