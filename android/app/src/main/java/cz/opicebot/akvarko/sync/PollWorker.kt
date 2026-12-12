package cz.opicebot.akvarko.sync

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import cz.opicebot.akvarko.AppGraph
import cz.opicebot.akvarko.BuildConfig
import cz.opicebot.akvarko.data.TankShare
import cz.opicebot.akvarko.feed.Notifications
import java.util.concurrent.TimeUnit

/**
 * Každých ~15 minut se zeptá serveru na nové zprávy (uživatel i admin) a novou verzi.
 * (Okamžitý push přes Firebase přijde později.)
 */
class PollWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        AppGraph.init(applicationContext)
        return try {
            pollOnce(applicationContext)
            Result.success()
        } catch (e: Exception) {
            if (runAttemptCount < 3) Result.retry() else Result.success()
        }
    }

    companion object {
        private const val PERIODIC = "akv-poll"
        private const val NOW = "akv-poll-now"

        suspend fun pollOnce(context: Context) {
            val api = AppGraph.api
            val store = AppGraph.settings
            api.ensureRegistered()
            val before = store.get()
            val r = api.poll()

            // účet na serveru zmizel (smazaný adminem) -> příště se vytvoří nový
            if (before.userToken != null && r.user == null) {
                store.clearUser()
            }

            // stav účtu (ověření, admin) držet v souladu se serverem: když poll naznačí změnu, načíst me()
            r.user?.let { pu ->
                val changed = (pu.verified != null && pu.verified != before.verified) ||
                    (pu.isAdmin != null && pu.isAdmin != before.isAdmin) ||
                    ((r.admin != null) != before.isAdmin)
                if (changed) runCatching { api.me() }
            }

            r.user?.messages?.takeIf { it.isNotEmpty() }?.let { msgs ->
                if (before.notifyReplies) Notifications.showReply(context, msgs)
                store.setLastUserMsgId(msgs.maxOf { it.id })
            }

            // admin část jen pro účet, který už byl adminem před tímhle pollem (nový admin dostane nejdřív výchozí bod)
            val admin = r.admin?.takeIf { before.isAdmin }
            admin?.messages?.takeIf { it.isNotEmpty() }?.let { msgs ->
                if (before.adminNotify) Notifications.showAdminInbox(context, msgs, admin.unread)
                store.setLastAdminMsgId(msgs.maxOf { it.id })
            }

            // fórum nápadů – při prvním pollu jen nastavit výchozí bod (žádná lavina notifikací)
            r.user?.let { pu ->
                if (before.lastIdeaCommentId < 0) {
                    store.setLastIdeaCommentId(pu.ideaCommentsMax)
                } else if (pu.ideaComments.isNotEmpty()) {
                    if (before.notifyIdeas) Notifications.showIdeaActivity(context, pu.ideaComments)
                    store.setLastIdeaCommentId(pu.ideaComments.maxOf { it.id })
                }
            }
            admin?.let { pa ->
                if (before.lastAdminIdeaId < 0) {
                    store.setLastAdminIdeaId(pa.ideasMax)
                } else if (pa.ideas.isNotEmpty()) {
                    if (before.adminNotify) Notifications.showAdminNewIdeas(context, pa.ideas)
                    store.setLastAdminIdeaId(pa.ideas.maxOf { it.id })
                }
            }

            runCatching { TankShare.onPoll(context, r.tanks, store.get()) }

            r.version?.let { v ->
                if (v.versionCode > BuildConfig.VERSION_CODE && v.versionCode > before.notifiedVersionCode) {
                    Notifications.showUpdate(context, v, BuildConfig.WEB_BASE)
                    store.setNotifiedVersion(v.versionCode)
                }
            }
        }

        private val netConstraint = Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()

        fun schedulePeriodic(context: Context) {
            val req = PeriodicWorkRequestBuilder<PollWorker>(15, TimeUnit.MINUTES)
                .setConstraints(netConstraint)
                .build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(PERIODIC, ExistingPeriodicWorkPolicy.KEEP, req)
        }

        fun runNow(context: Context) {
            val req = OneTimeWorkRequestBuilder<PollWorker>().setConstraints(netConstraint).build()
            WorkManager.getInstance(context).enqueueUniqueWork(NOW, ExistingWorkPolicy.REPLACE, req)
        }
    }
}
