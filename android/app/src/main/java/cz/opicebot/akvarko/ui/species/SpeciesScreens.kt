package cz.opicebot.akvarko.ui.species

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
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
        placeholder = { Text("Hledat: neonka, guppy, Betta…") },
        leadingIcon = { Icon(Icons.Default.Search, null) },
        trailingIcon = { if (query.isNotEmpty()) IconButton(onClick = { onChange("") }) { Icon(Icons.Default.Clear, "Smazat") } },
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
                Text(s.cz, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(s.latin, style = MaterialTheme.typography.bodySmall, fontStyle = FontStyle.Italic, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(
                    "${fmt(s.tMin)}–${fmt(s.tMax)} °C · ${fmt(s.size)} cm · od ${s.vol} l" + if (s.school > 0 && s.isFish) " · hejno ${s.school}+" else "",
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
fun SpeciesListScreen(onOpen: (String) -> Unit) {
    var query by rememberSaveable { mutableStateOf("") }
    val repo = AppGraph.species
    val results = remember(query) { repo.search(query) }

    GlassPage(title = "Databáze ryb") {
        SpeciesSearchField(query, { query = it }, Modifier.padding(horizontal = 16.dp, vertical = 8.dp))
        if (results.isEmpty()) {
            EmptyState("🔍", "Nic nenalezeno", "Zkus jiný název – český, latinský nebo anglický.")
        } else {
            LazyColumn(
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = LocalNavInset.current + 24.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (query.isBlank()) {
                    repo.groups.forEach { g ->
                        item(key = "h-$g") { SectionTitle(g) }
                        items(results.filter { it.group == g }, key = { it.id }) { s -> SpeciesRow(s, { onOpen(s.id) }) }
                    }
                } else {
                    items(results, key = { it.id }) { s -> SpeciesRow(s, { onOpen(s.id) }) }
                }
                item {
                    Text(
                        "Údaje jsou orientační. Fotky: Wikimedia Commons (autoři a licence v detailu).",
                        style = MaterialTheme.typography.labelSmall,
                        color = OnOceanMuted,
                        modifier = Modifier.padding(top = 12.dp, start = 6.dp),
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SpeciesDetailScreen(speciesId: String, onBack: () -> Unit) {
    val s = AppGraph.species[speciesId]
    val context = LocalContext.current
    GlassPage(
        title = s?.cz?.substringBefore(" (") ?: "Druh",
        onBack = onBack,
        backIcon = Icons.AutoMirrored.Filled.ArrowBack,
    ) {
        if (s == null) {
            EmptyState("❓", "Druh nenalezen", "")
            return@GlassPage
        }
        val credit = remember(s.id) { SpeciesImages.credit(context, s.id) }
        Column(Modifier.verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, bottom = LocalNavInset.current + 24.dp)) {
            GlassCard(Modifier.fillMaxWidth(), style = GlassStyle.Hero, shape = RoundedCornerShape(30.dp)) {
                SpeciesImage(s.id, Modifier.fillMaxWidth().aspectRatio(4f / 3f).padding(6.dp).clip(RoundedCornerShape(24.dp)))
                if (credit != null) {
                    Text(
                        "Foto: ${credit.author} · ${credit.license} · Wikimedia Commons",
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
                    Text(s.cz, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                    Text(s.latin, style = MaterialTheme.typography.titleMedium, fontStyle = FontStyle.Italic, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (s.aka.isNotEmpty()) {
                        Text("Také: " + s.aka.joinToString(", "), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Spacer(Modifier.height(12.dp))
                    Row {
                        Column(Modifier.weight(1f)) {
                            KeyValue("Teplota", "${fmt(s.tMin)}–${fmt(s.tMax)} °C")
                            KeyValue("Velikost", "až ${fmt(s.size)} cm")
                            KeyValue("Povaha", s.temperLabel)
                            KeyValue("Krmení", "${s.feed}× denně")
                        }
                        Column(Modifier.weight(1f)) {
                            KeyValue("pH", "${fmt(s.phMin)}–${fmt(s.phMax)}")
                            KeyValue("Akvárium", "od ${s.vol} l")
                            KeyValue("Kde plave", s.layerLabel)
                            KeyValue("Skupina", if (s.school > 0) "aspoň ${s.school} ks" else "jednotlivě / páry")
                        }
                    }
                }
            }

            val flags = buildList {
                if (s.nip) add("✂️ Okusuje ploutve ostatním rybám")
                if (s.longFins) add("🎀 Má dlouhé ploutve – nedávat k okusovačům")
                if (s.pred > 0) add("🦈 Dravec – sežere ryby menší než cca ${fmt(s.size * s.pred)} cm")
                if (s.shrimp == 2) add("🦐 Loví i dospělé krevetky")
                if (s.shrimp == 1) add("🦐 Loví mladé krevetky")
                if (s.snails) add("🐌 Požírá šneky")
                if (s.males) add("⚔️ Samci jsou mezi sebou agresivní")
            }
            if (flags.isNotEmpty()) {
                SectionTitle("Na co si dát pozor")
                GlassCard(Modifier.fillMaxWidth(), style = GlassStyle.Light) {
                    Column(Modifier.padding(16.dp)) {
                        flags.forEach { Text(it, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(vertical = 3.dp)) }
                    }
                }
            }
            if (s.diet.isNotBlank() || s.note.isNotBlank()) {
                SectionTitle("Péče")
                GlassCard(Modifier.fillMaxWidth(), style = GlassStyle.Light) {
                    Column(Modifier.padding(16.dp)) {
                        if (s.diet.isNotBlank()) {
                            Text("Potrava", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                            Text(s.diet, style = MaterialTheme.typography.bodyMedium)
                        }
                        if (s.note.isNotBlank()) {
                            Spacer(Modifier.height(8.dp))
                            Text("Poznámka", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                            Text(s.note, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }
        }
    }
}
