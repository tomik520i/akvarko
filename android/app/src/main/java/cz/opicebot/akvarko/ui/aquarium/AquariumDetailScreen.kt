package cz.opicebot.akvarko.ui.aquarium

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
import cz.opicebot.akvarko.ui.emoji
import cz.opicebot.akvarko.ui.label
import cz.opicebot.akvarko.ui.millisLabel
import cz.opicebot.akvarko.ui.minuteLabel
import cz.opicebot.akvarko.ui.pieces
import cz.opicebot.akvarko.ui.species.SpeciesImage
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AquariumDetailScreen(aquariumId: Long, onBack: () -> Unit, onAddFish: () -> Unit, onOpenSpecies: (String) -> Unit) {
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
    val report = remember(a, stock) { a?.let { Compatibility.analyze(it.volumeL, it.targetTemp, items) } }

    var feedSignal by remember { mutableIntStateOf(0) }
    GlassPage(
        title = a?.name ?: "",
        onBack = onBack,
        backIcon = Icons.AutoMirrored.Filled.ArrowBack,
        actions = {
            GlassIconButton(Icons.Default.Edit, "Upravit", { editing = true })
            GlassIconButton(Icons.Default.Delete, "Smazat", { confirmDelete = true })
        },
    ) {
        if (a == null || report == null) return@GlassPage
        HeaderCard(a, report, items, log.firstOrNull { it.action == "FED" }, feedSignal) {
            feedSignal++
            scope.launch { FeedScheduler.markFed(context, a.id) }
        }
        GlassSegmented(
            listOf("Osádka", "Krmení", "Kompatibilita"), tab, { tab = it },
            Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
        )
        when (tab) {
            0 -> StockTab(stock, onAddFish, onOpenSpecies) { e, c -> scope.launch { AquariumActions.setCount(e, c) } }
            1 -> FeedTab(a, feedTimes, log, items)
            2 -> CompatTab(a, report, items, onOpenSpecies)
        }
    }

    if (editing && a != null) {
        AquariumDialog(a, onDismiss = { editing = false }) { name, vol, type, temp ->
            editing = false
            scope.launch { AquariumActions.update(a.copy(name = name, volumeL = vol, waterType = type, targetTemp = temp)) }
        }
    }
    if (confirmDelete && a != null) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Smazat akvárium?") },
            text = { Text("„${a.name}“ se smaže i s osádkou, časy krmení a historií. Nejde to vrátit.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = false
                    scope.launch { AquariumActions.delete(context, a); onBack() }
                }) { Text("Smazat") }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Zrušit") } },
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
                    "Prázdné akvárium – přidej ryby 🐟",
                    Modifier.align(Alignment.Center),
                    color = OnOcean,
                    style = MaterialTheme.typography.titleSmall,
                )
            }
        }
        Row(Modifier.padding(start = 16.dp, end = 12.dp, top = 6.dp, bottom = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    "${a.volumeL} l · ${if (a.waterType == "COLD") "studenovodní" else "tropické"}" +
                        (a.targetTemp?.let { " · ${Compatibility.fmt(it)} °C" } ?: ""),
                    style = MaterialTheme.typography.bodyMedium,
                )
                if (items.isNotEmpty()) {
                    Text("${report.level.emoji()} ${report.level.label()}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                }
                Text(
                    "Nakrmeno: " + (lastFed?.let { agoLabel(it.at) } ?: "zatím ne"),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            GlassButton(onClick = onFed, tint = MaterialTheme.colorScheme.primary) {
                Icon(Icons.Default.Check, null, Modifier.size(18.dp))
                Text("Nakrmeno", fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

// ------------------------------------------------------------------ Osádka

@Composable
private fun StockTab(stock: List<StockEntry>, onAddFish: () -> Unit, onOpenSpecies: (String) -> Unit, onCount: (StockEntry, Int) -> Unit) {
    var removing by remember { mutableStateOf<StockEntry?>(null) }
    LazyColumn(contentPadding = PaddingValues(16.dp, 8.dp, 16.dp, LocalNavInset.current + 24.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (stock.isEmpty()) {
            item {
                Text(
                    "Akvárium je zatím prázdné. Přidej ryby, krevetky nebo šneky, které v něm máš.",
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
                        Text(s?.cz ?: e.speciesId, style = MaterialTheme.typography.titleSmall)
                        Text(s?.latin ?: "", style = MaterialTheme.typography.bodySmall, fontStyle = FontStyle.Italic, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    IconButton(onClick = { if (e.count <= 1) removing = e else onCount(e, e.count - 1) }) { Icon(Icons.Default.Remove, "Méně") }
                    Text("${e.count}", style = MaterialTheme.typography.titleMedium, modifier = Modifier.width(32.dp), maxLines = 1)
                    IconButton(onClick = { onCount(e, e.count + 1) }) { Icon(Icons.Default.Add, "Více") }
                }
            }
        }
        item {
            GlassButton(onClick = onAddFish, modifier = Modifier.fillMaxWidth().padding(top = 8.dp), tint = MaterialTheme.colorScheme.primary, height = 52.dp) {
                Icon(Icons.Default.Add, null)
                Text("Přidat rybu / krevetku / šneka", fontWeight = FontWeight.SemiBold)
            }
        }
    }
    removing?.let { e ->
        AlertDialog(
            onDismissRequest = { removing = null },
            title = { Text("Odebrat z akvária?") },
            text = { Text(AppGraph.species[e.speciesId]?.cz ?: e.speciesId) },
            confirmButton = { TextButton(onClick = { onCount(e, 0); removing = null }) { Text("Odebrat") } },
            dismissButton = { TextButton(onClick = { removing = null }) { Text("Zrušit") } },
        )
    }
}

// ------------------------------------------------------------------ Krmení

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun FeedTab(a: Aquarium, feedTimes: List<FeedTime>, log: List<FeedLog>, items: List<StockItem>) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var picking by remember { mutableStateOf<FeedTime?>(null) }
    var addingNew by remember { mutableStateOf(false) }
    var confirmSuggest by remember { mutableStateOf(false) }
    val perDay = Compatibility.suggestedFeedingsPerDay(items)
    val exactOk = FeedScheduler.canExact(context)

    LazyColumn(contentPadding = PaddingValues(16.dp, 8.dp, 16.dp, LocalNavInset.current + 24.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (!exactOk && Build.VERSION.SDK_INT >= 31) {
            item {
                GlassCard(Modifier.fillMaxWidth(), style = GlassStyle.Light, tint = WarnColor.copy(alpha = 0.12f)) {
                    Column(Modifier.padding(12.dp)) {
                        Text("Připomínky můžou chodit o pár minut později.", style = MaterialTheme.typography.bodyMedium)
                        TextButton(onClick = {
                            context.startActivity(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).setData(android.net.Uri.parse("package:${context.packageName}")))
                        }) { Text("Povolit přesné připomínky") }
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
                            Text(if (ft.enabled) "Další: ${next?.let { dayTimeLabel(it) } ?: "–"}" else "Vypnuto", style = MaterialTheme.typography.bodySmall)
                        }
                        Switch(ft.enabled, { on -> scope.launch { AquariumActions.updateFeedTime(context, ft.copy(enabled = on)) } })
                        IconButton(onClick = { scope.launch { AquariumActions.deleteFeedTime(context, ft) } }) { Icon(Icons.Default.Delete, "Smazat čas") }
                    }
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
        item {
            Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                GlassButton(onClick = { addingNew = true }, modifier = Modifier.weight(1f), tint = MaterialTheme.colorScheme.primary) {
                    Icon(Icons.Default.Add, null); Text("Přidat čas")
                }
                GlassButton(onClick = { confirmSuggest = true }, modifier = Modifier.weight(1f), enabled = items.isNotEmpty()) {
                    Icon(Icons.Default.AutoAwesome, null); Text("Navrhnout")
                }
            }
        }
        item { SectionTitle("Historie") }
        if (log.isEmpty()) {
            item { Text("Zatím nic.", style = MaterialTheme.typography.bodyMedium, color = OnOceanMuted) }
        }
        items(log, key = { "log-${it.id}" }) { l ->
            val (icon, text) = when (l.action) {
                "FED" -> "✅" to "Nakrmeno"
                "SNOOZED" -> "⏰" to "Odloženo"
                "DISMISSED" -> "👋" to "Notifikace zavřena bez reakce"
                "SKIPPED" -> "⏭" to "Krmení vynecháno"
                else -> "•" to l.action
            }
            Row(Modifier.padding(horizontal = 6.dp, vertical = 2.dp)) {
                Text("$icon  $text", Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, color = OnOcean)
                Text(millisLabel(l.at), style = MaterialTheme.typography.bodySmall, color = OnOceanMuted)
            }
        }
    }

    if (picking != null || addingNew) {
        val init = picking?.minuteOfDay ?: AquariumActions.DEFAULT_FEED_MINUTE
        val state = rememberTimePickerState(initialHour = init / 60, initialMinute = init % 60, is24Hour = true)
        AlertDialog(
            onDismissRequest = { picking = null; addingNew = false },
            title = { Text("Čas krmení") },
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
                }) { Text("Uložit") }
            },
            dismissButton = { TextButton(onClick = { picking = null; addingNew = false }) { Text("Zrušit") } },
        )
    }

    if (confirmSuggest) {
        val times = AquariumActions.suggestedMinutes(perDay).joinToString(", ") { minuteLabel(it) }
        AlertDialog(
            onDismissRequest = { confirmSuggest = false },
            title = { Text("Návrh krmení") },
            text = {
                Text(
                    "Podle osádky doporučuji krmit $perDay× denně: $times.\n\n" +
                        "Krm jen tolik, kolik ryby sežerou do 2–3 minut. Jeden den v týdnu bez krmení (půst) rybám prospívá – " +
                        "stačí u času odznačit třeba neděli.\n\nStávající časy se nahradí.",
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    confirmSuggest = false
                    scope.launch { AquariumActions.applySuggestion(context, a.id, perDay) }
                }) { Text("Použít") }
            },
            dismissButton = { TextButton(onClick = { confirmSuggest = false }) { Text("Zrušit") } },
        )
    }
}

// ------------------------------------------------------------------ Kompatibilita

@Composable
private fun CompatTab(a: Aquarium, report: Report, items: List<StockItem>, onOpenSpecies: (String) -> Unit) {
    val scope = rememberCoroutineScope()
    var adding by remember { mutableStateOf<Species?>(null) }
    val suggestions = remember(a, items) { Compatibility.suggestions(a.volumeL, a.targetTemp, items, AppGraph.species.all, 15) }

    LazyColumn(contentPadding = PaddingValues(16.dp, 8.dp, 16.dp, LocalNavInset.current + 24.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (items.isEmpty()) {
            item { Text("Přidej do akvária ryby a tady uvidíš, jestli se k sobě hodí.", style = MaterialTheme.typography.bodyMedium, color = OnOcean) }
        } else {
            item {
                GlassCard(Modifier.fillMaxWidth(), style = GlassStyle.Hero, tint = report.level.color().copy(alpha = 0.16f)) {
                    Column(Modifier.fillMaxWidth().padding(16.dp)) {
                        Text("${report.level.emoji()} ${report.level.label()}", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
                        Text(
                            when (report.level) {
                                Level.OK -> "Osádka vypadá v pořádku."
                                Level.WARN -> "Pár věcí stojí za pozornost."
                                Level.BAD -> "Některé ryby k sobě nepatří."
                            },
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        Spacer(Modifier.height(8.dp))
                        report.tempRange?.let {
                            Text("🌡 Společná teplota: ${Compatibility.fmt(it.start)}–${Compatibility.fmt(it.endInclusive)} °C (ideál ${Compatibility.fmt(report.idealTemp!!)} °C)")
                        }
                        report.phRange?.let { Text("💧 Společné pH: ${Compatibility.fmt(it.start)}–${Compatibility.fmt(it.endInclusive)}") }
                        Text("🐟 Zatížení akvária (odhad): ${report.loadPercent} %")
                        val ideal = report.idealTemp
                        if (ideal != null && a.targetTemp != ideal) {
                            TextButton(onClick = { scope.launch { AquariumActions.update(a.copy(targetTemp = ideal)) } }) {
                                Text("Nastavit teplotu akvária na ${Compatibility.fmt(ideal)} °C")
                            }
                        }
                    }
                }
            }
            items(report.issues) { IssueCard(it) }
        }
        item { SectionTitle("Co můžu přidat 🟢") }
        if (suggestions.isEmpty()) {
            item { Text("K této osádce nic bez rizika nenajdu.", style = MaterialTheme.typography.bodyMedium, color = OnOceanMuted) }
        }
        items(suggestions, key = { "sug-${it.id}" }) { s ->
            GlassCard(Modifier.fillMaxWidth(), onClick = { onOpenSpecies(s.id) }, style = GlassStyle.Light) {
                Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    SpeciesImage(s.id, Modifier.size(52.dp).clip(RoundedCornerShape(10.dp)))
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(s.cz, style = MaterialTheme.typography.titleSmall)
                        Text(
                            "${Compatibility.fmt(s.tMin)}–${Compatibility.fmt(s.tMax)} °C · ${Compatibility.fmt(s.size)} cm" + if (s.school > 0) " · min. ${s.school} ks" else "",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    IconButton(onClick = { adding = s }) { Icon(Icons.Default.Add, "Přidat") }
                }
            }
        }
        item {
            Text(
                "Hodnocení je orientační – vychází z běžných chovatelských doporučení. Každá ryba je jiná.",
                style = MaterialTheme.typography.labelSmall,
                color = OnOceanMuted,
                modifier = Modifier.padding(top = 12.dp),
            )
        }
    }

    adding?.let { s ->
        CountDialog(s, onDismiss = { adding = null }) { count ->
            adding = null
            scope.launch { AquariumActions.addStock(a.id, s.id, count) }
        }
    }
}

@Composable
private fun IssueCard(issue: Issue) {
    GlassCard(Modifier.fillMaxWidth(), style = GlassStyle.Light, tint = issue.level.color().copy(alpha = 0.10f)) {
        Row(Modifier.padding(12.dp)) {
            LevelDot(issue.level, Modifier.padding(top = 5.dp))
            Spacer(Modifier.width(10.dp))
            Column {
                Text(issue.title, style = MaterialTheme.typography.titleSmall)
                Text(issue.detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
