package cz.opicebot.akvarko.feed

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import cz.opicebot.akvarko.AppGraph
import cz.opicebot.akvarko.data.AppSettings
import cz.opicebot.akvarko.data.db.FeedLog
import cz.opicebot.akvarko.data.db.FeedTime
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

/** Plánování připomínek krmení přes AlarmManager. */
object FeedScheduler {
    const val EXTRA_AQ = "aquariumId"
    const val EXTRA_FT = "feedTimeId"
    const val EXTRA_ATTEMPT = "attempt"

    const val ACTION_DUE = "cz.opicebot.akvarko.FEED_DUE"
    const val ACTION_REMIND = "cz.opicebot.akvarko.FEED_REMIND"

    private fun dueCode(feedTimeId: Long) = 100_000 + feedTimeId.toInt()
    private fun remindCode(aquariumId: Long) = 200_000 + aquariumId.toInt()

    fun canExact(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < 31) return true
        return context.getSystemService(AlarmManager::class.java).canScheduleExactAlarms()
    }

    /** Další čas spuštění podle dnů v týdnu (bit 0 = pondělí). */
    fun nextTrigger(ft: FeedTime, now: ZonedDateTime = ZonedDateTime.now()): ZonedDateTime? {
        if (!ft.enabled) return null
        val time = LocalTime.of(ft.minuteOfDay / 60, ft.minuteOfDay % 60)
        if (ft.everyDays >= 2) {
            // režim „každých N dní“: daysMask se ignoruje; anchorDay = nejbližší den krmení, dřív se nepřipomíná
            val n = ft.everyDays.toLong()
            val start = maxOf(now.toLocalDate().toEpochDay(), ft.anchorDay)
            for (d in 0..ft.everyDays + 1) {
                val day = start + d
                if (Math.floorMod(day - ft.anchorDay, n) != 0L) continue
                val candidate = ZonedDateTime.of(LocalDate.ofEpochDay(day), time, now.zone)
                if (candidate.isAfter(now)) return candidate
            }
            return null
        }
        if (ft.daysMask and FeedTime.ALL_DAYS == 0) return null
        for (d in 0..7) {
            val date: LocalDate = now.toLocalDate().plusDays(d.toLong())
            val bit = date.dayOfWeek.value - 1
            if (ft.daysMask and (1 shl bit) == 0) continue
            val candidate = ZonedDateTime.of(date, time, now.zone)
            if (candidate.isAfter(now)) return candidate
        }
        return null
    }

    private fun setAlarm(context: Context, atMillis: Long, pi: PendingIntent) {
        val am = context.getSystemService(AlarmManager::class.java)
        try {
            if (canExact(context)) {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, atMillis, pi)
            } else {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, atMillis, pi)
            }
        } catch (_: SecurityException) {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, atMillis, pi)
        }
    }

    private fun duePending(context: Context, ft: FeedTime, flags: Int): PendingIntent? {
        val i = Intent(context, FeedAlarmReceiver::class.java).apply {
            action = ACTION_DUE
            putExtra(EXTRA_FT, ft.id)
            putExtra(EXTRA_AQ, ft.aquariumId)
        }
        return PendingIntent.getBroadcast(context, dueCode(ft.id), i, flags or PendingIntent.FLAG_IMMUTABLE)
    }

    fun schedule(context: Context, ft: FeedTime) {
        val next = nextTrigger(ft)
        if (next == null) {
            cancel(context, ft)
            return
        }
        val pi = duePending(context, ft, PendingIntent.FLAG_UPDATE_CURRENT) ?: return
        setAlarm(context, next.toInstant().toEpochMilli(), pi)
    }

    fun cancel(context: Context, ft: FeedTime) {
        duePending(context, ft, PendingIntent.FLAG_NO_CREATE)?.let {
            context.getSystemService(AlarmManager::class.java).cancel(it)
            it.cancel()
        }
    }

    suspend fun rescheduleAll(context: Context) {
        AppGraph.init(context)
        for (ft in AppGraph.dao.allFeedTimes()) schedule(context, ft)
    }

    // ----------------------------------------------------------- připomínky (odložení / smazání)

    private fun remindPending(context: Context, aquariumId: Long, attempt: Int, flags: Int): PendingIntent? {
        val i = Intent(context, FeedAlarmReceiver::class.java).apply {
            action = ACTION_REMIND
            putExtra(EXTRA_AQ, aquariumId)
            putExtra(EXTRA_ATTEMPT, attempt)
        }
        return PendingIntent.getBroadcast(context, remindCode(aquariumId), i, flags or PendingIntent.FLAG_IMMUTABLE)
    }

    fun scheduleReminder(context: Context, aquariumId: Long, atMillis: Long, attempt: Int) {
        val pi = remindPending(context, aquariumId, attempt, PendingIntent.FLAG_UPDATE_CURRENT) ?: return
        setAlarm(context, atMillis, pi)
    }

    fun cancelReminder(context: Context, aquariumId: Long) {
        remindPending(context, aquariumId, 0, PendingIntent.FLAG_NO_CREATE)?.let {
            context.getSystemService(AlarmManager::class.java).cancel(it)
            it.cancel()
        }
    }

    /** Posune čas mimo tiché hodiny (např. 22:00–7:00 → 7:00). */
    fun applyQuietHours(atMillis: Long, s: AppSettings): Long {
        if (!s.quietEnabled || s.quietFrom == s.quietTo) return atMillis
        val zone = ZoneId.systemDefault()
        val at = Instant.ofEpochMilli(atMillis).atZone(zone)
        val m = at.hour * 60 + at.minute
        val inQuiet = if (s.quietFrom < s.quietTo) m in s.quietFrom until s.quietTo else (m >= s.quietFrom || m < s.quietTo)
        if (!inQuiet) return atMillis
        var end = at.toLocalDate().atTime(s.quietTo / 60, s.quietTo % 60).atZone(zone)
        if (!end.isAfter(at)) end = end.plusDays(1)
        return end.toInstant().toEpochMilli()
    }

    /** „Nakrmeno“ – z notifikace i z appky. */
    suspend fun markFed(context: Context, aquariumId: Long) {
        AppGraph.init(context)
        AppGraph.dao.insertLog(FeedLog(aquariumId = aquariumId, action = "FED"))
        cancelReminder(context, aquariumId)
        Notifications.cancelFeed(context, aquariumId)
        // intervalové časy: krmil jsem dnes → další krmení až za N dní (ne ještě dnes večer)
        val shifted = AppGraph.dao.feedTimes(aquariumId).filter { it.everyDays >= 2 }
        if (shifted.isNotEmpty()) {
            val today = LocalDate.now().toEpochDay()
            for (ft in shifted) {
                val upd = ft.copy(anchorDay = today + ft.everyDays)
                AppGraph.dao.updateFeedTime(upd)
                schedule(context, upd)
            }
            cz.opicebot.akvarko.data.TankShare.localChanged(context, aquariumId)
        }
        cz.opicebot.akvarko.data.TankShare.reportFeed(aquariumId, "fed")
    }
}
