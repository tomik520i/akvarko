package cz.opicebot.akvarko.ui.aquarium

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
import cz.opicebot.akvarko.data.AquariumActions
import cz.opicebot.akvarko.data.db.Aquarium
import cz.opicebot.akvarko.feed.FeedScheduler
import cz.opicebot.akvarko.ui.EmptyState
import cz.opicebot.akvarko.ui.LevelDot
import cz.opicebot.akvarko.ui.agoLabel
import cz.opicebot.akvarko.ui.dayTimeLabel
import cz.opicebot.akvarko.ui.emoji
import cz.opicebot.akvarko.ui.label
import cz.opicebot.akvarko.ui.species.SpeciesImage
import kotlinx.coroutines.launch

@Composable
fun AquariumListScreen(onOpen: (Long) -> Unit) {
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

    GlassPage(
        title = "Moje akvária",
        floating = if (!aquariums.isNullOrEmpty()) {
            {
                GlassButton(onClick = { showCreate = true }, tint = MaterialTheme.colorScheme.primary, height = 56.dp) {
                    Icon(Icons.Default.Add, null)
                    Text("Akvárium", fontWeight = FontWeight.SemiBold)
                }
            }
        } else null,
    ) {
        val list = aquariums
        when {
            list == null -> Unit
            list.isEmpty() -> EmptyState(
                "🐠", "Zatím žádné akvárium",
                "Založ si zrcadlo svého akvária – přidej ryby a appka ti bude připomínat krmení a hlídat, jestli se k sobě hodí.",
            ) {
                GlassButton(onClick = { showCreate = true }, tint = MaterialTheme.colorScheme.primary, height = 56.dp) {
                    Icon(Icons.Default.Add, null)
                    Text("Založit akvárium", fontWeight = FontWeight.SemiBold)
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
                items(list, key = { it.id }) { a ->
                    val entries = stock.filter { it.aquariumId == a.id }
                    val items = AquariumActions.stockItems(entries)
                    val report = remember(a, entries) { Compatibility.analyze(a.volumeL, a.targetTemp, items) }
                    val next = feedTimes.filter { it.aquariumId == a.id }.mapNotNull { FeedScheduler.nextTrigger(it) }.minOrNull()
                    val lastFed = fedLog.firstOrNull { it.aquariumId == a.id }
                    val fedTimes = fedLog.filter { it.aquariumId == a.id }.map { it.at }
                    val streak = feedStreak(fedTimes)
                    AquariumCard(
                        a = a,
                        fishCount = items.sumOf { it.count },
                        speciesIds = items.map { it.species.id },
                        levelText = if (items.isEmpty()) "Bez osádky" else "${report.level.emoji()} ${report.level.label()}",
                        level = report.level,
                        nextFeed = next?.let { dayTimeLabel(it) },
                        lastFed = lastFed?.let { agoLabel(it.at) },
                        streak = streak,
                        onOpen = { onOpen(a.id) },
                        onFed = {
                            val after = feedStreak(fedTimes + System.currentTimeMillis())
                            scope.launch { FeedScheduler.markFed(context, a.id) }
                            if (after > streak && after in STREAK_MILESTONES) {
                                android.widget.Toast.makeText(context, "🔥 ${after} ${daysCz(after)} v řadě! Rybky ti děkují 🐟", android.widget.Toast.LENGTH_LONG).show()
                            }
                        },
                    )
                }
                item(key = "hint") { PlayHint() }
            }
        }
    }

    if (showCreate) {
        AquariumDialog(
            initial = null,
            onDismiss = { showCreate = false },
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
                    Text(a.name, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Text(
"${a.volumeL} l · $fishCount " + when {
                            fishCount == 1 -> "obyvatel"
                            fishCount in 2..4 -> "obyvatelé"
                            else -> "obyvatel"
                        } + (a.targetTemp?.let { " · ${Compatibility.fmt(it)} °C" } ?: ""),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (speciesIds.isNotEmpty()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        LevelDot(level)
                        Spacer(Modifier.width(6.dp))
                        Text(levelText.substringAfter(" "), style = MaterialTheme.typography.labelLarge)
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
                    Text("⏰ Další krmení: ${nextFeed ?: "nenastaveno"}", style = MaterialTheme.typography.bodyMedium)
                    Text(
                        "🍽 Nakrmeno: ${lastFed ?: "zatím ne"}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (streak >= 2) {
                        Text(
                            "🔥 $streak ${daysCz(streak)} v řadě",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFFFF7043),
                            modifier = Modifier.padding(top = 2.dp),
                        )
                    }
                }
                GlassButton(onClick = onFed, tint = MaterialTheme.colorScheme.primary, height = 44.dp) {
                    Icon(Icons.Default.Check, null, Modifier.size(18.dp))
                    Text("Nakrmeno", style = MaterialTheme.typography.labelLarge)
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
        title = { Text(if (initial == null) "Nové akvárium" else "Upravit akvárium") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(name, { name = it.take(40) }, label = { Text("Název") }, placeholder = { Text("např. Obývák") }, singleLine = true)
                OutlinedTextField(
                    volume, { volume = it.filter(Char::isDigit).take(5) },
                    label = { Text("Objem (litry)") }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(type == "TROPICAL", { type = "TROPICAL" }, label = { Text("Tropické") })
                    FilterChip(type == "COLD", { type = "COLD" }, label = { Text("Studenovodní") })
                }
                OutlinedTextField(
                    temp, { temp = it.filter { c -> c.isDigit() || c == ',' || c == '.' }.take(4) },
                    label = { Text("Teplota vody °C (nepovinné)") }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                )
                if (initial == null) {
                    Text(
                        "Krmení se nastaví na 11:00 každý den – změníš ho v detailu akvária.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(enabled = valid, onClick = { onSave(name.trim(), volInt!!, type, if (temp.isBlank()) null else tempD) }) { Text("Uložit") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Zrušit") } },
    )
}

/** Nápověda k hravému pozadí. */
@Composable
private fun PlayHint() {
    GlassCard(Modifier.fillMaxWidth(), style = GlassStyle.Light, shape = RoundedCornerShape(22.dp)) {
        Text(
            "💡 Pozadí je živé akvárium: ťukni do vody a rybky uplavou, podrž prst a nasypeš jim krmení. A občas proplave zlatá rybka – chytíš ji? ⭐",
            style = MaterialTheme.typography.bodySmall,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
        )
    }
}
