package cz.opicebot.akvarko.feed

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import cz.opicebot.akvarko.MainActivity
import cz.opicebot.akvarko.R
import cz.opicebot.akvarko.data.ApiMessage
import cz.opicebot.akvarko.data.VersionInfo
import cz.opicebot.akvarko.data.db.Aquarium

object Notifications {
    const val CH_FEED = "feeding"
    const val CH_REPLIES = "replies"
    const val CH_ADMIN = "admin_inbox"
    const val CH_UPDATES = "updates"

    const val EXTRA_OPEN = "open"
    const val OPEN_AQUARIUM = "aquarium"
    const val OPEN_MESSAGES = "messages"
    const val OPEN_ADMIN = "admin"

    private const val ID_REPLY = 50
    private const val ID_ADMIN = 51
    private const val ID_UPDATE = 52

    private const val ACCENT = 0xFF0F7C8C.toInt()

    fun feedNotificationId(aquariumId: Long) = 1000 + aquariumId.toInt()

    fun createChannels(context: Context) {
        val nm = context.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannels(
            listOf(
                NotificationChannel(CH_FEED, "Krmení", NotificationManager.IMPORTANCE_HIGH).apply {
                    description = "Připomínky krmení s tlačítky Nakrmeno a Odložit"
                    enableVibration(true)
                },
                NotificationChannel(CH_REPLIES, "Odpovědi od admina", NotificationManager.IMPORTANCE_HIGH).apply {
                    description = "Když ti admin odpoví na zprávu"
                },
                NotificationChannel(CH_ADMIN, "Admin: nové zprávy", NotificationManager.IMPORTANCE_HIGH).apply {
                    description = "Jen pro admina – někdo napsal do schránky"
                },
                NotificationChannel(CH_UPDATES, "Nové verze", NotificationManager.IMPORTANCE_DEFAULT).apply {
                    description = "Upozornění na novou verzi aplikace"
                },
            )
        )
    }

    fun canNotify(context: Context): Boolean =
        (Build.VERSION.SDK_INT < 33 ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED) &&
            NotificationManagerCompat.from(context).areNotificationsEnabled()

    private fun openAppIntent(context: Context, open: String, aquariumId: Long = 0, requestCode: Int): PendingIntent {
        val i = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(EXTRA_OPEN, open)
            putExtra(FeedScheduler.EXTRA_AQ, aquariumId)
        }
        return PendingIntent.getActivity(context, requestCode, i, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }

    private fun actionIntent(context: Context, action: String, aquariumId: Long, attempt: Int): PendingIntent {
        val i = Intent(context, FeedActionReceiver::class.java).apply {
            this.action = action
            putExtra(FeedScheduler.EXTRA_AQ, aquariumId)
            putExtra(FeedScheduler.EXTRA_ATTEMPT, attempt)
        }
        val code = when (action) {
            FeedActionReceiver.ACTION_FED -> 300_000
            FeedActionReceiver.ACTION_SNOOZE -> 400_000
            else -> 500_000
        } + aquariumId.toInt()
        return PendingIntent.getBroadcast(context, code, i, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }

    @SuppressLint("MissingPermission")
    fun showFeed(context: Context, aquarium: Aquarium, stockSummary: String, attempt: Int, snoozeMinutes: Int) {
        if (!canNotify(context)) return
        val snoozeLabel = if (snoozeMinutes % 60 == 0) "Odložit ${snoozeMinutes / 60} h" else "Odložit $snoozeMinutes min"
        val text = if (stockSummary.isBlank()) "Je čas nakrmit rybičky." else stockSummary
        val b = NotificationCompat.Builder(context, CH_FEED)
            .setSmallIcon(R.drawable.ic_notif)
            .setColor(ACCENT)
            .setContentTitle("🐟 ${aquarium.name}: čas krmení")
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setAutoCancel(false)
            .setContentIntent(openAppIntent(context, OPEN_AQUARIUM, aquarium.id, 600_000 + aquarium.id.toInt()))
            .setDeleteIntent(actionIntent(context, FeedActionReceiver.ACTION_DISMISSED, aquarium.id, attempt))
            .addAction(0, "✅ Nakrmeno", actionIntent(context, FeedActionReceiver.ACTION_FED, aquarium.id, attempt))
            .addAction(0, "⏰ $snoozeLabel", actionIntent(context, FeedActionReceiver.ACTION_SNOOZE, aquarium.id, attempt))
        if (attempt > 0) b.setSubText("Připomínka $attempt")
        NotificationManagerCompat.from(context).notify(feedNotificationId(aquarium.id), b.build())
    }

    fun cancelFeed(context: Context, aquariumId: Long) {
        NotificationManagerCompat.from(context).cancel(feedNotificationId(aquariumId))
    }

    @SuppressLint("MissingPermission")
    fun showReply(context: Context, messages: List<ApiMessage>) {
        if (!canNotify(context) || messages.isEmpty()) return
        val last = messages.last()
        val b = NotificationCompat.Builder(context, CH_REPLIES)
            .setSmallIcon(R.drawable.ic_notif)
            .setColor(ACCENT)
            .setContentTitle(if (messages.size == 1) "💬 Odpověď od admina" else "💬 ${messages.size} nové odpovědi od admina")
            .setContentText(last.body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(last.body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_MESSAGE)
            .setAutoCancel(true)
            .setContentIntent(openAppIntent(context, OPEN_MESSAGES, requestCode = 700_001))
        NotificationManagerCompat.from(context).notify(ID_REPLY, b.build())
    }

    @SuppressLint("MissingPermission")
    fun showAdminInbox(context: Context, messages: List<ApiMessage>, unread: Int) {
        if (!canNotify(context) || messages.isEmpty()) return
        val last = messages.last()
        val title = if (messages.size == 1) "📥 ${last.userName ?: "Nová zpráva"}" else "📥 ${messages.size} nové zprávy ve schránce"
        val style = NotificationCompat.InboxStyle()
        messages.takeLast(5).forEach { style.addLine("${it.userName ?: "?"}: ${it.body.take(80)}") }
        if (unread > 0) style.setSummaryText("Nepřečteno celkem: $unread")
        val b = NotificationCompat.Builder(context, CH_ADMIN)
            .setSmallIcon(R.drawable.ic_notif)
            .setColor(ACCENT)
            .setContentTitle(title)
            .setContentText(last.body)
            .setStyle(if (messages.size == 1) NotificationCompat.BigTextStyle().bigText(last.body) else style)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_MESSAGE)
            .setNumber(unread)
            .setAutoCancel(true)
            .setContentIntent(openAppIntent(context, OPEN_ADMIN, requestCode = 700_002))
        NotificationManagerCompat.from(context).notify(ID_ADMIN, b.build())
    }

    @SuppressLint("MissingPermission")
    fun showUpdate(context: Context, v: VersionInfo, webBase: String) {
        if (!canNotify(context)) return
        val i = Intent(Intent.ACTION_VIEW, Uri.parse(webBase + "stazeni")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        val pi = PendingIntent.getActivity(context, 700_003, i, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val text = v.changelog.take(3).joinToString(" · ").ifBlank { "Klepni pro stažení." }
        val b = NotificationCompat.Builder(context, CH_UPDATES)
            .setSmallIcon(R.drawable.ic_notif)
            .setColor(ACCENT)
            .setContentTitle("⬆ Nová verze Akvárka ${v.versionName}")
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setAutoCancel(true)
            .setContentIntent(pi)
        NotificationManagerCompat.from(context).notify(ID_UPDATE, b.build())
    }
}
