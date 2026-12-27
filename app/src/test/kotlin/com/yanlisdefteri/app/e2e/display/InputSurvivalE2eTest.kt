package com.yanlisdefteri.app.e2e.display

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.flow.ShadowOpenCvLoader
import com.yanlisdefteri.app.flow.ShadowOpenCvUtils
import org.junit.runner.RunWith
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(
    qualifiers = "w360dp-h640dp-port-notnight-xhdpi",
    instrumentedPackages = ["org.opencv.android"],
    shadows = [ShadowOpenCvLoader::class, ShadowOpenCvUtils::class],
)
class InputSurvivalE2eTest : InputSurvivalCases() {
    override val display =
        object : DisplayChanger {
            override fun apply(change: DisplayChange) =
                when (change) {
                    DisplayChange.LANDSCAPE -> RuntimeEnvironment.setQualifiers("+w640dp-h360dp-land")
                    DisplayChange.DARK_THEME -> RuntimeEnvironment.setQualifiers("+night")
                    DisplayChange.LARGE_FONT -> RuntimeEnvironment.setFontScale(2.0f)
                }

            override fun revert(change: DisplayChange) =
                when (change) {
                    DisplayChange.LANDSCAPE -> RuntimeEnvironment.setQualifiers("+w360dp-h640dp-port")
                    DisplayChange.DARK_THEME -> RuntimeEnvironment.setQualifiers("+notnight")
                    DisplayChange.LARGE_FONT -> RuntimeEnvironment.setFontScale(1.0f)
                }
        }
}
