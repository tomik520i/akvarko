package cz.opicebot.akvarko

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.mutableStateOf
import cz.opicebot.akvarko.feed.FeedScheduler
import cz.opicebot.akvarko.feed.Notifications
import cz.opicebot.akvarko.sync.PollWorker
import cz.opicebot.akvarko.ui.AkvarkoTheme
import cz.opicebot.akvarko.ui.AppNav
import cz.opicebot.akvarko.ui.DeepLink

class MainActivity : ComponentActivity() {
    private val deepLink = mutableStateOf<DeepLink?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        AppGraph.init(this)
        handleIntent(intent)
        PollWorker.runNow(this)
        (application as? AkvarkoApp)?.refreshAccountOnce()
        setContent {
            AkvarkoTheme {
                AppNav(deepLink = deepLink.value, onDeepLinkHandled = { deepLink.value = null })
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIntent(intent)
    }

    private fun handleIntent(intent: Intent?) {
        val open = intent?.getStringExtra(Notifications.EXTRA_OPEN) ?: return
        deepLink.value = DeepLink(open, intent.getLongExtra(FeedScheduler.EXTRA_AQ, 0))
        intent.removeExtra(Notifications.EXTRA_OPEN)
    }
}
