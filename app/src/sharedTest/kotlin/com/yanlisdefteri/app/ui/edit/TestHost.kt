package com.yanlisdefteri.app.ui.edit

import androidx.activity.OnBackPressedDispatcher
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.yanlisdefteri.app.ui.theme.YanlisDefteriTheme

/** Ekranın yaşam döngüsünü ve sistem geri tuşunu testin yönetmesini sağlar. */
class TestHost : LifecycleOwner {
    private val registry = LifecycleRegistry.createUnsafe(this).apply { currentState = Lifecycle.State.RESUMED }
    override val lifecycle: Lifecycle get() = registry
    /** Değişmesi süren dokunma jestlerini iptal eder. */
    var fontScale by mutableFloatStateOf(1f)
    private var back: OnBackPressedDispatcher? = null

    fun moveTo(state: Lifecycle.State) {
        registry.currentState = state
    }

    /** Ana iş parçacığında çağrılır; önce ekranın durulması beklenmelidir. */
    fun pressBack() {
        checkNotNull(back).onBackPressed()
    }

    @Composable
    fun Content(content: @Composable () -> Unit) {
        back = LocalOnBackPressedDispatcherOwner.current?.onBackPressedDispatcher
        val density = Density(LocalDensity.current.density, fontScale)
        CompositionLocalProvider(LocalLifecycleOwner provides this, LocalDensity provides density) {
            YanlisDefteriTheme(content = content)
        }
    }
}
