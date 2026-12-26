package com.yanlisdefteri.app

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import com.yanlisdefteri.app.ui.navigation.AppNavHost
import com.yanlisdefteri.app.ui.theme.ThemedApp
import com.yanlisdefteri.app.widget.WidgetLaunchEffect
import com.yanlisdefteri.app.widget.WidgetLaunchViewModel

class MainActivity : ComponentActivity() {
    internal val widgetLaunches: WidgetLaunchViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        widgetLaunches.onCreate(intent, restored = savedInstanceState != null)
        val container = (application as YanlisDefteriApplication).container
        setContent {
            ThemedApp(container.themePreference) {
                AppNavHost(container.reportDependencies)
                // Tekrar ve kamera ekranları henüz yok; dokunuş tüketilir, uygulama ana ekranda açılır.
                WidgetLaunchEffect(widgetLaunches) {}
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        widgetLaunches.onNewIntent(intent)
    }
}
