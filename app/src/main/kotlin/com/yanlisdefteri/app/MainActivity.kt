package com.yanlisdefteri.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.yanlisdefteri.app.ui.home.HomeSource
import com.yanlisdefteri.app.ui.home.HomeSummary
import com.yanlisdefteri.app.ui.navigation.AppNavHost
import com.yanlisdefteri.app.ui.theme.YanlisDefteriTheme
import kotlinx.coroutines.flow.flowOf

// Kayıt katmanı gelene kadar defterde hiçbir şey olamaz; boş özet bunun karşılığıdır.
private val noStorageYet =
    object : HomeSource {
        override val summary = flowOf(HomeSummary(0, 0, null, 0, 0, 0, null))
    }

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            YanlisDefteriTheme {
                AppNavHost(noStorageYet)
            }
        }
    }
}
