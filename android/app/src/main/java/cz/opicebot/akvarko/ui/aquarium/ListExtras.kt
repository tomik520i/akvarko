package cz.opicebot.akvarko.ui.aquarium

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

// ---------------------------------------------------------------- série krmení 🔥

/** Kolik dní po sobě bylo nakrmeno. Dnešek se počítá, ale série se nepřeruší, dokud den neskončí. */
internal fun feedStreak(fedAt: List<Long>, today: LocalDate = LocalDate.now()): Int {
    val zone = ZoneId.systemDefault()
    val days = fedAt.mapTo(HashSet()) { Instant.ofEpochMilli(it).atZone(zone).toLocalDate() }
    var d = if (today in days) today else today.minusDays(1)
    var n = 0
    while (d in days) { n++; d = d.minusDays(1) }
    return n
}

internal fun daysCz(n: Int) = when {
    n == 1 -> "den"
    n in 2..4 -> "dny"
    else -> "dní"
}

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
                Text("🔕 Připomínky krmení teď nepřijdou", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Text(
                    "Notifikace pro Akvárko jsou vypnuté. Zapni je, ať rybky nehladoví.",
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
            ) { Text("Zapnout", style = MaterialTheme.typography.labelLarge) }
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

/** Kontrola nové verze – nejvýš jednou za 6 hodin a jen dokud appka běží. */
private object UpdateCheck {
    var checkedAt = 0L
    var info: VersionInfo? = null
}

@Composable
internal fun rememberNewVersion(): VersionInfo? {
    var v by remember { mutableStateOf(UpdateCheck.info) }
    LaunchedEffect(Unit) {
        val now = System.currentTimeMillis()
        if (now - UpdateCheck.checkedAt > 6 * 3600_000L) {
            UpdateCheck.checkedAt = now
            runCatching { AppGraph.api.version() }.getOrNull()?.let { UpdateCheck.info = it }
            v = UpdateCheck.info
        }
    }
    return v?.takeIf { it.versionCode > BuildConfig.VERSION_CODE }
}

@Composable
internal fun UpdateBanner(v: VersionInfo) {
    val context = LocalContext.current
    GlassCard(Modifier.fillMaxWidth(), style = GlassStyle.Light, tint = Color(0x3329B6F6)) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("🆕 Je venku Akvárko ${v.versionName}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                v.changelog.firstOrNull()?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2)
                }
            }
            Spacer(Modifier.width(10.dp))
            GlassButton(
                onClick = { openLink(context, v.apk.ifBlank { BuildConfig.WEB_BASE + "stazeni" }) },
                tint = MaterialTheme.colorScheme.primary,
                height = 44.dp,
                horizontalPadding = 14.dp,
            ) { Text("Stáhnout", style = MaterialTheme.typography.labelLarge) }
        }
    }
}

internal fun openLink(context: Context, url: String) {
    // jen naše vlastní https adresy
    if (!url.startsWith("https://opicebot.cz/")) return
    runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
}
