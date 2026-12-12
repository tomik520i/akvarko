package cz.opicebot.akvarko.ui.settings

import androidx.compose.material.icons.rounded.SportsEsports
import cz.opicebot.akvarko.i18n.tr
import cz.opicebot.akvarko.ui.IconLine
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Icon
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.text.font.FontWeight
import cz.opicebot.akvarko.ui.glass.GlassButton
import cz.opicebot.akvarko.ui.glass.GlassCard
import cz.opicebot.akvarko.ui.glass.GlassIconButton
import cz.opicebot.akvarko.ui.glass.GlassPage
import cz.opicebot.akvarko.ui.glass.GlassSegmented
import cz.opicebot.akvarko.ui.glass.GlassStyle
import cz.opicebot.akvarko.ui.glass.LocalNavInset
import cz.opicebot.akvarko.ui.glass.OnOcean
import cz.opicebot.akvarko.ui.glass.OnOceanMuted
import cz.opicebot.akvarko.ui.glass.glass
import cz.opicebot.akvarko.ui.glass.glassSurfaceColor
import cz.opicebot.akvarko.ui.glass.LocalBackdrop
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cz.opicebot.akvarko.AppGraph
import cz.opicebot.akvarko.BuildConfig
import cz.opicebot.akvarko.data.AppSettings
import cz.opicebot.akvarko.feed.FeedScheduler
import cz.opicebot.akvarko.feed.Notifications
import cz.opicebot.akvarko.ui.SectionTitle
import cz.opicebot.akvarko.ui.minuteLabel
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(onPlay: () -> Unit = {}, onGuide: () -> Unit = {}) {
    val context = LocalContext.current
    val store = AppGraph.settings
    val s by store.flow.collectAsStateWithLifecycle(initialValue = AppSettings())
    val scope = rememberCoroutineScope()
    var updateInfo by remember { mutableStateOf<cz.opicebot.akvarko.data.VersionInfo?>(null) }
    updateInfo?.let { cz.opicebot.akvarko.ui.aquarium.UpdateDialog(it) { updateInfo = null } }
    RefreshAccountOnResume() // stav účtu (např. po kliknutí na ověřovací odkaz v e-mailu)

    GlassPage(title = tr("Nastavení", "Settings")) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, bottom = LocalNavInset.current + 24.dp)) {
            PermissionsSection()

            LanguageSection(s)

            SectionTitle(tr("O akváriích", "About aquariums"))
            GlassCard(Modifier.fillMaxWidth(), onClick = onGuide, style = GlassStyle.Light) {
                Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.MenuBook, null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(tr("Průvodce pro začátečníky", "Beginner's guide"), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Text(tr("Typy vody, tipy do začátku a osvědčené kombinace ryb.", "Water types, starter tips and proven fish combinations."), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }

            SectionTitle(tr("Připomínky krmení", "Feeding reminders"))
            SettingCard {
                Text(tr("Tlačítko Odložit odloží o", "The Snooze button delays by"), style = MaterialTheme.typography.bodyMedium)
                Chips(listOf(15, 30, 60, 120, 180), s.snoozeMinutes, ::durationLabel) { scope.launch { store.setSnooze(it) } }
                Spacer(Modifier.height(10.dp))
                Text(tr("Když notifikaci zavřeš bez reakce, připomenout za", "If you dismiss the notification, remind again in"), style = MaterialTheme.typography.bodyMedium)
                Chips(listOf(30, 60, 120), s.dismissRepeatMinutes, ::durationLabel) { scope.launch { store.setDismissRepeat(it) } }
                Spacer(Modifier.height(10.dp))
                Text(tr("Kolikrát nejvýš připomenout", "Remind at most"), style = MaterialTheme.typography.bodyMedium)
                Chips(listOf(1, 2, 3, 5), s.maxRepeats, { "${it}×" }) { scope.launch { store.setMaxRepeats(it) } }
                Spacer(Modifier.height(10.dp))
                ToggleRow(
                    tr("Tichý režim ", "Quiet hours ") + "${minuteLabel(s.quietFrom)}–${minuteLabel(s.quietTo)}",
                    tr("Připomínky v noci počkají do rána", "Night reminders wait until morning"),
                    s.quietEnabled,
                ) { scope.launch { store.setQuiet(it, s.quietFrom, s.quietTo) } }
                ToggleRow(
                    tr("Nepřipomínat, když už je nakrmeno", "Skip if already fed"),
                    tr("Pokud jsi krmil(a) během posledních 90 minut", "If you fed in the last 90 minutes"),
                    s.skipIfFedWithinMinutes > 0,
                ) { scope.launch { store.setSkipIfFed(if (it) 90 else 0) } }
            }

            SectionTitle(tr("Živé pozadí", "Live background"))
            SettingCard {
                ToggleRow(
                    tr("Rybky v pozadí", "Fish in the background"),
                    tr(
                        "Ťukni do vody a uplavou, podrž prst a nasypeš krmení. V tichých hodinách se v akváriu setmí a rybky zpomalí. Vypnutím ušetříš trochu baterie.",
                        "Tap the water and they swim away, hold your finger to drop food. During quiet hours the tank gets dark and the fish slow down. Turning it off saves a bit of battery.",
                    ),
                    s.liveBackground,
                ) { scope.launch { store.setLiveBackground(it) } }
                Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                    Column {
                        IconLine(Icons.Rounded.Star, "${s.goldenFish}", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, tint = androidx.compose.ui.graphics.Color(0xFFFFC107))
                        Text(tr("zlatých rybek chyceno", "golden fish caught"), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Column {
                        IconLine(Icons.Rounded.Restaurant, "${s.fedBackground}×", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, tint = MaterialTheme.colorScheme.primary)
                        Text(tr("nakrmeno v pozadí", "fed in the background"), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                Text(
                    tr("Občas pozadím proplave zlatá rybka – zkus ji chytit ťuknutím!", "Now and then a golden fish swims by – tap to catch it!"),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 8.dp),
                )
                GlassButton(onClick = onPlay, modifier = Modifier.padding(top = 12.dp)) {
                    Icon(Icons.Rounded.SportsEsports, null)
                    Text(tr("Jen pozadí – hrát si", "Background only – play"))
                }
            }

            AccountSection(s)
            CommunitySection(s)

            SectionTitle(tr("Podpoř Akvárko", "Support Aquarko"))
            GlassCard(Modifier.fillMaxWidth(), style = GlassStyle.Hero, tint = androidx.compose.ui.graphics.Color(0x22FF5C8A)) {
                Column(Modifier.padding(18.dp)) {
                    IconLine(Icons.Rounded.Favorite, tr("Líbí se ti Akvárko?", "Do you like Aquarko?"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, tint = androidx.compose.ui.graphics.Color(0xFFE91E63))
                    Text(
                        tr("Appka je zdarma, bez reklam a bez sledování. Pokud ti dělá radost, můžeš projekt podpořit libovolnou částkou – pomůže to s provozem serveru a dalším vývojem.", "The app is free, with no ads and no tracking. If you enjoy it, you can support the project with any amount – it helps pay for the server and further development."),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 4.dp, bottom = 12.dp),
                    )
                    GlassButton(
                        onClick = { openUrl(context, BuildConfig.SUPPORT_URL) },
                        tint = androidx.compose.ui.graphics.Color(0xFFE91E63),
                    ) { Icon(Icons.Rounded.Favorite, null); Text(tr("Podpořit projekt", "Support the project"), fontWeight = FontWeight.SemiBold) }
                }
            }

            SectionTitle(tr("O aplikaci", "About"))
            SettingCard {
                Text(tr("Akvárko", "Aquarko") + " ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})", style = MaterialTheme.typography.bodyLarge)
                Text(tr("Testovací verze", "Beta") + " · Android ${Build.VERSION.RELEASE}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 8.dp)) {
                    OutlinedButton(onClick = {
                        scope.launch {
                            val v = cz.opicebot.akvarko.ui.aquarium.checkVersionNow()
                            when {
                                v == null -> Toast.makeText(context, tr("Nepodařilo se zjistit verzi – jsi online?", "Couldn’t check the version – are you online?"), Toast.LENGTH_SHORT).show()
                                v.versionCode > BuildConfig.VERSION_CODE -> updateInfo = v
                                else -> Toast.makeText(context, tr("Máš nejnovější verzi ", "You have the latest version ") + BuildConfig.VERSION_NAME, Toast.LENGTH_SHORT).show()
                            }
                        }
                    }) { Text(tr("Zkontrolovat aktualizace", "Check for updates")) }
                    TextButton(onClick = { openUrl(context, BuildConfig.WEB_BASE) }) { Text("Web") }
                }
                TextButton(onClick = { openUrl(context, BuildConfig.WEB_BASE + "soukromi") }) { Text(tr("Zásady soukromí", "Privacy policy")) }
            }
            Spacer(Modifier.height(32.dp))
        }
    }
}

// ---------------------------------------------------------------- oprávnění

@SuppressLint("BatteryLife")
@Composable
private fun PermissionsSection() {
    val context = LocalContext.current
    var tick by remember { mutableIntStateOf(0) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { tick++ }

    val notif = remember(tick) { Notifications.canNotify(context) }
    val exact = remember(tick) { FeedScheduler.canExact(context) }
    val battery = remember(tick) {
        context.getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(context.packageName)
    }
    if (notif && exact && battery) return

    SectionTitle(tr("Aby připomínky chodily spolehlivě", "For reliable reminders"))
    SettingCard {
        if (!notif) PermRow(tr("Notifikace jsou vypnuté", "Notifications are off"), tr("Bez nich nepřijdou připomínky krmení.", "Without them, feeding reminders won’t arrive.")) {
            context.startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName))
        }
        if (!exact && Build.VERSION.SDK_INT >= 31) PermRow(tr("Přesné připomínky", "Exact reminders"), tr("Bez povolení můžou chodit o pár minut později.", "Without permission they may arrive a few minutes late.")) {
            context.startActivity(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).setData(Uri.parse("package:${context.packageName}")))
        }
        if (!battery) PermRow(tr("Optimalizace baterie", "Battery optimisation"), tr("Systém může appku uspat a připomínka nepřijde. Doporučeno vypnout.", "The system may put the app to sleep and the reminder won’t come. Turning it off is recommended.")) {
            context.startActivity(Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).setData(Uri.parse("package:${context.packageName}")))
        }
        LaunchedEffect(notif, exact, battery) { if (exact) FeedScheduler.rescheduleAll(context) }
    }
}

@Composable
private fun PermRow(title: String, text: String, onFix: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            IconLine(Icons.Rounded.Warning, title, style = MaterialTheme.typography.titleSmall, tint = cz.opicebot.akvarko.ui.WarnColor)
            Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        TextButton(onClick = { runCatching(onFix) }) { Text(tr("Opravit", "Fix")) }
    }
}

// ---------------------------------------------------------------- pomocné

@Composable
internal fun SettingCard(content: @Composable () -> Unit) {
    GlassCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(18.dp)) { content() }
    }
}

@Composable
internal fun ToggleRow(title: String, subtitle: String?, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            subtitle?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
        Switch(checked, onChange)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Chips(values: List<Int>, selected: Int, label: (Int) -> String, onSelect: (Int) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        values.forEach { v -> FilterChip(v == selected, { onSelect(v) }, label = { Text(label(v)) }) }
    }
}

private fun durationLabel(min: Int): String = if (min >= 60 && min % 60 == 0) "${min / 60} h" else "$min min"

private fun openUrl(context: Context, url: String) {
    runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
}
