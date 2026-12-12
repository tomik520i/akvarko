package cz.opicebot.akvarko.ui.aquarium

import cz.opicebot.akvarko.i18n.tr
import cz.opicebot.akvarko.ui.IconLine
import cz.opicebot.akvarko.ui.icon
import cz.opicebot.akvarko.ui.community.TankCommunitySection
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Snooze
import androidx.compose.material.icons.rounded.NotificationsPaused
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.Circle
import androidx.compose.material.icons.rounded.Thermostat
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material.icons.rounded.Scale
import androidx.compose.material.icons.rounded.ChildCare
import androidx.compose.material.icons.rounded.Spa
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.text.style.TextAlign
import cz.opicebot.akvarko.compat.FeedPlan
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.compose.runtime.mutableIntStateOf
import cz.opicebot.akvarko.ui.WarnColor
import cz.opicebot.akvarko.ui.glass.GlassButton
import cz.opicebot.akvarko.ui.glass.GlassCard
import cz.opicebot.akvarko.ui.glass.GlassIconButton
import cz.opicebot.akvarko.ui.glass.GlassPage
import cz.opicebot.akvarko.ui.glass.GlassSegmented
import cz.opicebot.akvarko.ui.glass.GlassStyle
import cz.opicebot.akvarko.ui.glass.LocalNavInset
import cz.opicebot.akvarko.ui.glass.OnOcean
import cz.opicebot.akvarko.ui.glass.OnOceanMuted
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cz.opicebot.akvarko.AppGraph
import cz.opicebot.akvarko.compat.Compatibility
import cz.opicebot.akvarko.compat.Issue
import cz.opicebot.akvarko.compat.Level
import cz.opicebot.akvarko.compat.Report
import cz.opicebot.akvarko.compat.StockItem
import cz.opicebot.akvarko.data.AquariumActions
import cz.opicebot.akvarko.data.Species
import cz.opicebot.akvarko.data.db.Aquarium
import cz.opicebot.akvarko.ai.AskAiContext
import cz.opicebot.akvarko.ai.AskIntent
import cz.opicebot.akvarko.data.WaterType
import cz.opicebot.akvarko.ui.ai.AskAiButton
import cz.opicebot.akvarko.ui.ai.AskAiChip
import cz.opicebot.akvarko.data.db.FeedLog
import cz.opicebot.akvarko.data.db.FeedTime
import cz.opicebot.akvarko.data.db.StockEntry
import cz.opicebot.akvarko.feed.FeedScheduler
import cz.opicebot.akvarko.ui.DAY_LABELS
import cz.opicebot.akvarko.ui.LevelDot
import cz.opicebot.akvarko.ui.SectionTitle
import cz.opicebot.akvarko.ui.agoLabel
import cz.opicebot.akvarko.ui.color
import cz.opicebot.akvarko.ui.dayTimeLabel
import cz.opicebot.akvarko.ui.label
import cz.opicebot.akvarko.ui.millisLabel
import cz.opicebot.akvarko.ui.minuteLabel
import cz.opicebot.akvarko.ui.pieces
import cz.opicebot.akvarko.ui.species.SpeciesImage
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AquariumDetailScreen(aquariumId: Long, onBack: () -> Unit, onAddFish: () -> Unit, onOpenSpecies: (String) -> Unit, onOpenGuide: () -> Unit = {}) {
    val dao = AppGraph.dao
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val aquarium by dao.observe(aquariumId).collectAsStateWithLifecycle(initialValue = null)
    val stock by dao.observeStock(aquariumId).collectAsStateWithLifecycle(initialValue = emptyList())
    val feedTimes by dao.observeFeedTimes(aquariumId).collectAsStateWithLifecycle(initialValue = emptyList())
    val log by dao.observeLog(aquariumId).collectAsStateWithLifecycle(initialValue = emptyList())
    var tab by rememberSaveable { mutableStateOf(0) }
    var editing by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }

    val a = aquarium
    val items = AquariumActions.stockItems(stock)
    val report = remember(a, stock) { a?.let { Compatibility.analyze(it.volumeL, it.targetTemp, items, it.waterType) } }

    var feedSignal by remember { mutableIntStateOf(0) }
    GlassPage(
        title = a?.name ?: "",
        onBack = onBack,
        backIcon = Icons.AutoMirrored.Filled.ArrowBack,
        actions = {
            GlassIconButton(Icons.Default.Edit, tr("Upravit", "Edit"), { editing = true })
            GlassIconButton(Icons.Default.Delete, tr("Smazat", "Delete"), { confirmDelete = true })
        },
    ) {
        if (a == null || report == null) return@GlassPage
        HeaderCard(a, report, items, log.firstOrNull { it.action == "FED" }, feedSignal) {
            feedSignal++
            scope.launch { FeedScheduler.markFed(context, a.id) }
        }
        GlassSegmented(
            listOf(tr("Osádka", "Stock"), tr("Krmení", "Feeding"), tr("Kompatibilita", "Compatibility")), tab, { tab = it },
            Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
        )
        when (tab) {
            0 -> StockTab(a, stock, feedTimes, onAddFish, onOpenSpecies, { e, j -> scope.launch { AquariumActions.setStage(e, j) } }) { e, c -> scope.launch { AquariumActions.setCount(e, c) } }
            1 -> FeedTab(a, feedTimes, log, items)
            2 -> CompatTab(a, report, items, onOpenSpecies)
        }
    }

    if (editing && a != null) {
        AquariumDialog(a, onDismiss = { editing = false }, onOpenGuide = { editing = false; onOpenGuide() }) { name, vol, type, temp ->
            editing = false
            scope.launch { AquariumActions.update(a.copy(name = name, volumeL = vol, waterType = type, targetTemp = temp)) }
        }
    }
    if (confirmDelete && a != null) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text(tr("Smazat akvárium?", "Delete aquarium?")) },
            text = { Text(tr("„${a.name}“ se smaže i s osádkou, časy krmení a historií. Nejde to vrátit.", "“${a.name}” will be deleted with its fish, feeding times and history. This can’t be undone.")) },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = false
                    scope.launch { AquariumActions.delete(context, a); onBack() }
                }) { Text(tr("Smazat", "Delete")) }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text(tr("Zrušit", "Cancel")) } },
        )
    }
}

@Composable
private fun HeaderCard(a: Aquarium, report: Report, items: List<StockItem>, lastFed: FeedLog?, feedSignal: Int, onFed: () -> Unit) {
    GlassCard(Modifier.fillMaxWidth().padding(16.dp, 4.dp, 16.dp, 8.dp), style = GlassStyle.Hero, shape = RoundedCornerShape(30.dp)) {
        Box(Modifier.fillMaxWidth().height(190.dp).padding(6.dp).clip(RoundedCornerShape(24.dp))) {
            LiveTank(items, feedSignal, Modifier.fillMaxSize())
            if (items.isEmpty()) {
                Text(
                    tr("Prázdné akvárium – přidej ryby", "Empty aquarium – add some fish"),
                    Modifier.align(Alignment.Center),
                    color = OnOcean,
                    style = MaterialTheme.typography.titleSmall,
                )
            }
        }
        Row(Modifier.padding(start = 16.dp, end = 12.dp, top = 6.dp, bottom = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    "${a.volumeL} l · ${WaterType.of(a.waterType).short}" +
                        (a.targetTemp?.let { " · ${Compatibility.fmt(it)} °C" } ?: ""),
                    style = MaterialTheme.typography.bodyMedium,
                )
                if (items.isNotEmpty()) {
                    IconLine(report.level.icon(), report.level.label(), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, tint = report.level.color())
                }
                Text(
                    tr("Nakrmeno: ", "Fed: ") + (lastFed?.let { agoLabel(it.at) } ?: tr("zatím ne", "not yet")),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            GlassButton(onClick = onFed, tint = MaterialTheme.colorScheme.primary) {
                Icon(Icons.Default.Check, null, Modifier.size(18.dp))
                Text(tr("Nakrmeno", "Fed"), fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

// ------------------------------------------------------------------ Osádka

@Composable
private fun StockTab(a: Aquarium, stock: List<StockEntry>, feedTimes: List<FeedTime>, onAddFish: () -> Unit, onOpenSpecies: (String) -> Unit, onStage: (StockEntry, Boolean) -> Unit, onCount: (StockEntry, Int) -> Unit) {
    var removing by remember { mutableStateOf<StockEntry?>(null) }
    val stockItems = remember(stock) { AquariumActions.stockItems(stock) }
    LazyColumn(contentPadding = PaddingValues(16.dp, 8.dp, 16.dp, LocalNavInset.current + 24.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item(key = "offer") { FeedOfferCard(a, feedTimes, stockItems) }
        if (stock.isEmpty()) {
            item {
                Text(
                    tr("Akvárium je zatím prázdné. Přidej ryby, krevetky nebo šneky, které v něm máš.", "The aquarium is empty so far. Add the fish, shrimp or snails you keep in it."),
                    style = MaterialTheme.typography.bodyMedium,
                    color = OnOceanMuted,
                    modifier = Modifier.padding(bottom = 8.dp),
                )
            }
        }
        items(stock, key = { it.id }) { e ->
            val s = AppGraph.species[e.speciesId]
            GlassCard(Modifier.fillMaxWidth(), style = GlassStyle.Light) {
                Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    SpeciesImage(e.speciesId, Modifier.size(56.dp).clip(RoundedCornerShape(10.dp)).clickable { onOpenSpecies(e.speciesId) })
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f).clickable { onOpenSpecies(e.speciesId) }) {
                        Text(s?.name ?: e.speciesId, style = MaterialTheme.typography.titleSmall)
                        Text(s?.latin ?: "", style = MaterialTheme.typography.bodySmall, fontStyle = FontStyle.Italic, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        if (s != null) {
                            val juv = e.stage == "JUV"
                            FilterChip(
                                juv, { onStage(e, !juv) },
                                label = { Text(if (juv) tr("Mláďata", "Juveniles") else tr("Dospělí", "Adults"), style = MaterialTheme.typography.labelSmall) },
                                leadingIcon = { Icon(if (juv) Icons.Rounded.ChildCare else Icons.Rounded.Spa, null, Modifier.size(14.dp)) },
                                modifier = Modifier.padding(top = 4.dp).height(28.dp),
                            )
                        }
                    }
                    IconButton(onClick = { if (e.count <= 1) removing = e else onCount(e, e.count - 1) }) { Icon(Icons.Default.Remove, tr("Méně", "Fewer")) }
                    Text("${e.count}", style = MaterialTheme.typography.titleMedium, modifier = Modifier.width(32.dp), maxLines = 1)
                    IconButton(onClick = { onCount(e, e.count + 1) }) { Icon(Icons.Default.Add, tr("Více", "More")) }
                }
            }
        }
        item {
            GlassButton(onClick = onAddFish, modifier = Modifier.fillMaxWidth().padding(top = 8.dp), tint = MaterialTheme.colorScheme.primary, height = 52.dp) {
                Icon(Icons.Default.Add, null)
                Text(tr("Přidat rybu / krevetku / šneka", "Add fish / shrimp / snail"), fontWeight = FontWeight.SemiBold)
            }
        }
        item(key = "family") { FamilyCard(a.id, a.name) }
    }
    removing?.let { e ->
        AlertDialog(
            onDismissRequest = { removing = null },
            title = { Text(tr("Odebrat z akvária?", "Remove from the aquarium?")) },
            text = { Text(AppGraph.species[e.speciesId]?.name ?: e.speciesId) },
            confirmButton = { TextButton(onClick = { onCount(e, 0); removing = null }) { Text(tr("Odebrat", "Remove")) } },
            dismissButton = { TextButton(onClick = { removing = null }) { Text(tr("Zrušit", "Cancel")) } },
        )
    }
}

// ------------------------------------------------------------------ Krmení

private fun stepInterval(scope: kotlinx.coroutines.CoroutineScope, context: android.content.Context, ft: FeedTime, n: Int) {
    val v = n.coerceIn(2, 14)
    scope.launch { AquariumActions.updateFeedTime(context, ft.copy(everyDays = v, daysMask = FeedTime.approxMask(v))) }
}

/** Automatická nabídka doporučeného krmení; skrytá, když nastavení odpovídá plánu nebo ho uživatel odmítl. */
@Composable
private fun FeedOfferCard(a: Aquarium, feedTimes: List<FeedTime>, items: List<StockItem>) {
    if (items.isEmpty()) return
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val plan = remember(items) { Compatibility.suggestedFeeding(items) }
    // "?" = ještě se načítá – karta neproblikne těm, kdo ji odmítli
    val dismissed by AppGraph.settings.dismissedFeedPlan(a.id).collectAsStateWithLifecycle(initialValue = "?")
    val current = AquariumActions.scheduleKey(feedTimes)
    if (dismissed == "?" || plan.key == current || plan.key == dismissed) return
    GlassCard(Modifier.fillMaxWidth(), style = GlassStyle.Light, tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)) {
        Column(Modifier.padding(14.dp)) {
            IconLine(Icons.Rounded.Schedule, tr("Doporučené krmení", "Recommended feeding"), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, tint = MaterialTheme.colorScheme.primary)
            Text(
                tr("Podle osádky doporučuji krmit ${plan.text}. Teď máš: ${AquariumActions.scheduleText(feedTimes)}.",
                    "For this stock I recommend feeding ${plan.text}. Right now: ${AquariumActions.scheduleText(feedTimes)}."),
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(top = 6.dp),
            )
            Row(Modifier.fillMaxWidth().padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                GlassButton(
                    onClick = {
                        scope.launch {
                            AquariumActions.applySuggestion(context, a.id, plan)
                            val times = AquariumActions.suggestedTimes(plan).joinToString(", ") { minuteLabel(it.first) }
                            val what = if (plan.daily) plan.text else FeedPlan.everyText(plan.everyDays)
                            android.widget.Toast.makeText(context, tr("Krmení nastaveno: $what v $times", "Feeding set: $what at $times"), android.widget.Toast.LENGTH_LONG).show()
                        }
                    },
                    modifier = Modifier.weight(1f), tint = MaterialTheme.colorScheme.primary,
                ) { Text(tr("Nastavit", "Set it"), fontWeight = FontWeight.SemiBold) }
                GlassButton(
                    onClick = { scope.launch { AppGraph.settings.setDismissedFeedPlan(a.id, plan.key) } },
                    modifier = Modifier.weight(1f),
                ) { Text(tr("Nechat, jak je", "Keep as is"), maxLines = 1) }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun FeedTab(a: Aquarium, feedTimes: List<FeedTime>, log: List<FeedLog>, items: List<StockItem>) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var picking by remember { mutableStateOf<FeedTime?>(null) }
    var addingNew by remember { mutableStateOf(false) }
    var confirmSuggest by remember { mutableStateOf(false) }
    val plan = Compatibility.suggestedFeeding(items)
    val exactOk = FeedScheduler.canExact(context)

    LazyColumn(contentPadding = PaddingValues(16.dp, 8.dp, 16.dp, LocalNavInset.current + 24.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item(key = "offer") { FeedOfferCard(a, feedTimes, items) }
        if (!exactOk && Build.VERSION.SDK_INT >= 31) {
            item {
                GlassCard(Modifier.fillMaxWidth(), style = GlassStyle.Light, tint = WarnColor.copy(alpha = 0.12f)) {
                    Column(Modifier.padding(12.dp)) {
                        Text(tr("Připomínky můžou chodit o pár minut později.", "Reminders may arrive a few minutes late."), style = MaterialTheme.typography.bodyMedium)
                        TextButton(onClick = {
                            context.startActivity(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).setData(android.net.Uri.parse("package:${context.packageName}")))
                        }) { Text(tr("Povolit přesné připomínky", "Allow exact reminders")) }
                    }
                }
            }
        }
        items(feedTimes, key = { it.id }) { ft ->
            val next = FeedScheduler.nextTrigger(ft)
            GlassCard(Modifier.fillMaxWidth(), style = GlassStyle.Light) {
                Column(Modifier.padding(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            minuteLabel(ft.minuteOfDay),
                            style = MaterialTheme.typography.headlineMedium,
                            modifier = Modifier.clickable { picking = ft }.padding(end = 12.dp),
                        )
                        Column(Modifier.weight(1f)) {
                            Text(if (ft.enabled) tr("Další: ", "Next: ") + (next?.let { dayTimeLabel(it) } ?: "–") else tr("Vypnuto", "Off"), style = MaterialTheme.typography.bodySmall)
                        }
                        Switch(ft.enabled, { on -> scope.launch { AquariumActions.updateFeedTime(context, ft.copy(enabled = on)) } })
                        IconButton(onClick = { scope.launch { AquariumActions.deleteFeedTime(context, ft) } }) { Icon(Icons.Default.Delete, tr("Smazat čas", "Delete time")) }
                    }
                    val interval = ft.everyDays >= 2
                    GlassSegmented(
                        listOf(tr("Dny v týdnu", "Weekdays"), tr("Každých N dní", "Every N days")), if (interval) 1 else 0,
                        { sel ->
                            if (sel == 1 && !interval) {
                                val n = if (!plan.daily) plan.everyDays else 3
                                scope.launch {
                                    AquariumActions.updateFeedTime(
                                        context,
                                        ft.copy(everyDays = n, anchorDay = java.time.LocalDate.now().toEpochDay(), daysMask = FeedTime.approxMask(n)),
                                    )
                                }
                            } else if (sel == 0 && interval) {
                                scope.launch { AquariumActions.updateFeedTime(context, ft.copy(everyDays = 0, daysMask = FeedTime.ALL_DAYS)) }
                            }
                        },
                        Modifier.padding(top = 8.dp, bottom = 4.dp),
                    )
                    if (interval) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                            IconButton(
                                onClick = { stepInterval(scope, context, ft, ft.everyDays - 1) },
                                enabled = ft.everyDays > 2,
                            ) { Icon(Icons.Default.Remove, tr("Méně dní", "Fewer days")) }
                            Text(
                                FeedPlan.everyText(ft.everyDays),
                                style = MaterialTheme.typography.titleMedium,
                                modifier = Modifier.widthIn(min = 120.dp),
                                textAlign = TextAlign.Center,
                            )
                            IconButton(
                                onClick = { stepInterval(scope, context, ft, ft.everyDays + 1) },
                                enabled = ft.everyDays < 14,
                            ) { Icon(Icons.Default.Add, tr("Více dní", "More days")) }
                        }
                    } else {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            DAY_LABELS.forEachIndexed { i, d ->
                                val on = ft.daysMask and (1 shl i) != 0
                                FilterChip(on, {
                                    val mask = ft.daysMask xor (1 shl i)
                                    scope.launch { AquariumActions.updateFeedTime(context, ft.copy(daysMask = mask)) }
                                }, label = { Text(d) })
                            }
                        }
                    }
                }
            }
        }
        if (items.isNotEmpty()) {
            item {
                val feedText = tr("Doporučené krmení podle osádky: ${plan.text}", "Recommended feeding for this stock: ${plan.text}")
                AskAiChip(AskAiContext(a.volumeL, a.waterType, a.targetTemp, items, feeding = feedText), AskIntent.FEEDING)
            }
        }
        item {
            Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                GlassButton(onClick = { addingNew = true }, modifier = Modifier.weight(1f), tint = MaterialTheme.colorScheme.primary) {
                    Icon(Icons.Default.Add, null); Text(tr("Přidat čas", "Add time"))
                }
                GlassButton(onClick = { confirmSuggest = true }, modifier = Modifier.weight(1f), enabled = items.isNotEmpty()) {
                    Icon(Icons.Default.AutoAwesome, null); Text(tr("Navrhnout", "Suggest"))
                }
            }
        }
        item { SectionTitle(tr("Historie", "History")) }
        if (log.isEmpty()) {
            item { Text(tr("Zatím nic.", "Nothing yet."), style = MaterialTheme.typography.bodyMedium, color = OnOceanMuted) }
        }
        items(log, key = { "log-${it.id}" }) { l ->
            val (icon, text) = when (l.action) {
                "FED" -> Icons.Rounded.CheckCircle to tr("Nakrmeno", "Fed")
                "SNOOZED" -> Icons.Rounded.Snooze to tr("Odloženo", "Snoozed")
                "DISMISSED" -> Icons.Rounded.NotificationsPaused to tr("Notifikace zavřena bez reakce", "Notification dismissed")
                "SKIPPED" -> Icons.Rounded.SkipNext to tr("Krmení vynecháno", "Feeding skipped")
                else -> Icons.Rounded.Circle to l.action
            }
            Row(Modifier.padding(horizontal = 6.dp, vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                IconLine(icon, text, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, color = OnOcean)
                Text(millisLabel(l.at), style = MaterialTheme.typography.bodySmall, color = OnOceanMuted)
            }
        }
    }

    if (picking != null || addingNew) {
        val init = picking?.minuteOfDay ?: AquariumActions.DEFAULT_FEED_MINUTE
        val state = rememberTimePickerState(initialHour = init / 60, initialMinute = init % 60, is24Hour = true)
        AlertDialog(
            onDismissRequest = { picking = null; addingNew = false },
            title = { Text(tr("Čas krmení", "Feeding time")) },
            text = { Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { TimePicker(state) } },
            confirmButton = {
                TextButton(onClick = {
                    val m = state.hour * 60 + state.minute
                    val ft = picking
                    scope.launch {
                        if (ft != null) AquariumActions.updateFeedTime(context, ft.copy(minuteOfDay = m))
                        else AquariumActions.addFeedTime(context, a.id, m)
                    }
                    picking = null; addingNew = false
                }) { Text(tr("Uložit", "Save")) }
            },
            dismissButton = { TextButton(onClick = { picking = null; addingNew = false }) { Text(tr("Zrušit", "Cancel")) } },
        )
    }

    if (confirmSuggest) {
        val times = AquariumActions.suggestedTimes(plan).joinToString(", ") { minuteLabel(it.first) }
        AlertDialog(
            onDismissRequest = { confirmSuggest = false },
            title = { Text(tr("Návrh krmení", "Feeding suggestion")) },
            text = {
                Text(
                    tr(
                        "Podle osádky se doporučuje krmit ${plan.text}. Připomínky nastavím na spodní hranici: $times.\n\n" +
                            "Krm jen tolik, kolik zvířata sežerou do 2–3 minut." +
                            (if (plan.daily) " Jeden den v týdnu bez krmení (půst) rybám prospívá – stačí u času odznačit třeba neděli." else "") +
                            "\n\nStávající časy se nahradí.",
                        "For this stock, feeding ${plan.text} is recommended. I'll set reminders at the lower end: $times.\n\n" +
                            "Feed only as much as they eat in 2–3 minutes." +
                            (if (plan.daily) " One day a week without food (fasting) is good for fish – just untick e.g. Sunday for a time." else "") +
                            "\n\nYour current times will be replaced.",
                    ),
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    confirmSuggest = false
                    scope.launch { AquariumActions.applySuggestion(context, a.id, plan) }
                }) { Text(tr("Použít", "Apply")) }
            },
            dismissButton = { TextButton(onClick = { confirmSuggest = false }) { Text(tr("Zrušit", "Cancel")) } },
        )
    }
}

// ------------------------------------------------------------------ Kompatibilita

@Composable
private fun CompatTab(a: Aquarium, report: Report, items: List<StockItem>, onOpenSpecies: (String) -> Unit) {
    val scope = rememberCoroutineScope()
    var adding by remember { mutableStateOf<Species?>(null) }
    val suggestions = remember(a, items) { Compatibility.suggestions(a.volumeL, a.targetTemp, items, AppGraph.species.all, 15, a.waterType) }

    LazyColumn(contentPadding = PaddingValues(16.dp, 8.dp, 16.dp, LocalNavInset.current + 24.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (items.isEmpty()) {
            item { Text(tr("Přidej do akvária ryby a tady uvidíš, jestli se k sobě hodí.", "Add fish to the aquarium and you’ll see here whether they get along."), style = MaterialTheme.typography.bodyMedium, color = OnOcean) }
        } else {
            item {
                GlassCard(Modifier.fillMaxWidth(), style = GlassStyle.Hero, tint = report.level.color().copy(alpha = 0.16f)) {
                    Column(Modifier.fillMaxWidth().padding(16.dp)) {
                        IconLine(report.level.icon(), report.level.label(), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold, tint = report.level.color())
                        Text(
                            when (report.level) {
                                Level.OK -> tr("Osádka vypadá v pořádku.", "The stock looks fine.")
                                Level.WARN -> tr("Pár věcí stojí za pozornost.", "A few things deserve attention.")
                                Level.BAD -> tr("Některé ryby k sobě nepatří.", "Some fish don’t belong together.")
                            },
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        Spacer(Modifier.height(8.dp))
                        report.tempRange?.let {
                            IconLine(Icons.Rounded.Thermostat, tr("Společná teplota: ", "Shared temperature: ") + "${Compatibility.fmt(it.start)}–${Compatibility.fmt(it.endInclusive)} °C (" + tr("ideál", "ideal") + " ${Compatibility.fmt(report.idealTemp!!)} °C)")
                        }
                        report.phRange?.let { IconLine(Icons.Rounded.WaterDrop, tr("Společné pH: ", "Shared pH: ") + "${Compatibility.fmt(it.start)}–${Compatibility.fmt(it.endInclusive)}") }
                        IconLine(Icons.Rounded.Scale, tr("Zatížení akvária (odhad): ", "Tank load (estimate): ") + "${report.loadPercent} %")
                        val ideal = report.idealTemp
                        if (ideal != null && a.targetTemp != ideal) {
                            TextButton(onClick = { scope.launch { AquariumActions.update(a.copy(targetTemp = ideal)) } }) {
                                Text(tr("Nastavit teplotu akvária na ${Compatibility.fmt(ideal)} °C", "Set the tank temperature to ${Compatibility.fmt(ideal)} °C"))
                            }
                        }
                    }
                }
            }
            item {
                AskAiButton(
                    AskAiContext(a.volumeL, a.waterType, a.targetTemp, items, report = report),
                    listOf(AskIntent.TANK_CHECK, AskIntent.PROBLEM, AskIntent.FEEDING),
                    Modifier.fillMaxWidth(),
                )
            }
            items(report.issues) { i ->
                IssueCard(i) {
                    AskAiChip(AskAiContext(a.volumeL, a.waterType, a.targetTemp, items, report, issue = "${i.title}: ${i.detail}"), AskIntent.ISSUE_EXPLAIN)
                }
            }
            item { Column { TankCommunitySection(items, onOpenSpecies) } }
        }
        item { SectionTitle(tr("Co můžu přidat", "What can I add")) }
        if (suggestions.isEmpty()) {
            item { Text(tr("K této osádce nic bez rizika nenajdu.", "I can’t find anything risk-free for this stock."), style = MaterialTheme.typography.bodyMedium, color = OnOceanMuted) }
        }
        items(suggestions, key = { "sug-${it.id}" }) { s ->
            GlassCard(Modifier.fillMaxWidth(), onClick = { onOpenSpecies(s.id) }, style = GlassStyle.Light) {
                Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    SpeciesImage(s.id, Modifier.size(52.dp).clip(RoundedCornerShape(10.dp)))
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(s.name, style = MaterialTheme.typography.titleSmall)
                        Text(
                            "${Compatibility.fmt(s.tMin)}–${Compatibility.fmt(s.tMax)} °C · ${Compatibility.fmt(s.size)} cm" + if (s.school > 0) " · min. ${s.school} " + tr("ks", "pcs") else "",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    IconButton(onClick = { adding = s }) { Icon(Icons.Default.Add, tr("Přidat", "Add")) }
                }
            }
        }
        item {
            Text(
                tr("Hodnocení je orientační – vychází z běžných chovatelských doporučení. Každá ryba je jiná.", "The assessment is indicative – based on common fishkeeping recommendations. Every fish is different."),
                style = MaterialTheme.typography.labelSmall,
                color = OnOceanMuted,
                modifier = Modifier.padding(top = 12.dp),
            )
        }
    }

    adding?.let { s ->
        CountDialog(s, onDismiss = { adding = null }) { count, juvenile ->
            adding = null
            scope.launch { AquariumActions.addStock(a.id, s.id, count, juvenile) }
        }
    }
}

@Composable
private fun IssueCard(issue: Issue, extra: @Composable () -> Unit = {}) {
    GlassCard(Modifier.fillMaxWidth(), style = GlassStyle.Light, tint = issue.level.color().copy(alpha = 0.10f)) {
        Row(Modifier.padding(12.dp)) {
            LevelDot(issue.level, Modifier.padding(top = 5.dp))
            Spacer(Modifier.width(10.dp))
            Column {
                Text(issue.title, style = MaterialTheme.typography.titleSmall)
                Text(issue.detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                extra()
            }
        }
    }
}
