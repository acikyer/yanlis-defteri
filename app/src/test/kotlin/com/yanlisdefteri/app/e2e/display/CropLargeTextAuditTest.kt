package com.yanlisdefteri.app.e2e.display

import com.yanlisdefteri.app.flow.ShadowOpenCvLoader
import com.yanlisdefteri.app.flow.ShadowOpenCvUtils
import com.yanlisdefteri.app.flow.correction.CropAuditTest
import org.robolectric.annotation.Config

@Config(
    qualifiers = "w360dp-h640dp-xhdpi",
    fontScale = 2.0f,
    instrumentedPackages = ["org.opencv.android"],
    shadows = [ShadowOpenCvLoader::class, ShadowOpenCvUtils::class],
)
class CropLargeTextAuditTest : CropAuditTest()
