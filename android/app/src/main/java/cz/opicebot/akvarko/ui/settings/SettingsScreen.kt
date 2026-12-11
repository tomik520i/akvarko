package cz.opicebot.akvarko.ui.settings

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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.text.font.FontWeight
import cz.opicebot.akvarko.data.friendly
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cz.opicebot.akvarko.AppGraph
import cz.opicebot.akvarko.BuildConfig
import cz.opicebot.akvarko.data.AppSettings
import cz.opicebot.akvarko.feed.FeedScheduler
import cz.opicebot.akvarko.feed.Notifications
import cz.opicebot.akvarko.sync.PollWorker
import cz.opicebot.akvarko.ui.SectionTitle
import cz.opicebot.akvarko.ui.minuteLabel
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen() {
    val context = LocalContext.current
    val store = AppGraph.settings
    val s by store.flow.collectAsStateWithLifecycle(initialValue = AppSettings())
    val scope = rememberCoroutineScope()
    var updateInfo by remember { mutableStateOf<cz.opicebot.akvarko.data.VersionInfo?>(null) }
    updateInfo?.let { cz.opicebot.akvarko.ui.aquarium.UpdateDialog(it) { updateInfo = null } }

    GlassPage(title = "Nastavení") {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, bottom = LocalNavInset.current + 24.dp)) {
            PermissionsSection()

            SectionTitle("Připomínky krmení")
            SettingCard {
                Text("Tlačítko Odložit odloží o", style = MaterialTheme.typography.bodyMedium)
                Chips(listOf(15, 30, 60, 120, 180), s.snoozeMinutes, ::durationLabel) { scope.launch { store.setSnooze(it) } }
                Spacer(Modifier.height(10.dp))
                Text("Když notifikaci zavřeš bez reakce, připomenout za", style = MaterialTheme.typography.bodyMedium)
                Chips(listOf(30, 60, 120), s.dismissRepeatMinutes, ::durationLabel) { scope.launch { store.setDismissRepeat(it) } }
                Spacer(Modifier.height(10.dp))
                Text("Kolikrát nejvýš připomenout", style = MaterialTheme.typography.bodyMedium)
                Chips(listOf(1, 2, 3, 5), s.maxRepeats, { "${it}×" }) { scope.launch { store.setMaxRepeats(it) } }
                Spacer(Modifier.height(10.dp))
                ToggleRow(
                    "Tichý režim ${minuteLabel(s.quietFrom)}–${minuteLabel(s.quietTo)}",
                    "Připomínky v noci počkají do rána",
                    s.quietEnabled,
                ) { scope.launch { store.setQuiet(it, s.quietFrom, s.quietTo) } }
                ToggleRow(
                    "Nepřipomínat, když už je nakrmeno",
                    "Pokud jsi krmil(a) během posledních 90 minut",
                    s.skipIfFedWithinMinutes > 0,
                ) { scope.launch { store.setSkipIfFed(if (it) 90 else 0) } }
            }

            SectionTitle("Živé pozadí")
            SettingCard {
                ToggleRow(
                    "Rybky v pozadí",
                    "Ťukni do vody a uplavou, podrž prst a nasypeš krmení. V tichých hodinách se v akváriu setmí a rybky zpomalí 🌙. Vypnutím ušetříš trochu baterie.",
                    s.liveBackground,
                ) { scope.launch { store.setLiveBackground(it) } }
                Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                    Column {
                        Text("⭐ ${s.goldenFish}", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                        Text("zlatých rybek chyceno", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Column {
                        Text("🍤 ${s.fedBackground}×", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                        Text("nakrmeno v pozadí", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                Text(
                    "Občas pozadím proplave zlatá rybka – zkus ji chytit ťuknutím!",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }

            AccountSection(s)
            AdminSection(s)

            SectionTitle("Podpoř Akvárko")
            GlassCard(Modifier.fillMaxWidth(), style = GlassStyle.Hero, tint = androidx.compose.ui.graphics.Color(0x22FF5C8A)) {
                Column(Modifier.padding(18.dp)) {
                    Text("❤️ Líbí se ti Akvárko?", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(
                        "Appka je zdarma, bez reklam a bez sledování. Pokud ti dělá radost, můžeš projekt podpořit libovolnou částkou – pomůže to s provozem serveru a dalším vývojem.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 4.dp, bottom = 12.dp),
                    )
                    GlassButton(
                        onClick = { openUrl(context, BuildConfig.SUPPORT_URL) },
                        tint = androidx.compose.ui.graphics.Color(0xFFE91E63),
                    ) { Text("❤️ Podpořit projekt", fontWeight = FontWeight.SemiBold) }
                }
            }

            SectionTitle("O aplikaci")
            SettingCard {
                Text("Akvárko ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})", style = MaterialTheme.typography.bodyLarge)
                Text("Testovací verze · Android ${Build.VERSION.RELEASE}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 8.dp)) {
                    OutlinedButton(onClick = {
                        scope.launch {
                            val v = cz.opicebot.akvarko.ui.aquarium.checkVersionNow()
                            when {
                                v == null -> Toast.makeText(context, "Nepodařilo se zjistit verzi – jsi online?", Toast.LENGTH_SHORT).show()
                                v.versionCode > BuildConfig.VERSION_CODE -> updateInfo = v
                                else -> Toast.makeText(context, "✅ Máš nejnovější verzi ${BuildConfig.VERSION_NAME}", Toast.LENGTH_SHORT).show()
                            }
                        }
                    }) { Text("Zkontrolovat aktualizace") }
                    TextButton(onClick = { openUrl(context, BuildConfig.WEB_BASE) }) { Text("Web") }
                }
                TextButton(onClick = { openUrl(context, BuildConfig.WEB_BASE + "soukromi") }) { Text("Zásady soukromí") }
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

    SectionTitle("Aby připomínky chodily spolehlivě")
    SettingCard {
        if (!notif) PermRow("Notifikace jsou vypnuté", "Bez nich nepřijdou připomínky krmení.") {
            context.startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName))
        }
        if (!exact && Build.VERSION.SDK_INT >= 31) PermRow("Přesné připomínky", "Bez povolení můžou chodit o pár minut později.") {
            context.startActivity(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).setData(Uri.parse("package:${context.packageName}")))
        }
        if (!battery) PermRow("Optimalizace baterie", "Systém může appku uspat a připomínka nepřijde. Doporučeno vypnout.") {
            context.startActivity(Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).setData(Uri.parse("package:${context.packageName}")))
        }
        LaunchedEffect(notif, exact, battery) { if (exact) FeedScheduler.rescheduleAll(context) }
    }
}

@Composable
private fun PermRow(title: String, text: String, onFix: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text("⚠️ $title", style = MaterialTheme.typography.titleSmall)
            Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        TextButton(onClick = { runCatching(onFix) }) { Text("Opravit") }
    }
}

// ---------------------------------------------------------------- účet

@Composable
private fun AccountSection(s: AppSettings) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var renaming by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf(false) }

    SectionTitle("Účet")
    SettingCard {
        Text(s.userName ?: "Účet se vytvoří po připojení k internetu", style = MaterialTheme.typography.titleMedium)
        Text(
            "Anonymní účet – slouží jen pro zprávy adminovi. Akvária jsou uložená v telefonu.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        ToggleRow("Upozornit na odpověď od admina", null, s.notifyReplies) { scope.launch { AppGraph.settings.setNotifyReplies(it) } }
        ToggleRow("Novinky u mých nápadů", "Komentáře a změny stavu ve fóru nápadů", s.notifyIdeas) { scope.launch { AppGraph.settings.setNotifyIdeas(it) } }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { renaming = true }, enabled = s.userToken != null) { Text("Změnit jméno") }
            TextButton(onClick = { deleting = true }, enabled = s.userToken != null) { Text("Smazat účet") }
        }
    }

    if (renaming) {
        var name by remember { mutableStateOf(s.userName ?: "") }
        var err by remember { mutableStateOf<String?>(null) }
        AlertDialog(
            onDismissRequest = { renaming = false },
            title = { Text("Tvoje přezdívka") },
            text = {
                Column {
                    OutlinedTextField(name, { name = it.take(30) }, singleLine = true, label = { Text("3–30 znaků") })
                    err?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    scope.launch {
                        try { AppGraph.api.rename(name.trim()); renaming = false } catch (e: Exception) { err = e.friendly() }
                    }
                }) { Text("Uložit") }
            },
            dismissButton = { TextButton(onClick = { renaming = false }) { Text("Zrušit") } },
        )
    }
    if (deleting) {
        AlertDialog(
            onDismissRequest = { deleting = false },
            title = { Text("Smazat účet?") },
            text = { Text("Smaže se účet na serveru i všechny tvoje zprávy adminovi. Akvária v telefonu zůstanou. Nejde to vrátit.") },
            confirmButton = {
                TextButton(onClick = {
                    deleting = false
                    scope.launch {
                        val ok = runCatching { AppGraph.api.deleteAccount() }.isSuccess
                        Toast.makeText(context, if (ok) "Účet smazán." else "Nepodařilo se – zkus to později.", Toast.LENGTH_SHORT).show()
                    }
                }) { Text("Smazat") }
            },
            dismissButton = { TextButton(onClick = { deleting = false }) { Text("Zrušit") } },
        )
    }
}

// ---------------------------------------------------------------- admin

@Composable
private fun AdminSection(s: AppSettings) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var expanded by remember { mutableStateOf(false) }
    var user by remember { mutableStateOf("") }
    var pass by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var err by remember { mutableStateOf<String?>(null) }

    SectionTitle("Admin")
    SettingCard {
        if (s.adminToken != null) {
            Text("Přihlášen jako ${s.adminName}", style = MaterialTheme.typography.titleMedium)
            ToggleRow(
                "Upozornění na nové zprávy",
                "Telefon cinkne, když někdo napíše. Zprávy se ukládají do schránky i při vypnutí.",
                s.adminNotify,
            ) { scope.launch { AppGraph.settings.setAdminNotify(it) } }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { PollWorker.runNow(context); Toast.makeText(context, "Kontroluji…", Toast.LENGTH_SHORT).show() }) { Text("Zkontrolovat teď") }
                TextButton(onClick = { scope.launch { AppGraph.api.adminLogout() } }) { Text("Odhlásit") }
            }
        } else if (!expanded) {
            TextButton(onClick = { expanded = true }) { Text("Přihlásit se jako admin") }
        } else {
            OutlinedTextField(user, { user = it.trim() }, label = { Text("Jméno") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(
                pass, { pass = it }, label = { Text("Heslo") }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            )
            err?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 8.dp)) {
                Button(enabled = !busy && user.isNotBlank() && pass.isNotBlank(), onClick = {
                    busy = true
                    scope.launch {
                        try {
                            AppGraph.api.adminLogin(user, pass)
                            pass = ""; err = null; expanded = false
                        } catch (e: Exception) {
                            err = e.friendly()
                        } finally {
                            busy = false
                        }
                    }
                }) { Text("Přihlásit") }
                TextButton(onClick = { expanded = false }) { Text("Zrušit") }
            }
        }
    }
}

// ---------------------------------------------------------------- pomocné

@Composable
private fun SettingCard(content: @Composable () -> Unit) {
    GlassCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(18.dp)) { content() }
    }
}

@Composable
private fun ToggleRow(title: String, subtitle: String?, checked: Boolean, onChange: (Boolean) -> Unit) {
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
