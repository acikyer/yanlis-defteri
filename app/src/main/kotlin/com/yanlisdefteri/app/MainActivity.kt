package com.yanlisdefteri.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.yanlisdefteri.app.ui.home.DataHomeSource
import com.yanlisdefteri.app.ui.navigation.AppNavHost
import com.yanlisdefteri.app.ui.navigation.TopicsSources
import com.yanlisdefteri.app.ui.navigation.topicsDestinations
import com.yanlisdefteri.app.ui.notebook.DataNotebookSource
import com.yanlisdefteri.app.ui.theme.YanlisDefteriTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val container = (application as YanlisDefteriApplication).container
        val homeSource = DataHomeSource(container.data, container.curriculum, container.clock)
        val notebookSource = DataNotebookSource(container.data, container.curriculum)
        val topicsSources = TopicsSources(container.curriculum, container.data.questions.observeEntries())
        setContent {
            YanlisDefteriTheme {
                AppNavHost(homeSource, notebookSource, container.clock) { topicsDestinations(it, topicsSources) }
            }
        }
    }
}
