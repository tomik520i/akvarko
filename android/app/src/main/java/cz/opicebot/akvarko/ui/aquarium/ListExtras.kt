package cz.opicebot.akvarko.ui.aquarium

import cz.opicebot.akvarko.ui.IconLine
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.NewReleases
import androidx.compose.material.icons.rounded.Download
import cz.opicebot.akvarko.i18n.plural
import cz.opicebot.akvarko.i18n.tr
import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import cz.opicebot.akvarko.AppGraph
import cz.opicebot.akvarko.BuildConfig
import cz.opicebot.akvarko.data.VersionInfo
import cz.opicebot.akvarko.feed.Notifications
import cz.opicebot.akvarko.ui.glass.GlassButton
import cz.opicebot.akvarko.ui.glass.GlassCard
import cz.opicebot.akvarko.ui.glass.GlassStyle
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

// ---------------------------------------------------------------- série krmení

/** Kolik dní po sobě bylo nakrmeno. Dnešek se počítá, ale série se nepřeruší, dokud den neskončí. */
internal fun feedStreak(fedAt: List<Long>, today: LocalDate = LocalDate.now()): Int {
    val zone = ZoneId.systemDefault()
    val days = fedAt.mapTo(HashSet()) { Instant.ofEpochMilli(it).atZone(zone).toLocalDate() }
    var d = if (today in days) today else today.minusDays(1)
    var n = 0
    while (d in days) { n++; d = d.minusDays(1) }
    return n
}

internal fun daysCz(n: Int) = plural(n, "den", "dny", "dní", "day", "days")

internal val STREAK_MILESTONES = setOf(3, 7, 14, 21, 30, 50, 75, 100, 150, 200, 365)

// ---------------------------------------------------------------- upozornění nahoře v seznamu

/** Jsou notifikace povolené? Přepočítá se při každém návratu do appky. */
@Composable
internal fun rememberCanNotify(): Pair<Boolean, () -> Unit> {
    val context = LocalContext.current
    var tick by remember { mutableIntStateOf(0) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { tick++ }
    return remember(tick) { Notifications.canNotify(context) } to { tick++ }
}

@Composable
internal fun NotificationsOffBanner(onChanged: () -> Unit) {
    val context = LocalContext.current
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) onChanged() else openNotificationSettings(context)
    }
    GlassCard(Modifier.fillMaxWidth(), style = GlassStyle.Light, tint = Color(0x40FFB74D)) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                IconLine(Icons.Rounded.NotificationsOff, tr("Připomínky krmení teď nepřijdou", "Feeding reminders won’t arrive now"), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Text(
                    tr("Notifikace pro Akvárko jsou vypnuté. Zapni je, ať rybky nehladoví.", "Notifications for Aquarko are off. Turn them on so your fish don’t go hungry."),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.width(10.dp))
            GlassButton(
                onClick = {
                    val granted = Build.VERSION.SDK_INT < 33 ||
                        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
                    if (!granted) launcher.launch(Manifest.permission.POST_NOTIFICATIONS) else openNotificationSettings(context)
                },
                tint = MaterialTheme.colorScheme.primary,
                height = 44.dp,
                horizontalPadding = 14.dp,
            ) { Text(tr("Zapnout", "Turn on"), style = MaterialTheme.typography.labelLarge) }
        }
    }
}

private fun openNotificationSettings(context: Context) {
    runCatching {
        context.startActivity(
            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        )
    }
}

/**
 * Kontrola nové verze při zapnutí appky a při návratu do ní (nejvýš jednou za hodinu).
 * Na pozadí hlídá verzi navíc PollWorker (~každých 15 min) a pošle notifikaci.
 */
private object UpdateCheck {
    var checkedAt = 0L
    var info: VersionInfo? = null
}

@Composable
internal fun rememberNewVersion(): VersionInfo? {
    var v by remember { mutableStateOf(UpdateCheck.info) }
    var tick by remember { mutableIntStateOf(0) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { tick++ }
    LaunchedEffect(tick) {
        val now = System.currentTimeMillis()
        if (now - UpdateCheck.checkedAt > 3600_000L) {
            UpdateCheck.checkedAt = now
            runCatching { AppGraph.api.version() }.getOrNull()?.let { UpdateCheck.info = it }
        }
        v = UpdateCheck.info
    }
    return v?.takeIf { it.versionCode > BuildConfig.VERSION_CODE }
}

/** Ručně z Nastavení: vrátí info o verzi (nebo null, když se nepodařilo spojit). */
internal suspend fun checkVersionNow(): VersionInfo? =
    runCatching { AppGraph.api.version() }.getOrNull()?.also {
        UpdateCheck.info = it
        UpdateCheck.checkedAt = System.currentTimeMillis()
    }

internal fun downloadUrl(v: VersionInfo) = v.apk.ifBlank { BuildConfig.WEB_BASE + "stazeni#stahnout" }

/** Okno „Co je nového“ s tlačítkem, které rovnou stáhne APK. */
@Composable
internal fun UpdateDialog(v: VersionInfo, onDismiss: () -> Unit) {
    val context = LocalContext.current
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDismiss,
        title = { IconLine(Icons.Rounded.NewReleases, "Akvárko ${v.versionName}", style = MaterialTheme.typography.headlineSmall) },
        text = {
            Column {
                Text(
                    listOfNotNull(
                        tr("Máš ${BuildConfig.VERSION_NAME}", "You have ${BuildConfig.VERSION_NAME}"),
                        v.date.ifBlank { null }?.let { tr("vydáno $it", "released $it") },
                        if (v.sizeMb > 0) "${v.sizeMb} MB" else null,
                    ).joinToString(" · "),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (v.notes.isNotEmpty()) {
                    Text(tr("Co je nového:", "What’s new:"), style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 12.dp, bottom = 4.dp))
                    v.notes.forEach { Text("• $it", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(vertical = 2.dp)) }
                }
                Text(
                    tr("Po stažení soubor otevři a potvrď instalaci – aktualizace se nainstaluje přes starou verzi, akvária zůstanou.", "After downloading, open the file and confirm the install – the update installs over the old version and your aquariums stay."),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 12.dp),
                )
            }
        },
        confirmButton = {
            androidx.compose.material3.TextButton(onClick = { openLink(context, downloadUrl(v)); onDismiss() }) { IconLine(Icons.Rounded.Download, tr("Stáhnout", "Download"), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary) }
        },
        dismissButton = {
            Row {
                androidx.compose.material3.TextButton(onClick = { openLink(context, BuildConfig.WEB_BASE + "stazeni#stahnout"); onDismiss() }) { Text(tr("Návod", "Guide")) }
                androidx.compose.material3.TextButton(onClick = onDismiss) { Text(tr("Později", "Later")) }
            }
        },
    )
}

@Composable
internal fun UpdateBanner(v: VersionInfo) {
    var showDialog by remember { mutableStateOf(false) }
    if (showDialog) UpdateDialog(v) { showDialog = false }
    GlassCard(Modifier.fillMaxWidth(), onClick = { showDialog = true }, style = GlassStyle.Light, tint = Color(0x3329B6F6)) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                IconLine(Icons.Rounded.NewReleases, tr("Je venku Akvárko ${v.versionName}", "Aquarko ${v.versionName} is out"), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                v.notes.firstOrNull()?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2)
                }
            }
            Spacer(Modifier.width(10.dp))
            GlassButton(
                onClick = { showDialog = true },
                tint = MaterialTheme.colorScheme.primary,
                height = 44.dp,
                horizontalPadding = 14.dp,
            ) { Text(tr("Stáhnout", "Download"), style = MaterialTheme.typography.labelLarge) }
        }
    }
}

internal fun openLink(context: Context, url: String) {
    // jen naše vlastní https adresy
    if (!url.startsWith("https://opicebot.cz/")) return
    runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
}
