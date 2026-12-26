package com.yanlisdefteri.app

import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.yanlisdefteri.app.processing.notification.ProcessingNotifications
import com.yanlisdefteri.app.share.ShareResult
import com.yanlisdefteri.app.ui.home.DataHomeSource
import com.yanlisdefteri.app.ui.navigation.AppRoot
import com.yanlisdefteri.app.ui.notebook.DataNotebookSource
import com.yanlisdefteri.app.ui.theme.YanlisDefteriTheme

class MainActivity : ComponentActivity() {
    private val container get() = (application as YanlisDefteriApplication).container
    private var resultsRequested by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val homeSource = DataHomeSource(container.data, container.curriculum, container.clock)
        val notebookSource = DataNotebookSource(container.data, container.curriculum)
        val capture = container.capture
        // Ekran döndüğünde aynı istek ikinci kez işlenmesin.
        if (savedInstanceState == null) handle(intent)
        setContent {
            YanlisDefteriTheme {
                AppRoot(
                    homeSource = homeSource,
                    notebookSource = notebookSource,
                    clock = container.clock,
                    capture = capture,
                    resultsRequested = resultsRequested,
                    onResultsHandled = { resultsRequested = false },
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handle(intent)
    }

    private fun handle(intent: Intent) {
        when (container.capture.inbox.accept(intent, referrer)) {
            ShareResult.UNREADABLE -> Toast.makeText(this, R.string.share_unreadable, Toast.LENGTH_LONG).show()
            ShareResult.IGNORED -> if (opensResults(intent)) resultsRequested = true
            ShareResult.ACCEPTED -> Unit
        }
    }

    // Son uygulamalardan dönüşte eski bildirim isteği yeniden teslim edilir.
    private fun opensResults(intent: Intent): Boolean =
        intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY == 0 &&
            intent.getStringExtra(ProcessingNotifications.EXTRA_DESTINATION) == ProcessingNotifications.DESTINATION_RESULTS
}
