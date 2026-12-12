package cz.opicebot.akvarko.ui.playground

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.rounded.MenuBook
import cz.opicebot.akvarko.ai.AskAiContext
import cz.opicebot.akvarko.ai.AskIntent
import cz.opicebot.akvarko.data.WaterType
import cz.opicebot.akvarko.ui.ai.AskAiButton
import cz.opicebot.akvarko.ui.ai.AskAiChip
import cz.opicebot.akvarko.ui.guide.Guide
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material.icons.rounded.SetMeal
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cz.opicebot.akvarko.AppGraph
import cz.opicebot.akvarko.compat.Compatibility
import cz.opicebot.akvarko.compat.Level
import cz.opicebot.akvarko.compat.StockItem
import cz.opicebot.akvarko.data.AquariumActions
import cz.opicebot.akvarko.data.Species
import cz.opicebot.akvarko.i18n.tr
import cz.opicebot.akvarko.ui.EmptyState
import cz.opicebot.akvarko.ui.IconLine
import cz.opicebot.akvarko.ui.SectionTitle
import cz.opicebot.akvarko.ui.color
import cz.opicebot.akvarko.ui.glass.GlassButton
import cz.opicebot.akvarko.ui.glass.GlassCard
import cz.opicebot.akvarko.ui.glass.GlassPage
import cz.opicebot.akvarko.ui.glass.GlassStyle
import cz.opicebot.akvarko.ui.glass.LocalNavInset
import cz.opicebot.akvarko.ui.glass.OceanLife
import cz.opicebot.akvarko.ui.glass.OnOceanMuted
import cz.opicebot.akvarko.ui.icon
import cz.opicebot.akvarko.ui.species.SpeciesImage
import cz.opicebot.akvarko.ui.species.SpeciesRow
import cz.opicebot.akvarko.ui.species.SpeciesSearchField
import kotlinx.coroutines.launch

/**
 * Rozpracované zkušební akvárium. Žije jen v paměti běžící appky (nic se neukládá do databáze);
 * po zabití procesu ho obnoví `rememberSaveable` na obrazovce.
 */
object PlaygroundState {
    var volume by mutableStateOf("100")
    var water by mutableStateOf("TROPICAL")
    var temp by mutableStateOf("")
    var stock by mutableStateOf<List<Pair<String, Int>>>(emptyList())

    /** True, dokud je obrazovka otevřená – pozadí pak může ukazovat ryby ze zkušebního akvária. */
    var active by mutableStateOf(false)

    /** Nastavilo se už něco (a tedy se nemá přepsat uloženým stavem po obnově procesu)? */
    var touched = false

    val volumeInt get() = volume.toIntOrNull()?.takeIf { it in 1..10000 }
    val tempDouble get() = temp.replace(',', '.').toDoubleOrNull()?.takeIf { it in 5.0..40.0 }
    /** Typická teplota pro typ vody – pravidla typ vody neznají, takže bez zadané teploty počítáme s ní (jako web). */
    val defaultTemp get() = WaterType.defaultTemp(water)
    val effectiveTemp get() = tempDouble ?: defaultTemp

    fun clear() { volume = "100"; water = "TROPICAL"; temp = ""; stock = emptyList() }

    fun setCount(id: String, count: Int) {
        touched = true
        stock = if (count <= 0) stock.filterNot { it.first == id }
        else if (stock.any { it.first == id }) stock.map { if (it.first == id) id to count else it }
        else stock + (id to count)
    }

    /**
     * Pro pozadí (AppNav): ryby zkušebního akvária (id + počty), nebo null když obrazovka není otevřená
     * či je akvárium bez ryb. Zároveň zaregistruje vrstvu a velikost druhů pro `OceanLife`.
     */
    fun oceanStock(): List<Pair<String, Int>>? {
        if (!active) return null
        val sp = AppGraph.species
        val list = stock.mapNotNull { (id, n) ->
            val s = sp[id] ?: return@mapNotNull null
            if (s.kind != "fish" && s.kind != "amphibian") return@mapNotNull null
            OceanLife.SPECIES_INFO[id] = s.layer to s.size.toFloat()
            id to n
        }
        return list.ifEmpty { null }
    }

    fun encode(): String = listOf(volume, water, temp, stock.joinToString(",") { "${it.first}:${it.second}" }).joinToString("|")

    fun decode(s: String) {
        val p = s.split("|")
        if (p.size < 4) return
        volume = p[0]; water = p[1]; temp = p[2]
        stock = p[3].split(",").mapNotNull {
            val i = it.lastIndexOf(':')
            val n = if (i > 0) it.substring(i + 1).toIntOrNull() else null
            if (n != null && n > 0) it.substring(0, i) to n else null
        }
        touched = true
    }
}

private class Preset(val title: String, val volume: Int, val water: String, val temp: String, val stock: List<Pair<String, Int>>)

private fun troublePreset() = Preset(
    tr("Problémová kombinace", "Troublesome mix"), 60, "TROPICAL", "26",
    listOf("betta-splendens" to 2, "puntigrus-tetrazona" to 6, "neocaridina-davidi" to 5, "pterophyllum-scalare" to 2),
)

@Composable
fun PlaygroundScreen(onBack: () -> Unit, onCreated: (aquariumId: Long) -> Unit, initialSpeciesId: String? = null, onGuide: () -> Unit = {}) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val speciesData by AppGraph.species.state.collectAsStateWithLifecycle()
    val st = PlaygroundState

    // obnova po zabití procesu + zápis stavu pro příští obnovu
    var snapshot by rememberSaveable { mutableStateOf("") }
    var initialConsumed by rememberSaveable { mutableStateOf(false) }
    remember { if (!st.touched && snapshot.isNotEmpty()) st.decode(snapshot); true }
    snapshot = st.encode()

    DisposableEffect(Unit) {
        st.active = true
        onDispose { st.active = false }
    }
    LaunchedEffect(Unit) { AppGraph.species.refreshIfStale() }
    LaunchedEffect(initialSpeciesId, speciesData) {
        val id = initialSpeciesId
        if (id != null && !initialConsumed && speciesData[id] != null) {
            initialConsumed = true
            if (st.stock.none { it.first == id }) st.setCount(id, maxOf(speciesData[id]!!.school, 1))
        }
    }

    var picking by rememberSaveable { mutableStateOf(false) }
    var showCreate by rememberSaveable { mutableStateOf(false) }
    var query by rememberSaveable { mutableStateOf("") }

    BackHandler(enabled = picking) { picking = false }

    val items = remember(st.stock, speciesData) { st.stock.mapNotNull { (id, n) -> speciesData[id]?.let { StockItem(it, n) } } }
    val volumeL = st.volumeInt
    val report = remember(items, volumeL, st.temp, st.water) {
        if (volumeL == null) null else Compatibility.analyze(volumeL, st.effectiveTemp, items, st.water)
    }
    val presets = remember(speciesData, cz.opicebot.akvarko.i18n.AppLang.code) {
        // dvě osvědčené kombinace pro začátečníky z průvodce (teplá + studená sladká) + varovný příklad
        val combos = Guide.combos(context).filter { it.level == "beginner" }
        val picked = (combos.filter { it.water == "TROPICAL" }.take(1) + combos.filter { it.water == "COLD" }.take(1)).ifEmpty { combos.take(2) }
        picked.map { Preset(it.title, it.volume, it.water, Compatibility.fmt(it.temp), it.stock) } + troublePreset()
    }

    val matches = remember(items, volumeL, st.temp, st.water, speciesData) {
        if (volumeL == null) emptyList() else bestMatches(volumeL, st.effectiveTemp, st.water, items, speciesData.all)
    }

    if (picking) {
        val results = remember(query, speciesData) { speciesData.search(query) }
        GlassPage(title = tr("Přidat do zkušebního akvária", "Add to the playground"), onBack = { picking = false }, backIcon = Icons.AutoMirrored.Filled.ArrowBack) {
            SpeciesSearchField(query, { query = it }, Modifier.padding(horizontal = 16.dp, vertical = 8.dp))
            if (results.isEmpty()) {
                EmptyState(Icons.Rounded.SearchOff, tr("Nic nenalezeno", "Nothing found"), tr("Zkus jiný název – český, anglický nebo latinský.", "Try another name – English, Czech or Latin."))
            } else {
                LazyColumn(contentPadding = PaddingValues(16.dp, 4.dp, 16.dp, LocalNavInset.current + 24.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(results, key = { it.id }) { s ->
                        val have = st.stock.firstOrNull { it.first == s.id }?.second
                        SpeciesRow(s, onClick = {
                            if (have == null) st.setCount(s.id, maxOf(s.school, 1))
                            picking = false
                        }) {
                            if (have != null) Text(tr("máš $have", "you have $have"), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            }
        }
        return
    }

    GlassPage(
        title = tr("Zkušební akvárium", "Playground"),
        onBack = onBack,
        backIcon = Icons.AutoMirrored.Filled.ArrowBack,
    ) {
        LazyColumn(
            contentPadding = PaddingValues(16.dp, 4.dp, 16.dp, LocalNavInset.current + 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "intro") {
                Text(
                    tr("Nanečisto si poskládej akvárium a hned uvidíš, jestli se ryby snesou. Nic se neukládá.",
                        "Build a tank as a rehearsal and see right away whether the fish get along. Nothing is saved."),
                    style = MaterialTheme.typography.bodyMedium, color = OnOceanMuted, modifier = Modifier.padding(horizontal = 6.dp),
                )
            }
            item(key = "presets") {
                Column {
                    SectionTitle(tr("Rychlé nápady", "Quick ideas"), Modifier.padding(top = 4.dp))
                    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        presets.forEach { p ->
                            GlassButton(onClick = {
                                st.touched = true
                                st.volume = p.volume.toString(); st.water = p.water; st.temp = p.temp; st.stock = p.stock
                            }, height = 40.dp, horizontalPadding = 12.dp, modifier = Modifier.widthIn(max = 220.dp)) {
                                Text(p.title, style = MaterialTheme.typography.labelMedium, maxLines = 2)
                            }
                        }
                    }
                    GlassButton(onClick = onGuide, height = 40.dp, horizontalPadding = 12.dp, modifier = Modifier.padding(top = 8.dp)) {
                        Icon(Icons.Rounded.MenuBook, null, Modifier.size(18.dp))
                        Text(tr("Osvědčené kombinace", "Proven combinations"), style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
            item(key = "setup") {
                GlassCard(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(tr("Nádrž", "Tank"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        OutlinedTextField(
                            st.volume, { st.touched = true; st.volume = it.filter(Char::isDigit).take(5) },
                            label = { Text(tr("Objem (litry)", "Volume (litres)")) }, singleLine = true,
                            isError = volumeL == null, modifier = Modifier.fillMaxWidth(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            WaterType.entries.forEach { w ->
                                FilterChip(
                                    st.water == w.id, { st.touched = true; st.water = w.id },
                                    label = { Text(w.title) }, leadingIcon = { Icon(w.icon, null, Modifier.size(18.dp)) },
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                            Text(WaterType.of(st.water).subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        OutlinedTextField(
                            st.temp, { st.touched = true; st.temp = it.filter { c -> c.isDigit() || c == ',' || c == '.' }.take(4) },
                            label = { Text(tr("Teplota vody °C (nepovinné)", "Water temperature °C (optional)")) }, singleLine = true,
                            placeholder = { Text(Compatibility.fmt(st.defaultTemp)) },
                            supportingText = { if (st.tempDouble == null) Text(tr("Bez zadání počítám s typickými ${Compatibility.fmt(st.defaultTemp)} °C.", "If empty, a typical ${Compatibility.fmt(st.defaultTemp)} °C is assumed.")) },
                            modifier = Modifier.fillMaxWidth(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        )
                    }
                }
            }
            item(key = "stock-title") { SectionTitle(tr("Obyvatelé", "Inhabitants"), Modifier.padding(top = 0.dp)) }
            items(st.stock, key = { "s-" + it.first }) { (id, n) ->
                val s = speciesData[id]
                if (s != null) {
                    GlassCard(Modifier.fillMaxWidth(), style = GlassStyle.Light, shape = RoundedCornerShape(22.dp)) {
                        Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                            SpeciesImage(s.id, Modifier.size(width = 64.dp, height = 48.dp).clip(RoundedCornerShape(12.dp)))
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                Text(s.name, style = MaterialTheme.typography.titleSmall, maxLines = 1)
                                Text(s.latin, style = MaterialTheme.typography.bodySmall, fontStyle = FontStyle.Italic, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                            }
                            IconButton(onClick = { st.setCount(id, n - 1) }, enabled = n > 1) { Icon(Icons.Default.Remove, tr("Méně", "Fewer")) }
                            Text(n.toString(), style = MaterialTheme.typography.titleMedium)
                            IconButton(onClick = { if (n < 99) st.setCount(id, n + 1) }) { Icon(Icons.Default.Add, tr("Více", "More")) }
                            IconButton(onClick = { st.setCount(id, 0) }) { Icon(Icons.Default.Close, tr("Odebrat", "Remove")) }
                        }
                    }
                }
            }
            item(key = "add") {
                GlassButton(onClick = { query = ""; picking = true }, tint = MaterialTheme.colorScheme.primary) {
                    Icon(Icons.Default.Add, null, Modifier.size(18.dp))
                    Text(tr("Přidat rybu", "Add a fish"))
                }
            }
            item(key = "result") {
                ResultCard(report, volumeL != null, items.isEmpty()) { i ->
                    AskAiChip(AskAiContext(volumeL, st.water, st.effectiveTemp, items, report, issue = "${i.title}: ${i.detail}"), AskIntent.ISSUE_EXPLAIN)
                }
            }
            if (volumeL != null) {
                item(key = "ask") {
                    AskAiButton(AskAiContext(volumeL = volumeL, waterType = st.water, temp = st.effectiveTemp, stock = items), listOf(AskIntent.PLAN_TANK), Modifier.fillMaxWidth())
                }
            }
            if (volumeL != null) {
                item(key = "matches") {
                    MatchesCard(matches, items.isEmpty(), report?.level == Level.BAD) { sp -> st.setCount(sp.id, maxOf(sp.school, 1)) }
                }
            }
            item(key = "actions") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    GlassButton(
                        onClick = { showCreate = true }, enabled = items.isNotEmpty() && volumeL != null,
                        tint = MaterialTheme.colorScheme.primary, height = 56.dp, modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(Icons.Rounded.SetMeal, null)
                        Text(tr("Založit doopravdy", "Create it for real"), fontWeight = FontWeight.SemiBold)
                    }
                    GlassButton(onClick = { st.clear() }, enabled = st.stock.isNotEmpty() || st.temp.isNotEmpty(), modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Rounded.DeleteSweep, null, Modifier.size(18.dp))
                        Text(tr("Vyčistit", "Clear"))
                    }
                }
            }
        }
    }

    if (showCreate && volumeL != null) {
        var name by rememberSaveable { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showCreate = false },
            title = { Text(tr("Založit akvárium", "Create aquarium")) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(name, { name = it.take(40) }, label = { Text(tr("Název", "Name")) }, placeholder = { Text(tr("např. Obývák", "e.g. Living room")) }, singleLine = true)
                    Text(
                        tr("Krmení se nastaví na 11:00 každý den – změníš ho v detailu akvária.", "Feeding is set to 11:00 every day – change it in the aquarium detail."),
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            },
            confirmButton = {
                TextButton(enabled = name.isNotBlank(), onClick = {
                    showCreate = false
                    val stockNow = st.stock
                    val vol = volumeL; val type = st.water; val temp = st.tempDouble
                    scope.launch {
                        val id = AquariumActions.create(context, name.trim(), vol, type, temp)
                        stockNow.forEach { (sid, n) -> AquariumActions.addStock(id, sid, n) }
                        // rovnou nastaví doporučené krmení podle vložené osádky
                        val items = AquariumActions.stockItems(cz.opicebot.akvarko.AppGraph.dao.stock(id))
                        if (items.isNotEmpty()) {
                            AquariumActions.applySuggestion(context, id, cz.opicebot.akvarko.compat.Compatibility.suggestedFeeding(items))
                        }
                        st.clear()
                        onCreated(id)
                    }
                }) { Text(tr("Založit", "Create")) }
            },
            dismissButton = { TextButton(onClick = { showCreate = false }) { Text(tr("Zrušit", "Cancel")) } },
        )
    }
}

@Composable
private fun ResultCard(report: cz.opicebot.akvarko.compat.Report?, volumeOk: Boolean, empty: Boolean, issueExtra: @Composable (cz.opicebot.akvarko.compat.Issue) -> Unit = {}) {
    GlassCard(Modifier.fillMaxWidth(), style = GlassStyle.Hero, shape = RoundedCornerShape(26.dp)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            when {
                !volumeOk -> Text(tr("Zadej objem nádrže (1–10000 l), ať můžu posoudit, jestli se tam ryby vejdou.", "Enter the tank volume (1–10000 l) so I can judge whether the fish fit."), style = MaterialTheme.typography.bodyMedium)
                empty || report == null -> Text(tr("Zatím je tu prázdno. Přidej první rybu nebo zkus některý z nápadů nahoře – výsledek se ukáže hned.", "Nothing here yet. Add a first fish or try one of the ideas above – the verdict shows up instantly."), style = MaterialTheme.typography.bodyMedium)
                else -> {
                    val lvl = report.level
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(lvl.icon(), null, Modifier.size(28.dp), tint = lvl.color())
                        Spacer(Modifier.width(10.dp))
                        Text(
                            when (lvl) {
                                Level.OK -> tr("Tahle parta se snese", "This crew gets along")
                                Level.WARN -> tr("Půjde to, ale dej si pozor", "It can work, but be careful")
                                Level.BAD -> tr("Takhle raději ne", "Better not like this")
                            },
                            style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = lvl.color(),
                        )
                    }
                    Text(
                        when (lvl) {
                            Level.OK -> tr("Nevidím žádný problém. Dej rybám hodně rostlin a úkrytů a nech nádrž před osazením zaběhnout.", "I see no problems. Give the fish plenty of plants and hiding places and let the tank cycle before stocking.")
                            Level.WARN -> tr("Jde spíš o drobnosti, které se dají vyřešit úpravou počtu ryb nebo zařízením nádrže.", "These are mostly small things you can fix by changing the numbers or the setup.")
                            Level.BAD -> tr("Něco tu vážně nesedí – ryby by trpěly nebo by se požíraly. Zkus některý druh vyměnit.", "Something is seriously off – the fish would suffer or eat each other. Try swapping a species.")
                        },
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    report.issues.forEach { i ->
                        Row(Modifier.padding(top = 4.dp), verticalAlignment = Alignment.Top) {
                            Icon(i.level.icon(), null, Modifier.padding(top = 2.dp).size(18.dp), tint = i.level.color())
                            Spacer(Modifier.width(8.dp))
                            Column {
                                Text(i.title, style = MaterialTheme.typography.titleSmall, color = i.level.color())
                                Text(i.detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                issueExtra(i)
                            }
                        }
                    }
                    Spacer(Modifier.height(2.dp))
                    val t = report.tempRange
                    val p = report.phRange
                    Text(
                        tr("Společná teplota: ", "Shared temperature: ") + (t?.let { "${Compatibility.fmt(it.start)}–${Compatibility.fmt(it.endInclusive)} °C" } ?: tr("žádná", "none")) +
                            "  ·  pH: " + (p?.let { "${Compatibility.fmt(it.start)}–${Compatibility.fmt(it.endInclusive)}" } ?: tr("žádné společné", "no overlap")),
                        style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium,
                    )
                    if (report.loadPercent > 0) {
                        val color = if (report.loadPercent > 150) Level.BAD.color() else if (report.loadPercent > 100) Level.WARN.color() else Level.OK.color()
                        IconLine(Icons.Rounded.SetMeal, tr("Zaplnění nádrže: odhad ${report.loadPercent} %", "Tank fullness: about ${report.loadPercent} %"), style = MaterialTheme.typography.bodyMedium)
                        LinearProgressIndicator(
                            progress = { (report.loadPercent / 150f).coerceIn(0f, 1f) },
                            modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)),
                            color = color,
                        )
                    }
                    Text(
                        tr("Odhad podle obecných pravidel – skutečné chování ryb se může lišit.", "An estimate based on general rules – real fish may behave differently."),
                        style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

private class Match(val species: Species, val reason: String, val detail: String)

/** Typ vody: rozsah druhu musí zahrnout zadanou teplotu, jinak typickou (studená 18 °C, tropická 25 °C). */
private fun waterOk(s: Species, water: String, temp: Double?): Boolean {
    val t = temp ?: WaterType.defaultTemp(water)
    val waterFits = if (water == "MARINE") s.isMarine || s.isBrackish else !s.isMarine
    return waterFits && s.tMin <= t && t <= s.tMax
}

private fun joinList(parts: List<String>, and: String): String =
    if (parts.size <= 1) parts.firstOrNull().orEmpty() else parts.dropLast(1).joinToString(", ") + " $and " + parts.last()

/**
 * Nejlepší shody: druhy z `Compatibility.suggestions` (nepřidají žádný nový problém) pro daný typ vody,
 * seřazené: ryby, mírumilovné, s rezervou v objemu, vrstva nádrže, kterou ještě nikdo neobývá, odolnější (širší teplota a pH).
 */
private fun bestMatches(volumeL: Int, temp: Double?, water: String, items: List<StockItem>, all: List<Species>, limit: Int = 8): List<Match> {
    val ok = Compatibility.suggestions(volumeL, temp, items, all.filter { waterOk(it, water, temp) }, Int.MAX_VALUE, water)
    val layers = items.map { it.species.layer }.toSet()
    val ranked = ok.sortedWith(
        compareBy<Species> { if (it.isFish) 0 else 1 }
            .thenBy { if (it.temper == "P") 0 else 1 }
            .thenBy { if (it.vol * 2 <= volumeL) 0 else 1 }
            .thenBy { if (it.layer in layers) 1 else 0 }
            .thenBy { -((it.tMax - it.tMin) + (it.phMax - it.phMin)) }
            .thenBy { it.name },
    ).take(limit)
    return ranked.map { s ->
        // uvádíme jen to, co analyze() u tohoto druhu opravdu ověřila
        val csParts = mutableListOf<String>(); val enParts = mutableListOf<String>()
        if (items.isNotEmpty() || temp != null) { csParts += "teplotou"; enParts += "temperature" }
        if (items.isNotEmpty()) { csParts += "pH"; enParts += "pH" }
        csParts += "objemem"; enParts += "volume"
        if (s.temper == "P") { csParts += "povahou"; enParts += "temperament" }
        val reason = tr("Sedí ${joinList(csParts, "i")}", "Fits ${joinList(enParts, "and")}")
        val detail = buildList {
            add("${Compatibility.fmt(s.tMin)}–${Compatibility.fmt(s.tMax)} °C")
            add("pH ${Compatibility.fmt(s.phMin)}–${Compatibility.fmt(s.phMax)}")
            if (s.school > 1) add(tr("hejno od ${s.school} ks", "group of ${s.school}+"))
        }.joinToString("  ·  ")
        Match(s, reason, detail)
    }
}

@Composable
private fun MatchesCard(matches: List<Match>, emptyTank: Boolean, bad: Boolean, onAdd: (Species) -> Unit) {
    Column {
        SectionTitle(tr("Nejlepší shody", "Best matches"), Modifier.padding(top = 4.dp))
        Text(
            when {
                bad -> tr("Nejdřív vyřeš problémy výš – tyhle druhy k nim aspoň nepřidají další.", "Fix the problems above first – at least these species won’t add new ones.")
                emptyTank -> tr("Dobré druhy pro začátek, které se do téhle nádrže vejdou. Klepni na + a přidej.", "Good starter species that fit this tank. Tap + to add.")
                else -> tr("Druhy, které se k tvé osádce hodí. Klepni na + a přidej.", "Species that suit your current stock. Tap + to add.")
            },
            style = MaterialTheme.typography.bodySmall, color = OnOceanMuted, modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
        )
        GlassCard(Modifier.fillMaxWidth(), style = GlassStyle.Light, shape = RoundedCornerShape(22.dp)) {
            if (matches.isEmpty()) {
                Text(
                    tr("Pro tuhle nádrž a osádku nenajdu nic bez rizika. Zkus jiný objem, teplotu nebo typ vody.", "I can’t find anything risk-free for this tank and stock. Try another volume, temperature or water type."),
                    style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(16.dp),
                )
            } else {
                Column(Modifier.padding(vertical = 6.dp)) {
                    matches.forEach { m ->
                        val s = m.species
                        Row(Modifier.fillMaxWidth().clickable { onAdd(s) }.padding(horizontal = 10.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                            SpeciesImage(s.id, Modifier.size(width = 64.dp, height = 48.dp).clip(RoundedCornerShape(12.dp)))
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                Text(s.name, style = MaterialTheme.typography.titleSmall, maxLines = 1)
                                Text(m.reason, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary, maxLines = 2)
                                Text(m.detail, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                            }
                            IconButton(onClick = { onAdd(s) }) { Icon(Icons.Default.Add, tr("Přidat ${s.name}", "Add ${s.name}")) }
                        }
                    }
                }
            }
        }
    }
}
