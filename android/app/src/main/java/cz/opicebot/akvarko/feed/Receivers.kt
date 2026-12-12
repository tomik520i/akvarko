package cz.opicebot.akvarko.feed

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import cz.opicebot.akvarko.AppGraph
import cz.opicebot.akvarko.data.db.FeedLog
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

private val receiverScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

private fun BroadcastReceiver.runAsync(block: suspend () -> Unit) {
    val pending = goAsync()
    receiverScope.launch {
        try {
            block()
        } finally {
            pending.finish()
        }
    }
}

suspend fun stockSummary(aquariumId: Long): String {
    val stock = AppGraph.dao.stock(aquariumId)
    return stock.mapNotNull { e ->
        val s = AppGraph.species[e.speciesId] ?: return@mapNotNull null
        if (s.isSnail) null else "${s.shortName} ×${e.count}"
    }.joinToString(", ")
}

/** Alarm: nastal čas krmení nebo připomínky. */
class FeedAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) = runAsync {
        AppGraph.init(context)
        val dao = AppGraph.dao
        val settings = AppGraph.settings.get()
        val aqId = intent.getLongExtra(FeedScheduler.EXTRA_AQ, 0)
        val aquarium = dao.get(aqId) ?: return@runAsync

        when (intent.action) {
            FeedScheduler.ACTION_DUE -> {
                val ft = dao.feedTime(intent.getLongExtra(FeedScheduler.EXTRA_FT, 0)) ?: return@runAsync
                FeedScheduler.schedule(context, ft)            // naplánovat další den
                FeedScheduler.cancelReminder(context, aqId)    // nové krmení ruší staré připomínky
                val lastFed = dao.lastFed(aqId)
                val recentlyFed = lastFed != null &&
                    System.currentTimeMillis() - lastFed.at < settings.skipIfFedWithinMinutes * 60_000L
                if (!ft.enabled || recentlyFed) return@runAsync
                Notifications.showFeed(context, aquarium, stockSummary(aqId), 0, settings.snoozeMinutes)
            }
            FeedScheduler.ACTION_REMIND -> {
                val attempt = intent.getIntExtra(FeedScheduler.EXTRA_ATTEMPT, 1)
                Notifications.showFeed(context, aquarium, stockSummary(aqId), attempt, settings.snoozeMinutes)
            }
        }
    }
}

/** Tlačítka v notifikaci + smazání notifikace bez reakce. */
class FeedActionReceiver : BroadcastReceiver() {
    companion object {
        const val ACTION_FED = "cz.opicebot.akvarko.FEED_FED"
        const val ACTION_SNOOZE = "cz.opicebot.akvarko.FEED_SNOOZE"
        const val ACTION_DISMISSED = "cz.opicebot.akvarko.FEED_DISMISSED"
    }

    override fun onReceive(context: Context, intent: Intent) = runAsync {
        AppGraph.init(context)
        val dao = AppGraph.dao
        val s = AppGraph.settings.get()
        val aqId = intent.getLongExtra(FeedScheduler.EXTRA_AQ, 0)
        val attempt = intent.getIntExtra(FeedScheduler.EXTRA_ATTEMPT, 0)
        val now = System.currentTimeMillis()

        when (intent.action) {
            ACTION_FED -> FeedScheduler.markFed(context, aqId)

            ACTION_SNOOZE -> {
                dao.insertLog(FeedLog(aquariumId = aqId, action = "SNOOZED"))
                Notifications.cancelFeed(context, aqId)
                val at = FeedScheduler.applyQuietHours(now + s.snoozeMinutes * 60_000L, s)
                FeedScheduler.scheduleReminder(context, aqId, at, attempt + 1)
            }

            ACTION_DISMISSED -> {
                dao.insertLog(FeedLog(aquariumId = aqId, action = "DISMISSED"))
                if (attempt < s.maxRepeats) {
                    val at = FeedScheduler.applyQuietHours(now + s.dismissRepeatMinutes * 60_000L, s)
                    FeedScheduler.scheduleReminder(context, aqId, at, attempt + 1)
                } else {
                    dao.insertLog(FeedLog(aquariumId = aqId, action = "SKIPPED"))
                    cz.opicebot.akvarko.data.TankShare.reportFeed(aqId, "skipped")
                }
            }
        }
    }
}

/** Po restartu / aktualizaci / změně času znovu naplánovat alarmy. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        // přijímač musí být „exported“ kvůli systému – reagujeme jen na systémové události
        if (intent.action !in SYSTEM_ACTIONS) return
        runAsync {
            FeedScheduler.rescheduleAll(context)
            cz.opicebot.akvarko.sync.PollWorker.schedulePeriodic(context)
        }
    }

    private companion object {
        val SYSTEM_ACTIONS = setOf(
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED,
            "android.app.action.SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED",
        )
    }
}
