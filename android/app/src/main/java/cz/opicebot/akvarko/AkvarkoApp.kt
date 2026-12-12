package cz.opicebot.akvarko

import android.app.Application
import android.content.ComponentCallbacks
import android.content.res.Configuration
import cz.opicebot.akvarko.i18n.AppLang
import cz.opicebot.akvarko.sync.CommunitySync
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.runBlocking
import cz.opicebot.akvarko.feed.FeedScheduler
import cz.opicebot.akvarko.feed.Notifications
import cz.opicebot.akvarko.sync.PollWorker
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicBoolean

class AkvarkoApp : Application() {
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val accountRefreshed = AtomicBoolean(false)

    /** Jednou za běh appky (při otevření UI) načte stav účtu ze serveru – chyby sítě ignoruje. */
    fun refreshAccountOnce() {
        if (!accountRefreshed.compareAndSet(false, true)) return
        appScope.launch { AppGraph.api.refreshAccount(0) }
    }

    override fun onCreate() {
        super.onCreate()
        AppGraph.init(this)
        // jazyk musí být známý hned (notifikace, první obrazovka); DataStore je malý, čtení trvá jednotky ms
        AppLang.apply(this, runBlocking { AppGraph.settings.get().language })
        appScope.launch {
            AppGraph.settings.flow.map { it.language }.distinctUntilChanged().collect {
                AppLang.apply(this@AkvarkoApp, it)
                Notifications.createChannels(this@AkvarkoApp)
            }
        }
        registerComponentCallbacks(object : ComponentCallbacks {
            override fun onConfigurationChanged(newConfig: Configuration) = AppLang.apply(this@AkvarkoApp, AppLang.setting)
            @Deprecated("Deprecated in Java") override fun onLowMemory() = Unit
        })
        Notifications.createChannels(this)
        appScope.launch { AppGraph.settings.clearLegacyAdmin() }
        CommunitySync.start(this, appScope)
        PollWorker.schedulePeriodic(this)
        appScope.launch { FeedScheduler.rescheduleAll(this@AkvarkoApp) }
        cz.opicebot.akvarko.data.TankShare.pullAsync(this, force = true)
    }
}
