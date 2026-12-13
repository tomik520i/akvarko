package cz.opicebot.akvarko.ui.species

import cz.opicebot.akvarko.i18n.tr
import cz.opicebot.akvarko.i18n.AppLang
import cz.opicebot.akvarko.i18n.groupName
import cz.opicebot.akvarko.ui.IconLine
import cz.opicebot.akvarko.ui.WarnColor
import cz.opicebot.akvarko.ui.community.SpeciesCommunitySection
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material.icons.rounded.SetMeal
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material.icons.rounded.Waves
import androidx.compose.material.icons.rounded.Dangerous
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.SportsMma
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.material.icons.rounded.Hub
import cz.opicebot.akvarko.ui.community.LocalOpenMap
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.ui.graphics.Color
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.CircleShape
import kotlinx.coroutines.launch
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.Lock
import cz.opicebot.akvarko.data.adminSpeciesQueue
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import cz.opicebot.akvarko.AppGraph
import cz.opicebot.akvarko.compat.Compatibility.fmt
import cz.opicebot.akvarko.data.Species
import cz.opicebot.akvarko.ui.EmptyState
import cz.opicebot.akvarko.ui.KeyValue
import cz.opicebot.akvarko.ui.SectionTitle

/** Vyhledávací pole používané v seznamu ryb i při přidávání do akvária. */
@Composable
fun SpeciesSearchField(query: String, onChange: (String) -> Unit, modifier: Modifier = Modifier) {
    OutlinedTextField(
        value = query,
        onValueChange = onChange,
        modifier = modifier.fillMaxWidth().glass(LocalBackdrop.current, RoundedCornerShape(28.dp), glassSurfaceColor(GlassStyle.Light), GlassStyle.Light),
        singleLine = true,
        placeholder = { Text(tr("Hledat: neonka, guppy, Betta…", "Search: neon, guppy, Betta…")) },
        leadingIcon = { Icon(Icons.Default.Search, null) },
        trailingIcon = { if (query.isNotEmpty()) IconButton(onClick = { onChange("") }) { Icon(Icons.Default.Clear, tr("Smazat", "Clear")) } },
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        shape = RoundedCornerShape(28.dp),
        colors = OutlinedTextFieldDefaults.colors(unfocusedBorderColor = Color.Transparent, focusedBorderColor = MaterialTheme.colorScheme.primary),
    )
}

/** Řádek s fotkou, názvem a hlavními parametry. */
@Composable
fun SpeciesRow(s: Species, onClick: () -> Unit, trailing: (@Composable () -> Unit)? = null) {
    GlassCard(Modifier.fillMaxWidth(), onClick = onClick, style = GlassStyle.Light, shape = RoundedCornerShape(22.dp)) {
        Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
            SpeciesImage(s.id, Modifier.size(width = 92.dp, height = 69.dp).clip(RoundedCornerShape(16.dp)))
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(s.name, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                if (s.latin.isNotBlank()) Text(s.latin, style = MaterialTheme.typography.bodySmall, fontStyle = FontStyle.Italic, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (s.local) LocalBadge(Modifier.padding(vertical = 2.dp), short = true)
                if (s.community) {
                    Row(Modifier.padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                        CommunityBadge(s)
                        Spacer(Modifier.width(8.dp))
                        RatingLine(s)
                    }
                }
                Text(
                    "${fmt(s.tMin)}–${fmt(s.tMax)} °C · ${fmt(s.size)} cm · " + tr("od", "from") + " ${s.vol} l" + if (s.school > 0 && s.isFish) " · " + tr("hejno", "group") + " ${s.school}+" else "",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (trailing != null) trailing()
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SpeciesListScreen(onOpen: (String) -> Unit, onAdd: () -> Unit = {}, onQueue: () -> Unit = {}, onAddLocal: () -> Unit = {}) {
    var query by rememberSaveable { mutableStateOf("") }
    var byRating by rememberSaveable { mutableStateOf(false) }
    val repo = AppGraph.species
    val data by repo.state.collectAsStateWithLifecycle()
    val settings by AppGraph.settings.flow.collectAsStateWithLifecycle(initialValue = null)
    val verified = settings?.verified == true
    val admin = settings?.isAdmin == true
    var waterFilter by rememberSaveable { mutableIntStateOf(0) }   // 0 vše, 1 sladkovodní, 2 mořské
    val found = remember(query, data, waterFilter) {
        data.search(query).filter { waterFilter == 0 || (waterFilter == 2) == it.isMarine }
    }
    val hasCommunity = remember(data) { data.community.isNotEmpty() }
    val results = if (byRating && hasCommunity) {
        remember(found) { found.filter { it.community }.sortedWith(compareByDescending<Species> { it.rating ?: -1.0 }.thenByDescending { it.ratings }.thenBy { it.name }) }
    } else found
    var queueCount by remember { mutableStateOf<Int?>(null) }

    LaunchedEffect(Unit) { repo.refreshIfStale() }
    LaunchedEffect(admin) {
        queueCount = if (admin) runCatching { AppGraph.api.adminSpeciesQueue().total }.getOrNull() else null
    }

    GlassPage(title = tr("Databáze ryb", "Species")) {
        SpeciesSearchField(query, { query = it }, Modifier.padding(horizontal = 16.dp, vertical = 8.dp))
        LazyColumn(
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = LocalNavInset.current + 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item(key = "add") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        GlassButton(onClick = onAddLocal) {
                            Icon(Icons.Rounded.Tune, null, Modifier.size(18.dp))
                            Text(tr("Vlastní druh", "Custom species"))
                        }
                        GlassButton(onClick = onAdd, enabled = verified, tint = MaterialTheme.colorScheme.primary) {
                            Icon(Icons.Rounded.Add, null, Modifier.size(18.dp))
                            Text(tr("Přidat druh do knihovny", "Add a species to the library"))
                        }
                    }
                    Text(
                        tr("Vlastní druh je jen u tebe, druh v knihovně uvidí všichni.", "A custom species stays with you, a library species is public."),
                        style = MaterialTheme.typography.bodySmall, color = OnOceanMuted, modifier = Modifier.padding(start = 6.dp),
                    )
                    if (!verified && settings != null) VerifyHintOnOcean()
                    if (admin) {
                        GlassButton(onClick = onQueue) {
                            Icon(Icons.Rounded.AdminPanelSettings, null, Modifier.size(18.dp))
                            Text(tr("Ke schválení", "To review") + (queueCount?.let { " ($it)" } ?: ""))
                        }
                    }
                    GlassSegmented(
                        listOf(tr("Vše", "All"), tr("Sladkovodní", "Freshwater"), tr("Mořské", "Marine")),
                        waterFilter, { waterFilter = it },
                    )
                    if (hasCommunity) {
                        GlassSegmented(
                            listOf(tr("Podle skupin", "By group"), tr("Komunitní podle hodnocení", "Community by rating")),
                            if (byRating) 1 else 0, { byRating = it == 1 },
                        )
                    }
                }
            }
            if (results.isEmpty()) {
                item(key = "empty") {
                    Text(
                        if (byRating) tr("Zatím žádné komunitní druhy.", "No community species yet.")
                        else tr("Nic nenalezeno. Zkus jiný název – český, anglický nebo latinský.", "Nothing found. Try another name – English, Czech or Latin."),
                        style = MaterialTheme.typography.bodyMedium, color = OnOceanMuted, modifier = Modifier.padding(top = 24.dp, start = 6.dp),
                    )
                }
            } else if (query.isBlank() && !byRating) {
                data.groups.forEach { g ->
                    val inGroup = results.filter { it.group == g }
                    if (inGroup.isEmpty()) return@forEach
                    item(key = "h-$g") { SectionTitle(groupName(g)) }
                    items(inGroup, key = { it.id }) { s -> SpeciesRow(s, { onOpen(s.id) }) }
                }
            } else {
                items(results, key = { it.id }) { s -> SpeciesRow(s, { onOpen(s.id) }) }
            }
            item {
                Text(
                    tr("Údaje jsou orientační. Fotky: Wikimedia Commons (autoři a licence v detailu). Komunitní druhy přidávají uživatelé.", "The data is indicative. Photos: Wikimedia Commons (authors and licences in the detail). Community species are added by users."),
                    style = MaterialTheme.typography.labelSmall,
                    color = OnOceanMuted,
                    modifier = Modifier.padding(top = 12.dp, start = 6.dp),
                )
            }
        }
    }
}

@Composable
private fun VerifyHintOnOcean() {
    Row(Modifier.padding(start = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Rounded.Lock, null, Modifier.size(14.dp), tint = OnOceanMuted)
        Spacer(Modifier.width(6.dp))
        Text(
            tr("Přidávat druhy mohou ověřené účty: Nastavení → Účet.", "Only verified accounts can add species: Settings → Account."),
            style = MaterialTheme.typography.bodySmall, color = OnOceanMuted,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SpeciesDetailScreen(
    speciesId: String, onBack: () -> Unit, onOpenSpecies: (String) -> Unit = {}, onEdit: (String) -> Unit = {}, onTryInPlayground: (String) -> Unit = {},
    onEditLocal: (String) -> Unit = {}, onMakeOwn: (String) -> Unit = {}, onPublishLocal: (String) -> Unit = {},
) {
    val data by AppGraph.species.state.collectAsStateWithLifecycle()
    val s = data[speciesId]
    val context = LocalContext.current
    GlassPage(
        title = s?.shortName ?: tr("Druh", "Species"),
        onBack = onBack,
        backIcon = Icons.AutoMirrored.Filled.ArrowBack,
    ) {
        if (s == null) {
            EmptyState(Icons.Rounded.SearchOff, tr("Druh nenalezen", "Species not found"), "")
            return@GlassPage
        }
        val credit = remember(s.id) { SpeciesImages.credit(context, s.id) }
        Column(Modifier.verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, bottom = LocalNavInset.current + 24.dp)) {
            GlassCard(Modifier.fillMaxWidth(), style = GlassStyle.Hero, shape = RoundedCornerShape(30.dp)) {
                SpeciesImage(s.id, Modifier.fillMaxWidth().aspectRatio(4f / 3f).padding(6.dp).clip(RoundedCornerShape(24.dp)))
                if (credit != null) {
                    Text(
                        tr("Foto", "Photo") + ": ${credit.author} · ${credit.license} · Wikimedia Commons",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(enabled = credit.page.isNotBlank()) {
                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(credit.page)))
                            }
                            .padding(start = 16.dp, end = 16.dp, bottom = 10.dp),
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            GlassCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(18.dp)) {
                    Text(s.name, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                    if (s.local) LocalBadge(Modifier.padding(vertical = 4.dp))
                    if (s.community) {
                        Row(Modifier.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                            CommunityBadge(s)
                            Spacer(Modifier.width(8.dp))
                            RatingLine(s)
                        }
                    }
                    if (s.latin.isNotBlank()) Text(s.latin, style = MaterialTheme.typography.titleMedium, fontStyle = FontStyle.Italic, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    val aka = (if (AppLang.isEn) listOf(s.cz) else emptyList()) + s.aka
                    if (aka.isNotEmpty()) {
                        Text(tr("Také: ", "Also: ") + aka.joinToString(", "), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Spacer(Modifier.height(12.dp))
                    Row {
                        Column(Modifier.weight(1f)) {
                            KeyValue(tr("Teplota", "Temperature"), "${fmt(s.tMin)}–${fmt(s.tMax)} °C")
                            KeyValue(tr("Velikost", "Size"), tr("až ${fmt(s.size)} cm", "up to ${fmt(s.size)} cm"))
                            KeyValue(tr("Povaha", "Temperament"), s.temperLabel)
                        }
                        Column(Modifier.weight(1f)) {
                            KeyValue("pH", "${fmt(s.phMin)}–${fmt(s.phMax)}")
                            KeyValue(tr("Akvárium", "Tank"), tr("od ${s.vol} l", "from ${s.vol} l"))
                            KeyValue(tr("Kde plave", "Swims"), s.layerLabel)
                            KeyValue(tr("Skupina", "Group"), if (s.school > 0) tr("aspoň ${s.school} ks", "at least ${s.school}") else tr("jednotlivě / páry", "single / pairs"))
                        }
                    }
                    KeyValue(tr("Krmení – mláďata", "Feeding – juveniles"), s.feedFreqText(true))
                    if (s.feedJNoteText.isNotBlank()) Text(s.feedJNoteText, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    KeyValue(tr("Krmení – dospělí", "Feeding – adults"), s.feedFreqText(false))
                    if (s.feedANoteText.isNotBlank()) Text(s.feedANoteText, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }

            GlassButton(onClick = { onTryInPlayground(s.id) }, modifier = Modifier.padding(top = 12.dp)) {
                Icon(Icons.Rounded.SetMeal, null, Modifier.size(18.dp))
                Text(tr("Vyzkoušet v zkušebním akváriu", "Try in the playground"))
            }
            if (!s.local) {
                GlassButton(onClick = { onMakeOwn(s.id) }, modifier = Modifier.padding(top = 8.dp)) {
                    Icon(Icons.Rounded.Tune, null, Modifier.size(18.dp))
                    Text(tr("Udělat si vlastní verzi", "Make my own version"))
                }
            } else {
                LocalSpeciesActions(s, onEdit = { onEditLocal(s.id) }, onPublish = { onPublishLocal(s.id) }, onDeleted = onBack)
            }
            // mapa funguje i bez sítě (jen podle pravidel) – tlačítko proto nezávisí na komunitních datech
            val openMap = LocalOpenMap.current
            GlassButton(onClick = { openMap(s.id) }, modifier = Modifier.padding(top = 8.dp)) {
                Icon(Icons.Rounded.Hub, null, Modifier.size(18.dp))
                Text(tr("S kým se snese – mapa", "Who it gets along with – map"))
            }

            cz.opicebot.akvarko.ui.ai.AskAiButton(cz.opicebot.akvarko.ai.AskAiContext(species = s), listOf(cz.opicebot.akvarko.ai.AskIntent.SPECIES_CHECK), Modifier.padding(top = 8.dp))

            val flags = buildList {
                if (s.isAmphibian) add(Icons.Rounded.Warning to tr("Obojživelník – nepatří do akvária s rybami", "Amphibian – not for tanks with fish"))
                if (s.nip) add(Icons.Rounded.ContentCut to tr("Okusuje ploutve ostatním rybám", "Nips other fish’s fins"))
                if (s.longFins) add(Icons.Rounded.Waves to tr("Má dlouhé ploutve – nedávat k okusovačům", "Long fins – keep away from fin nippers"))
                if (s.pred > 0) add(Icons.Rounded.Dangerous to tr("Dravec – sežere ryby menší než cca ${fmt(s.size * s.pred)} cm", "Predator – eats fish smaller than about ${fmt(s.size * s.pred)} cm"))
                if (s.shrimp == 2) add(Icons.Rounded.Restaurant to tr("Loví i dospělé krevetky", "Hunts adult shrimp too"))
                if (s.shrimp == 1) add(Icons.Rounded.Restaurant to tr("Loví mladé krevetky", "Hunts baby shrimp"))
                if (s.snails) add(Icons.Rounded.Restaurant to tr("Požírá šneky", "Eats snails"))
                if (s.males) add(Icons.Rounded.SportsMma to tr("Samci jsou mezi sebou agresivní", "Males are aggressive to each other"))
            }
            if (flags.isNotEmpty()) {
                SectionTitle(tr("Na co si dát pozor", "Watch out for"))
                GlassCard(Modifier.fillMaxWidth(), style = GlassStyle.Light) {
                    Column(Modifier.padding(16.dp)) {
                        flags.forEach { (icon, text) -> IconLine(icon, text, style = MaterialTheme.typography.bodyMedium, tint = WarnColor, modifier = Modifier.padding(vertical = 3.dp)) }
                    }
                }
            }
            if (s.dietText.isNotBlank() || s.noteText.isNotBlank()) {
                SectionTitle(tr("Péče", "Care"))
                GlassCard(Modifier.fillMaxWidth(), style = GlassStyle.Light) {
                    Column(Modifier.padding(16.dp)) {
                        if (s.dietText.isNotBlank()) {
                            Text(tr("Potrava", "Diet"), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                            Text(s.dietText, style = MaterialTheme.typography.bodyMedium)
                        }
                        if (s.noteText.isNotBlank()) {
                            Spacer(Modifier.height(8.dp))
                            Text(tr("Poznámka", "Note"), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                            Text(s.noteText, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }
            if (!s.local) {
                SpeciesCommunityLibrary(s, onEdit = { onEdit(s.id) }, onRemoved = onBack)
                SpeciesCommunitySection(s, onOpenSpecies)
            }
        }
    }
}

/** Štítek „Vlastní druh“ (jen v telefonu). */
@Composable
internal fun LocalBadge(modifier: Modifier = Modifier, short: Boolean = false) {
    val color = MaterialTheme.colorScheme.tertiary
    Row(
        modifier.clip(CircleShape).background(color.copy(alpha = 0.18f)).padding(horizontal = 8.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Rounded.PhoneAndroid, null, Modifier.size(13.dp), tint = color)
        Spacer(Modifier.width(4.dp))
        Text(
            if (short) tr("vlastní", "custom") else tr("Vlastní druh – jen u tebe", "Custom species – only yours"),
            style = MaterialTheme.typography.labelSmall, color = color, fontWeight = FontWeight.SemiBold,
        )
    }
}

/** Upravit / smazat / zveřejnit vlastní druh. */
@Composable
private fun LocalSpeciesActions(s: Species, onEdit: () -> Unit, onPublish: () -> Unit, onDeleted: () -> Unit) {
    val scope = rememberCoroutineScope()
    val settings by AppGraph.settings.flow.collectAsStateWithLifecycle(initialValue = null)
    val stock by AppGraph.dao.observeAllStock().collectAsStateWithLifecycle(initialValue = emptyList())
    val aquariums by AppGraph.dao.observeAll().collectAsStateWithLifecycle(initialValue = emptyList())
    var confirm by remember { mutableStateOf(false) }
    val usedIn = remember(stock, aquariums, s.id) {
        val ids = stock.filter { it.speciesId == s.id }.map { it.aquariumId }.toSet()
        aquariums.filter { it.id in ids }.map { it.name }
    }
    Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        GlassButton(onClick = onEdit) {
            Icon(Icons.Rounded.Edit, null, Modifier.size(18.dp))
            Text(tr("Upravit", "Edit"))
        }
        GlassButton(onClick = { confirm = true }) {
            Icon(Icons.Rounded.Delete, null, Modifier.size(18.dp))
            Text(tr("Smazat", "Delete"))
        }
    }
    if (settings?.verified == true) {
        GlassButton(onClick = onPublish, modifier = Modifier.padding(top = 8.dp)) {
            Icon(Icons.Rounded.Public, null, Modifier.size(18.dp))
            Text(tr("Zveřejnit v knihovně", "Publish to the library"))
        }
    } else if (settings != null) {
        Text(
            tr("Zveřejnit může ověřený účet (Nastavení → Účet).", "Only a verified account can publish (Settings → Account)."),
            style = MaterialTheme.typography.bodySmall, color = OnOceanMuted, modifier = Modifier.padding(top = 8.dp, start = 6.dp),
        )
    }
    if (confirm) {
        if (usedIn.isNotEmpty()) {
            val names = usedIn.joinToString(", ")
            AlertDialog(
                onDismissRequest = { confirm = false },
                title = { Text(s.shortName) },
                text = { Text(tr("Tento druh máš v akváriu: $names. Nejdřív ho z nich odeber.", "This species is in: $names. Remove it from them first.")) },
                confirmButton = { TextButton(onClick = { confirm = false }) { Text("OK") } },
            )
        } else {
            AlertDialog(
                onDismissRequest = { confirm = false },
                title = { Text(tr("Smazat vlastní druh?", "Delete custom species?")) },
                text = { Text(tr("Druh „${s.shortName}“ se smaže z telefonu. Nejde to vrátit.", "“${s.shortName}” will be deleted from this phone. This can’t be undone.")) },
                confirmButton = {
                    TextButton(onClick = {
                        confirm = false
                        scope.launch { AppGraph.species.deleteLocal(s.id); onDeleted() }
                    }) { Text(tr("Smazat", "Delete")) }
                },
                dismissButton = { TextButton(onClick = { confirm = false }) { Text(tr("Zrušit", "Cancel")) } },
            )
        }
    }
}
