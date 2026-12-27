package com.yanlisdefteri.app.e2e.display

import com.yanlisdefteri.app.flow.ShadowOpenCvLoader
import com.yanlisdefteri.app.flow.ShadowOpenCvUtils
import com.yanlisdefteri.app.flow.correction.CropAuditTest
import org.robolectric.annotation.Config

@Config(
    qualifiers = "w640dp-h360dp-land-xhdpi",
    instrumentedPackages = ["org.opencv.android"],
    shadows = [ShadowOpenCvLoader::class, ShadowOpenCvUtils::class],
)
class CropLandscapeAuditTest : CropAuditTest()
