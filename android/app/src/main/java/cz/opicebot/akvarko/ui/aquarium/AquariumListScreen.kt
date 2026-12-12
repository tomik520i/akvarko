package cz.opicebot.akvarko.ui.aquarium

import cz.opicebot.akvarko.i18n.tr
import cz.opicebot.akvarko.i18n.plural
import cz.opicebot.akvarko.ui.IconLine
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.SetMeal
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.graphics.Color
import cz.opicebot.akvarko.ui.glass.GlassButton
import cz.opicebot.akvarko.ui.glass.GlassCard
import cz.opicebot.akvarko.ui.glass.GlassPage
import cz.opicebot.akvarko.ui.glass.GlassStyle
import cz.opicebot.akvarko.ui.glass.LocalNavInset
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.foundation.layout.height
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cz.opicebot.akvarko.AppGraph
import cz.opicebot.akvarko.compat.Compatibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material3.Surface
import cz.opicebot.akvarko.data.AquariumActions
import cz.opicebot.akvarko.data.WaterType
import cz.opicebot.akvarko.data.db.Aquarium
import cz.opicebot.akvarko.feed.FeedScheduler
import cz.opicebot.akvarko.ui.EmptyState
import cz.opicebot.akvarko.ui.LevelDot
import cz.opicebot.akvarko.ui.agoLabel
import cz.opicebot.akvarko.ui.dayTimeLabel
import cz.opicebot.akvarko.ui.label
import cz.opicebot.akvarko.ui.species.SpeciesImage
import kotlinx.coroutines.launch

@Composable
fun AquariumListScreen(onOpen: (Long) -> Unit, onPlayground: () -> Unit = {}, onGuide: () -> Unit = {}) {
    val dao = AppGraph.dao
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val aquariums by dao.observeAll().collectAsStateWithLifecycle(initialValue = null)
    val stock by dao.observeAllStock().collectAsStateWithLifecycle(initialValue = emptyList())
    val feedTimes by dao.observeAllFeedTimes().collectAsStateWithLifecycle(initialValue = emptyList())
    val fedLog by dao.observeFedLog().collectAsStateWithLifecycle(initialValue = emptyList())
    var showCreate by rememberSaveable { mutableStateOf(false) }
    val (canNotify, recheckNotify) = rememberCanNotify()
    val newVersion = rememberNewVersion()
    val sharedLinks by cz.opicebot.akvarko.data.TankShare.links.collectAsStateWithLifecycle()
    val verified by AppGraph.settings.flow.collectAsStateWithLifecycle(initialValue = null)
    var showJoin by rememberSaveable { mutableStateOf(false) }
    androidx.compose.runtime.LaunchedEffect(Unit) { cz.opicebot.akvarko.data.TankShare.pullAsync(context) }

    GlassPage(
        title = tr("Moje akvária", "My aquariums"),
        floating = if (!aquariums.isNullOrEmpty()) {
            {
                GlassButton(onClick = { showCreate = true }, tint = MaterialTheme.colorScheme.primary, height = 56.dp) {
                    Icon(Icons.Default.Add, null)
                    Text(tr("Akvárium", "Aquarium"), fontWeight = FontWeight.SemiBold)
                }
            }
        } else null,
    ) {
        val list = aquariums
        when {
            list == null -> Unit
            list.isEmpty() -> EmptyState(
                Icons.Rounded.SetMeal, tr("Zatím žádné akvárium", "No aquarium yet"),
                tr("Založ si zrcadlo svého akvária – přidej ryby a appka ti bude připomínat krmení a hlídat, jestli se k sobě hodí.",
                    "Create a mirror of your aquarium – add your fish and the app will remind you to feed them and check they get along."),
            ) {
                GlassButton(onClick = { showCreate = true }, tint = MaterialTheme.colorScheme.primary, height = 56.dp) {
                    Icon(Icons.Default.Add, null)
                    Text(tr("Založit akvárium", "Create aquarium"), fontWeight = FontWeight.SemiBold)
                }
                GlassButton(onClick = { showJoin = true }, modifier = Modifier.padding(top = 10.dp)) {
                    Icon(Icons.Rounded.People, null, Modifier.size(18.dp))
                    Text(tr("Připojit se ke sdílenému akváriu", "Join a shared aquarium"))
                }
                Spacer(Modifier.height(16.dp))
                GlassCard(Modifier.fillMaxWidth(), onClick = onPlayground, style = GlassStyle.Hero, shape = RoundedCornerShape(26.dp)) {
                    Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(tr("Teprve plánuješ akvárium?", "Still planning an aquarium?"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(tr("Vyzkoušej si nanečisto, které ryby se snesou.", "Try out which fish get along – no commitment."), style = MaterialTheme.typography.bodyMedium)
                        GlassButton(onClick = onPlayground, tint = MaterialTheme.colorScheme.primary) {
                            Icon(Icons.Rounded.SetMeal, null, Modifier.size(18.dp))
                            Text(tr("Zkušební akvárko", "Playground"), fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
                GlassCard(Modifier.fillMaxWidth(), onClick = onGuide, style = GlassStyle.Light, shape = RoundedCornerShape(22.dp)) {
                    Row(Modifier.padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.MenuBook, null, Modifier.size(24.dp), tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(tr("Začínáš? Průvodce pro začátečníky", "New to fishkeeping? Beginner's guide"), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text(tr("Teplá, studená nebo mořská voda – co si vybrat.", "Warm, cold or marine water – what to pick."), style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
                Spacer(Modifier.height(28.dp))
                newVersion?.let { UpdateBanner(it); Spacer(Modifier.height(14.dp)) }
                PlayHint()
            }
            else -> LazyColumn(
                contentPadding = PaddingValues(16.dp, 8.dp, 16.dp, LocalNavInset.current + 88.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                if (newVersion != null) item(key = "update") { UpdateBanner(newVersion) }
                if (!canNotify && feedTimes.any { it.enabled }) item(key = "notif") { NotificationsOffBanner(recheckNotify) }
                item(key = "tools") {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        GlassButton(onClick = onPlayground, height = 40.dp, horizontalPadding = 12.dp, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Rounded.SetMeal, null, Modifier.size(18.dp))
                            Text(tr("Zkušební akvárko", "Playground"), style = MaterialTheme.typography.labelMedium, maxLines = 1)
                        }
                        GlassButton(onClick = onGuide, height = 40.dp, horizontalPadding = 12.dp, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Rounded.MenuBook, null, Modifier.size(18.dp))
                            Text(tr("Průvodce", "Guide"), style = MaterialTheme.typography.labelMedium, maxLines = 1)
                        }
                    }
                }
                items(list, key = { it.id }) { a ->
                    val entries = stock.filter { it.aquariumId == a.id }
                    val items = AquariumActions.stockItems(entries)
                    val report = remember(a, entries) { Compatibility.analyze(a.volumeL, a.targetTemp, items, a.waterType) }
                    val next = feedTimes.filter { it.aquariumId == a.id }.mapNotNull { FeedScheduler.nextTrigger(it) }.minOrNull()
                    val lastFed = fedLog.firstOrNull { it.aquariumId == a.id }
                    val fedTimes = fedLog.filter { it.aquariumId == a.id }.map { it.at }
                    val streak = feedStreak(fedTimes)
                    AquariumCard(
                        a = a,
                        shared = sharedLinks.containsKey(a.id),
                        fishCount = items.sumOf { it.count },
                        speciesIds = items.map { it.species.id },
                        levelText = if (items.isEmpty()) tr("Bez osádky", "No fish") else report.level.label(),
                        level = report.level,
                        nextFeed = next?.let { dayTimeLabel(it) },
                        lastFed = lastFed?.let { agoLabel(it.at) },
                        streak = streak,
                        onOpen = { onOpen(a.id) },
                        onFed = {
                            val after = feedStreak(fedTimes + System.currentTimeMillis())
                            scope.launch { FeedScheduler.markFed(context, a.id) }
                            if (after > streak && after in STREAK_MILESTONES) {
                                android.widget.Toast.makeText(context, tr("$after ${daysCz(after)} v řadě! Rybky ti děkují.", "$after ${daysCz(after)} in a row! The fish thank you."), android.widget.Toast.LENGTH_LONG).show()
                            }
                        },
                    )
                }
                item(key = "playground") {
                    GlassButton(onClick = onPlayground, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Rounded.SetMeal, null, Modifier.size(18.dp))
                        Text(tr("Zkušební akvárko", "Playground"))
                    }
                }
                item(key = "join") {
                    GlassButton(onClick = { showJoin = true }, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Rounded.People, null, Modifier.size(18.dp))
                        Text(tr("Připojit se ke sdílenému akváriu", "Join a shared aquarium"))
                    }
                }
                item(key = "hint") { PlayHint() }
            }
        }
    }

    if (showJoin) {
        JoinTankDialog(verified = verified?.verified == true, onDismiss = { showJoin = false }) { id ->
            showJoin = false
            onOpen(id)
        }
    }

    if (showCreate) {
        AquariumDialog(
            initial = null,
            onDismiss = { showCreate = false },
            onOpenGuide = { showCreate = false; onGuide() },
            onSave = { name, vol, type, temp ->
                showCreate = false
                scope.launch {
                    val id = AquariumActions.create(context, name, vol, type, temp)
                    onOpen(id)
                }
            },
        )
    }
}

@Composable
private fun AquariumCard(
    a: Aquarium,
    shared: Boolean,
    fishCount: Int,
    speciesIds: List<String>,
    levelText: String,
    level: cz.opicebot.akvarko.compat.Level,
    nextFeed: String?,
    lastFed: String?,
    streak: Int,
    onOpen: () -> Unit,
    onFed: () -> Unit,
) {
    GlassCard(Modifier.fillMaxWidth(), onClick = onOpen, style = GlassStyle.Hero) {
        Column(Modifier.padding(18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(a.name, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f, fill = false))
                        if (shared) {
                            Icon(Icons.Rounded.People, tr("Sdílené s rodinou", "Shared with family"), Modifier.padding(start = 8.dp).size(20.dp), tint = MaterialTheme.colorScheme.primary)
                        }
                    }
                    Text(
"${a.volumeL} l · $fishCount " + plural(fishCount, "obyvatel", "obyvatelé", "obyvatel", "animal", "animals") +
                            (a.targetTemp?.let { " · ${Compatibility.fmt(it)} °C" } ?: ""),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (speciesIds.isNotEmpty()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        LevelDot(level)
                        Spacer(Modifier.width(6.dp))
                        Text(levelText, style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
            if (speciesIds.isNotEmpty()) {
                Row(Modifier.padding(top = 14.dp), horizontalArrangement = Arrangement.spacedBy((-10).dp)) {
                    speciesIds.take(6).forEach { id ->
                        SpeciesImage(
                            id,
                            Modifier.size(52.dp).clip(CircleShape).border(2.dp, Color.White.copy(alpha = 0.85f), CircleShape),
                        )
                    }
                    if (speciesIds.size > 6) {
                        Text("  +${speciesIds.size - 6}", modifier = Modifier.align(Alignment.CenterVertically), style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
            Row(Modifier.padding(top = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    IconLine(Icons.Rounded.Alarm, tr("Další krmení: ", "Next feeding: ") + (nextFeed ?: tr("nenastaveno", "not set")), style = MaterialTheme.typography.bodyMedium)
                    IconLine(
                        Icons.Rounded.Restaurant,
                        tr("Nakrmeno: ", "Fed: ") + (lastFed ?: tr("zatím ne", "not yet")),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (streak >= 2) {
                        IconLine(
                            Icons.Rounded.LocalFireDepartment,
                            tr("$streak ${daysCz(streak)} v řadě", "$streak ${daysCz(streak)} in a row"),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFFFF7043),
                            modifier = Modifier.padding(top = 2.dp),
                        )
                    }
                }
                GlassButton(onClick = onFed, tint = MaterialTheme.colorScheme.primary, height = 44.dp) {
                    Icon(Icons.Default.Check, null, Modifier.size(18.dp))
                    Text(tr("Nakrmeno", "Fed"), style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}

/** Založení / úprava akvária. */
@Composable
fun AquariumDialog(
    initial: Aquarium?,
    onDismiss: () -> Unit,
    onOpenGuide: (() -> Unit)? = null,
    onSave: (name: String, volume: Int, waterType: String, temp: Double?) -> Unit,
) {
    var name by rememberSaveable { mutableStateOf(initial?.name ?: "") }
    var volume by rememberSaveable { mutableStateOf(initial?.volumeL?.toString() ?: "") }
    var type by rememberSaveable { mutableStateOf(initial?.waterType ?: "TROPICAL") }
    var temp by rememberSaveable { mutableStateOf(initial?.targetTemp?.let { Compatibility.fmt(it) } ?: "") }
    val volInt = volume.toIntOrNull()
    val tempD = temp.replace(',', '.').toDoubleOrNull()
    val valid = name.isNotBlank() && volInt != null && volInt in 1..10000 && (temp.isBlank() || (tempD != null && tempD in 5.0..40.0))

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) tr("Nové akvárium", "New aquarium") else tr("Upravit akvárium", "Edit aquarium")) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(name, { name = it.take(40) }, label = { Text(tr("Název", "Name")) }, placeholder = { Text(tr("např. Obývák", "e.g. Living room")) }, singleLine = true)
                OutlinedTextField(
                    volume, { volume = it.filter(Char::isDigit).take(5) },
                    label = { Text(tr("Objem (litry)", "Volume (litres)")) }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                )
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(tr("Typ vody", "Water type"), style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
                    if (onOpenGuide != null) {
                        TextButton(onClick = onOpenGuide) {
                            Icon(Icons.AutoMirrored.Rounded.HelpOutline, null, Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(tr("Nevíš? Porovnání typů", "Not sure? Compare types"), style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
                WaterType.entries.forEach { w ->
                    val sel = type == w.id
                    Surface(
                        onClick = { type = w.id },
                        shape = RoundedCornerShape(16.dp),
                        color = if (sel) MaterialTheme.colorScheme.primary.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                        border = BorderStroke(if (sel) 2.dp else 1.dp, if (sel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant),
                    ) {
                        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(w.icon, null, Modifier.size(24.dp), tint = if (sel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(w.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                Text(w.subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            if (sel) Icon(Icons.Default.Check, null, Modifier.size(20.dp), tint = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
                OutlinedTextField(
                    temp, { temp = it.filter { c -> c.isDigit() || c == ',' || c == '.' }.take(4) },
                    label = { Text(tr("Teplota vody °C (nepovinné)", "Water temperature °C (optional)")) }, singleLine = true,
                    placeholder = { Text(Compatibility.fmt(WaterType.defaultTemp(type))) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                )
                if (initial == null) {
                    Text(
                        tr("Krmení se nastaví na 11:00 každý den – změníš ho v detailu akvária.", "Feeding is set to 11:00 every day – change it in the aquarium detail."),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(enabled = valid, onClick = { onSave(name.trim(), volInt!!, type, if (temp.isBlank()) null else tempD) }) { Text(tr("Uložit", "Save")) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(tr("Zrušit", "Cancel")) } },
    )
}

/** Nápověda k hravému pozadí. */
@Composable
private fun PlayHint() {
    GlassCard(Modifier.fillMaxWidth(), style = GlassStyle.Light, shape = RoundedCornerShape(22.dp)) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.TouchApp, null, Modifier.size(22.dp), tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.width(10.dp))
            Text(
                tr("Pozadí je živé akvárium: ťukni do vody a rybky uplavou, podrž prst a nasypeš jim krmení. A občas proplave zlatá rybka – chytíš ji?",
                    "The background is a live aquarium: tap the water and the fish swim away, hold your finger to sprinkle food. Now and then a golden fish swims by – can you catch it?"),
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
}
