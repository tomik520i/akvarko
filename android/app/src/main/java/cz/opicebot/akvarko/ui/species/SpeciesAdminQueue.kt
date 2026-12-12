package cz.opicebot.akvarko.ui.species

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cz.opicebot.akvarko.AppGraph
import cz.opicebot.akvarko.data.QueuedSpecies
import cz.opicebot.akvarko.data.SpeciesQueue
import cz.opicebot.akvarko.data.adminSpeciesAction
import cz.opicebot.akvarko.data.adminSpeciesQueue
import cz.opicebot.akvarko.data.friendly
import cz.opicebot.akvarko.compat.Compatibility.fmt
import cz.opicebot.akvarko.i18n.tr
import cz.opicebot.akvarko.ui.EmptyState
import cz.opicebot.akvarko.ui.SectionTitle
import cz.opicebot.akvarko.ui.glass.GlassButton
import cz.opicebot.akvarko.ui.glass.GlassCard
import cz.opicebot.akvarko.ui.glass.GlassPage
import cz.opicebot.akvarko.ui.glass.GlassStyle
import cz.opicebot.akvarko.ui.glass.LocalNavInset
import kotlinx.coroutines.launch

/** Fronta pro admina: nové komunitní druhy a otevřené návrhy oprav. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SpeciesAdminQueueScreen(onBack: () -> Unit, onOpenSpecies: (String) -> Unit) {
    val scope = rememberCoroutineScope()
    val settings by AppGraph.settings.flow.collectAsStateWithLifecycle(initialValue = null)
    var queue by remember { mutableStateOf<SpeciesQueue?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var reload by remember { mutableIntStateOf(0) }
    var confirmDelete by remember { mutableStateOf<QueuedSpecies?>(null) }

    LaunchedEffect(reload) {
        runCatching { AppGraph.api.adminSpeciesQueue() }
            .onSuccess { queue = it; error = null }
            .onFailure { error = it.friendly() }
    }

    fun act(id: String, action: String) {
        scope.launch {
            runCatching { AppGraph.api.adminSpeciesAction(id, action) }
                .onSuccess {
                    if (action == "hide" || action == "delete") AppGraph.species.removeLocal(id)
                    AppGraph.species.refresh()
                    reload++
                }
                .onFailure { error = it.friendly() }
        }
    }

    GlassPage(title = tr("Ke schválení", "To review"), onBack = onBack, backIcon = Icons.AutoMirrored.Filled.ArrowBack) {
        val q = queue
        when {
            settings?.isAdmin == false -> EmptyState(Icons.Rounded.Lock, tr("Jen pro admina", "Admins only"), "")
            q == null && error != null -> EmptyState(Icons.Rounded.Lock, tr("Nepodařilo se načíst", "Couldn’t load"), error.orEmpty())
            q == null -> EmptyState(Icons.Rounded.DoneAll, "…", "")
            q.total == 0 -> EmptyState(Icons.Rounded.DoneAll, tr("Nic nečeká", "Nothing waiting"), tr("Všechno je vyřízené.", "Everything is handled."))
            else -> LazyColumn(
                Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp, 0.dp, 16.dp, LocalNavInset.current + 24.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                error?.let { item { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) } }
                if (q.newSpecies.isNotEmpty()) {
                    item { SectionTitle(tr("Nové druhy (${q.newSpecies.size})", "New species (${q.newSpecies.size})")) }
                    items(q.newSpecies, key = { "n-" + it.species.id }) { n ->
                        val s = n.species
                        GlassCard(Modifier.fillMaxWidth(), style = GlassStyle.Light) {
                            Column(Modifier.padding(14.dp)) {
                                Text(s.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text(s.latin, style = MaterialTheme.typography.bodySmall, fontStyle = FontStyle.Italic, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(
                                    "${n.author} · ${dateOnly(n.createdAt)} · ${s.group}",
                                    style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    "${fmt(s.tMin)}–${fmt(s.tMax)} °C · pH ${fmt(s.phMin)}–${fmt(s.phMax)} · ${fmt(s.size)} cm · " +
                                        tr("od", "from") + " ${s.vol} l",
                                    style = MaterialTheme.typography.bodySmall,
                                )
                                if (s.sources.isNotBlank()) {
                                    Text(tr("Zdroje", "Sources") + ": ${s.sources}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Spacer(Modifier.height(8.dp))
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    GlassButton(onClick = { act(s.id, "approve") }, tint = Color(0xFF2E9E6A)) { Icon(Icons.Rounded.Check, null, Modifier.size(18.dp)); Text(tr("Schválit", "Approve")) }
                                    GlassButton(onClick = { act(s.id, "hide") }) { Icon(Icons.Rounded.VisibilityOff, null, Modifier.size(18.dp)); Text(tr("Skrýt", "Hide")) }
                                    GlassButton(onClick = { confirmDelete = n }) { Icon(Icons.Rounded.Delete, null, Modifier.size(18.dp)); Text(tr("Smazat", "Delete")) }
                                    GlassButton(onClick = { onOpenSpecies(s.id) }) { Icon(Icons.Rounded.OpenInNew, null, Modifier.size(18.dp)); Text(tr("Detail", "Details")) }
                                }
                            }
                        }
                    }
                }
                if (q.changes.isNotEmpty()) {
                    item { SectionTitle(tr("Návrhy oprav (${q.changes.size})", "Suggested corrections (${q.changes.size})")) }
                    items(q.changes, key = { "c-" + it.id }) { c ->
                        GlassCard(Modifier.fillMaxWidth(), style = GlassStyle.Light) {
                            Column(Modifier.padding(14.dp)) {
                                Text(c.speciesName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Spacer(Modifier.height(6.dp))
                                ChangeCard(c, admin = true) { reload++; AppGraph.species.let { r -> scope.launch { r.refresh() } } }
                                if (c.speciesId.isNotBlank()) {
                                    Spacer(Modifier.height(6.dp))
                                    TextButton(onClick = { onOpenSpecies(c.speciesId) }) { Text(tr("Otevřít druh", "Open species")) }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    confirmDelete?.let { n ->
        AlertDialog(
            onDismissRequest = { confirmDelete = null },
            title = { Text(tr("Smazat druh?", "Delete species?")) },
            text = { Text(tr("„${n.species.name}“ se smaže natrvalo.", "“${n.species.name}” will be deleted permanently.")) },
            confirmButton = { TextButton(onClick = { act(n.species.id, "delete"); confirmDelete = null }) { Text(tr("Smazat", "Delete")) } },
            dismissButton = { TextButton(onClick = { confirmDelete = null }) { Text(tr("Zrušit", "Cancel")) } },
        )
    }
}
