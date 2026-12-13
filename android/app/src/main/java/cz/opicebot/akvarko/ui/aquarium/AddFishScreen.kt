package cz.opicebot.akvarko.ui.aquarium

import cz.opicebot.akvarko.i18n.tr
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.rounded.ChildCare
import androidx.compose.material.icons.rounded.Spa
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.foundation.layout.size
import androidx.compose.material3.FilterChip
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cz.opicebot.akvarko.AppGraph
import cz.opicebot.akvarko.compat.Compatibility
import cz.opicebot.akvarko.compat.Issue
import cz.opicebot.akvarko.compat.Level
import cz.opicebot.akvarko.compat.StockItem
import cz.opicebot.akvarko.data.AquariumActions
import cz.opicebot.akvarko.data.Species
import cz.opicebot.akvarko.ui.EmptyState
import cz.opicebot.akvarko.ui.LevelDot
import cz.opicebot.akvarko.ui.color
import cz.opicebot.akvarko.ui.pieces
import cz.opicebot.akvarko.ui.species.SpeciesImage
import cz.opicebot.akvarko.ui.species.SpeciesRow
import cz.opicebot.akvarko.ui.species.SpeciesSearchField
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddFishScreen(
    aquariumId: Long,
    onDone: () -> Unit,
    onCreateOwn: (name: String, water: String) -> Unit = { _, _ -> },
    newLocalSpeciesId: String? = null,
    onNewLocalConsumed: () -> Unit = {},
) {
    val dao = AppGraph.dao
    val scope = rememberCoroutineScope()
    val aquarium by dao.observe(aquariumId).collectAsStateWithLifecycle(initialValue = null)
    val stock by dao.observeStock(aquariumId).collectAsStateWithLifecycle(initialValue = emptyList())
    var query by rememberSaveable { mutableStateOf("") }
    var picked by remember { mutableStateOf<Species?>(null) }
    val speciesData by AppGraph.species.state.collectAsStateWithLifecycle()
    val wt = aquarium?.waterType
    // druhy z jiného typu vody (mořské ve sladké nádrži a naopak) jdou na konec seznamu a mají štítek
    fun wrongWater(s: Species) = if (wt == "MARINE") s.isFresh else s.isMarine
    val results = remember(query, speciesData, wt) { speciesData.search(query).sortedBy { wrongWater(it) } }
    LaunchedEffect(Unit) { AppGraph.species.refreshIfStale() }
    // právě vytvořený vlastní druh rovnou nabídnout k přidání
    LaunchedEffect(newLocalSpeciesId, speciesData) {
        if (newLocalSpeciesId != null) {
            speciesData[newLocalSpeciesId]?.let { picked = it }
            onNewLocalConsumed()
        }
    }
    val createOwn = { onCreateOwn(query.trim(), wt ?: "TROPICAL") }

    GlassPage(
        title = tr("Přidat do: ", "Add to: ") + (aquarium?.name ?: ""),
        onBack = onDone,
        backIcon = Icons.AutoMirrored.Filled.ArrowBack,
    ) {
        SpeciesSearchField(query, { query = it }, Modifier.padding(horizontal = 16.dp, vertical = 8.dp))
        if (results.isEmpty()) {
            // tlačítko jako akce prázdného stavu (EmptyState zabírá celou plochu – pod ním by bylo mimo obrazovku)
            EmptyState(
                Icons.Rounded.SearchOff, tr("Nic nenalezeno", "Nothing found"),
                tr("Zkus jiný název – český, anglický nebo latinský. Nebo si ho ulož jako vlastní druh.", "Try another name – English, Czech or Latin. Or save it as a custom species."),
            ) {
                GlassButton(onClick = createOwn, tint = MaterialTheme.colorScheme.primary) {
                    Icon(Icons.Rounded.Tune, null, Modifier.size(18.dp))
                    Text(
                        if (query.isBlank()) tr("Vytvořit vlastní druh", "Create a custom species") else tr("Vytvořit vlastní druh „${query.trim()}“", "Create custom species “${query.trim()}”"),
                        maxLines = 2, textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    )
                }
            }
        } else {
            LazyColumn(contentPadding = PaddingValues(16.dp, 4.dp, 16.dp, LocalNavInset.current + 24.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(results, key = { it.id }) { s ->
                    val have = stock.firstOrNull { it.speciesId == s.id }?.count
                    SpeciesRow(s, onClick = { picked = s }) {
                        if (have != null) Text(tr("máš $have", "you have $have"), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                        else if (aquarium != null && wrongWater(s)) Text(
                            if (wt == "MARINE") tr("sladkovodní", "freshwater") else tr("mořský druh", "marine species"),
                            style = MaterialTheme.typography.labelMedium, color = Level.WARN.color(),
                        )
                    }
                }
                item(key = "own") {
                    GlassCard(Modifier.fillMaxWidth(), style = GlassStyle.Light) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(tr("Nenašel jsi svůj druh?", "Can’t find yours?"), style = MaterialTheme.typography.titleSmall)
                            GlassButton(onClick = createOwn) {
                                Icon(Icons.Rounded.Tune, null, Modifier.size(18.dp))
                                Text(tr("Vytvořit vlastní", "Create your own"))
                            }
                        }
                    }
                }
            }
        }
    }

    val a = aquarium
    picked?.let { s ->
        val current = AquariumActions.stockItems(stock)
        CountDialog(
            species = s,
            preview = { count ->
                if (a == null) emptyList() else {
                    val before = Compatibility.analyze(a.volumeL, a.targetTemp, current, a.waterType).issues.map { it.title }.toSet()
                    val merged = current.filter { it.species.id != s.id } +
                        StockItem(s, count + (current.firstOrNull { it.species.id == s.id }?.count ?: 0))
                    Compatibility.analyze(a.volumeL, a.targetTemp, merged, a.waterType).issues.filter { it.title !in before && s.id in it.speciesIds || (it.speciesIds.isEmpty() && it.title !in before) }
                }
            },
            onDismiss = { picked = null },
        ) { count, juvenile ->
            picked = null
            scope.launch {
                AquariumActions.addStock(aquariumId, s.id, count, juvenile)
                onDone()
            }
        }
    }
}

/** Výběr počtu kusů + náhled, co přidání způsobí. */
@Composable
fun CountDialog(
    species: Species,
    preview: ((Int) -> List<Issue>)? = null,
    onDismiss: () -> Unit,
    onConfirm: (Int, Boolean) -> Unit,
) {
    var count by remember { mutableIntStateOf(maxOf(species.school, 1)) }
    var juvenile by remember { mutableStateOf(false) }
    val issues = remember(count) { preview?.invoke(count) ?: emptyList() }
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { SpeciesImage(species.id, Modifier.width(160.dp).height(100.dp).clip(RoundedCornerShape(12.dp))) },
        title = { Text(species.name) },
        text = {
            Column {
                if (species.latin.isNotBlank()) Text(species.latin, fontStyle = FontStyle.Italic, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                    IconButton(onClick = { if (count > 1) count-- }) { Icon(Icons.Default.Remove, tr("Méně", "Fewer")) }
                    Text(pieces(count), style = MaterialTheme.typography.headlineSmall, modifier = Modifier.padding(horizontal = 12.dp))
                    IconButton(onClick = { if (count < 999) count++ }) { Icon(Icons.Default.Add, tr("Více", "More")) }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)) {
                    FilterChip(!juvenile, { juvenile = false }, label = { Text(tr("Dospělí", "Adults")) }, leadingIcon = { Icon(Icons.Rounded.Spa, null, Modifier.size(18.dp)) })
                    FilterChip(juvenile, { juvenile = true }, label = { Text(tr("Mláďata", "Juveniles")) }, leadingIcon = { Icon(Icons.Rounded.ChildCare, null, Modifier.size(18.dp)) })
                }
                if (species.school > 0) {
                    Text(tr("Doporučeno aspoň ${species.school} ks.", "At least ${species.school} recommended."), style = MaterialTheme.typography.bodySmall)
                }
                if (preview != null) {
                    Spacer(Modifier.height(8.dp))
                    if (issues.isEmpty()) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            LevelDot(Level.OK); Spacer(Modifier.width(8.dp))
                            Text(tr("S tvou osádkou se snese.", "Gets along with your fish."), style = MaterialTheme.typography.bodyMedium)
                        }
                    } else {
                        issues.take(4).forEach { i ->
                            Row(Modifier.padding(vertical = 3.dp)) {
                                LevelDot(i.level, Modifier.padding(top = 5.dp)); Spacer(Modifier.width(8.dp))
                                Text(i.title, style = MaterialTheme.typography.bodyMedium, color = i.level.color())
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = { onConfirm(count, juvenile) }) { Text(tr("Přidat", "Add")) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(tr("Zrušit", "Cancel")) } },
    )
}
