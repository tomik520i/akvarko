package cz.opicebot.akvarko.feed

import cz.opicebot.akvarko.i18n.tr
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
import cz.opicebot.akvarko.data.IdeaComment
import cz.opicebot.akvarko.data.Idea
import cz.opicebot.akvarko.data.db.Aquarium

object Notifications {
    const val CH_FEED = "feeding"
    const val CH_REPLIES = "replies"
    const val CH_ADMIN = "admin_inbox"
    const val CH_UPDATES = "updates"
    const val CH_IDEAS = "ideas"
    const val CH_FAMILY = "family"

    const val EXTRA_OPEN = "open"
    const val OPEN_AQUARIUM = "aquarium"
    const val OPEN_MESSAGES = "messages"
    const val OPEN_ADMIN = "admin"
    const val OPEN_IDEA = "idea"

    private const val ID_REPLY = 50
    private const val ID_ADMIN = 51
    private const val ID_UPDATE = 52
    const val ID_IDEAS = 53
    const val ID_ADMIN_IDEAS = 54

    private const val ACCENT = 0xFF0F7C8C.toInt()

    fun feedNotificationId(aquariumId: Long) = 1000 + aquariumId.toInt()

    fun createChannels(context: Context) {
        val nm = context.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannels(
            listOf(
                NotificationChannel(CH_FEED, tr("Krmení", "Feeding"), NotificationManager.IMPORTANCE_HIGH).apply {
                    description = tr("Připomínky krmení s tlačítky Nakrmeno a Odložit", "Feeding reminders with Fed and Snooze buttons")
                    enableVibration(true)
                },
                NotificationChannel(CH_REPLIES, tr("Odpovědi od admina", "Replies from the admin"), NotificationManager.IMPORTANCE_HIGH).apply {
                    description = tr("Když ti admin odpoví na zprávu", "When the admin replies to your message")
                },
                NotificationChannel(CH_ADMIN, tr("Admin: nové zprávy", "Admin: new messages"), NotificationManager.IMPORTANCE_HIGH).apply {
                    description = tr("Jen pro admina – někdo napsal do schránky", "Admin only – someone wrote to the inbox")
                },
                NotificationChannel(CH_UPDATES, tr("Nové verze", "New versions"), NotificationManager.IMPORTANCE_DEFAULT).apply {
                    description = tr("Upozornění na novou verzi aplikace", "Notice about a new app version")
                },
                NotificationChannel(CH_IDEAS, tr("Nápady (komunita)", "Ideas (community)"), NotificationManager.IMPORTANCE_DEFAULT).apply {
                    description = tr("Komentáře a změny stavu u tvých nápadů, pro admina nové nápady", "Comments and status changes on your ideas; new ideas for the admin")
                },
                NotificationChannel(CH_FAMILY, tr("Rodina: krmení", "Family: feeding"), NotificationManager.IMPORTANCE_DEFAULT).apply {
                    description = tr("Když někdo z rodiny nakrmí sdílené akvárium", "When someone in the family feeds a shared aquarium")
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
        val snoozeLabel = tr("Odložit", "Snooze") + if (snoozeMinutes % 60 == 0) " ${snoozeMinutes / 60} h" else " $snoozeMinutes min"
        val text = if (stockSummary.isBlank()) tr("Je čas nakrmit rybičky.", "Time to feed the fish.") else stockSummary
        val b = NotificationCompat.Builder(context, CH_FEED)
            .setSmallIcon(R.drawable.ic_notif)
            .setColor(ACCENT)
            .setContentTitle(tr("${aquarium.name}: čas krmení", "${aquarium.name}: feeding time"))
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setAutoCancel(false)
            .setContentIntent(openAppIntent(context, OPEN_AQUARIUM, aquarium.id, 600_000 + aquarium.id.toInt()))
            .setDeleteIntent(actionIntent(context, FeedActionReceiver.ACTION_DISMISSED, aquarium.id, attempt))
            .addAction(0, tr("Nakrmeno", "Fed"), actionIntent(context, FeedActionReceiver.ACTION_FED, aquarium.id, attempt))
            .addAction(0, snoozeLabel, actionIntent(context, FeedActionReceiver.ACTION_SNOOZE, aquarium.id, attempt))
        if (attempt > 0) b.setSubText(tr("Připomínka $attempt", "Reminder $attempt"))
        NotificationManagerCompat.from(context).notify(feedNotificationId(aquarium.id), b.build())
    }

    fun cancelFeed(context: Context, aquariumId: Long) {
        NotificationManagerCompat.from(context).cancel(feedNotificationId(aquariumId))
    }

    /** „Petr nakrmil Obývák“ – někdo z rodiny nakrmil sdílené akvárium. */
    @SuppressLint("MissingPermission")
    fun showFamilyFed(context: Context, aquarium: Aquarium, who: String) {
        if (!canNotify(context)) return
        val b = NotificationCompat.Builder(context, CH_FAMILY)
            .setSmallIcon(R.drawable.ic_notif)
            .setColor(ACCENT)
            .setContentTitle(tr("$who nakrmil(a) ${aquarium.name}", "$who fed ${aquarium.name}"))
            .setContentText(tr("Připomínka krmení zrušena.", "The feeding reminder was cancelled."))
            .setCategory(NotificationCompat.CATEGORY_SOCIAL)
            .setAutoCancel(true)
            .setContentIntent(openAppIntent(context, OPEN_AQUARIUM, aquarium.id, 600_000 + aquarium.id.toInt()))
        NotificationManagerCompat.from(context).notify(2000 + aquarium.id.toInt(), b.build())
    }

    @SuppressLint("MissingPermission")
    fun showReply(context: Context, messages: List<ApiMessage>) {
        if (!canNotify(context) || messages.isEmpty()) return
        val last = messages.last()
        val b = NotificationCompat.Builder(context, CH_REPLIES)
            .setSmallIcon(R.drawable.ic_notif)
            .setColor(ACCENT)
            .setContentTitle(if (messages.size == 1) tr("Odpověď od admina", "Reply from the admin") else tr("${messages.size} nové odpovědi od admina", "${messages.size} new replies from the admin"))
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
        val title = if (messages.size == 1) (last.userName ?: tr("Nová zpráva", "New message")) else tr("${messages.size} nové zprávy ve schránce", "${messages.size} new messages in the inbox")
        val style = NotificationCompat.InboxStyle()
        messages.takeLast(5).forEach { style.addLine("${it.userName ?: "?"}: ${it.body.take(80)}") }
        if (unread > 0) style.setSummaryText(tr("Nepřečteno celkem: $unread", "Unread in total: $unread"))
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

    /** Novinky u mých nápadů: komentáře ostatních a změny stavu od admina. */
    @SuppressLint("MissingPermission")
    fun showIdeaActivity(context: Context, comments: List<IdeaComment>) {
        if (!canNotify(context) || comments.isEmpty()) return
        val last = comments.last()
        fun line(c: IdeaComment) = if (c.isSystem) c.body else "${if (c.isAdmin) "Admin" else c.author}: ${c.body}"
        val title = if (comments.size == 1) (last.ideaTitle ?: tr("Tvůj nápad", "Your idea")) else tr("${comments.size} novinky u tvých nápadů", "${comments.size} updates on your ideas")
        val style = NotificationCompat.InboxStyle()
        comments.takeLast(5).forEach { style.addLine("${it.ideaTitle?.take(30) ?: ""} – ${line(it).take(80)}") }
        val b = NotificationCompat.Builder(context, CH_IDEAS)
            .setSmallIcon(R.drawable.ic_notif)
            .setColor(ACCENT)
            .setContentTitle(title)
            .setContentText(line(last))
            .setStyle(if (comments.size == 1) NotificationCompat.BigTextStyle().bigText(line(last)) else style)
            .setCategory(NotificationCompat.CATEGORY_SOCIAL)
            .setAutoCancel(true)
            .setContentIntent(openAppIntent(context, OPEN_IDEA, last.ideaId, requestCode = 700_004))
        NotificationManagerCompat.from(context).notify(ID_IDEAS, b.build())
    }

    /** Admin: někdo přidal nový nápad. */
    @SuppressLint("MissingPermission")
    fun showAdminNewIdeas(context: Context, ideas: List<Idea>) {
        if (!canNotify(context) || ideas.isEmpty()) return
        val last = ideas.last()
        val title = if (ideas.size == 1) tr("Nový nápad: ${last.title}", "New idea: ${last.title}") else tr("${ideas.size} nové nápady", "${ideas.size} new ideas")
        val style = NotificationCompat.InboxStyle()
        ideas.takeLast(5).forEach { style.addLine("${it.author}: ${it.title}") }
        val b = NotificationCompat.Builder(context, CH_IDEAS)
            .setSmallIcon(R.drawable.ic_notif)
            .setColor(ACCENT)
            .setContentTitle(title)
            .setContentText(if (ideas.size == 1) "${last.author}: ${last.body.ifBlank { last.title }}" else ideas.joinToString(" · ") { it.title })
            .setStyle(if (ideas.size == 1) NotificationCompat.BigTextStyle().bigText(last.body.ifBlank { last.title }) else style)
            .setCategory(NotificationCompat.CATEGORY_SOCIAL)
            .setAutoCancel(true)
            .setContentIntent(openAppIntent(context, OPEN_IDEA, last.id, requestCode = 700_005))
        NotificationManagerCompat.from(context).notify(ID_ADMIN_IDEAS, b.build())
    }

    @SuppressLint("MissingPermission")
    fun showUpdate(context: Context, v: VersionInfo, webBase: String) {
        if (!canNotify(context)) return
        val i = Intent(Intent.ACTION_VIEW, Uri.parse(webBase + "stazeni#stahnout")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        val pi = PendingIntent.getActivity(context, 700_003, i, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val text = v.notes.take(3).joinToString(" · ").ifBlank { tr("Klepni pro stažení.", "Tap to download.") }
        val b = NotificationCompat.Builder(context, CH_UPDATES)
            .setSmallIcon(R.drawable.ic_notif)
            .setColor(ACCENT)
            .setContentTitle(tr("Nová verze Akvárka ${v.versionName}", "New Aquarko version ${v.versionName}"))
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setAutoCancel(true)
            .setContentIntent(pi)
        NotificationManagerCompat.from(context).notify(ID_UPDATE, b.build())
    }
}
