package cz.opicebot.akvarko.ui.species

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material.icons.rounded.StarHalf
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cz.opicebot.akvarko.AppGraph
import cz.opicebot.akvarko.data.Species
import cz.opicebot.akvarko.data.SpeciesChange
import cz.opicebot.akvarko.data.SpeciesNote
import cz.opicebot.akvarko.data.SpeciesSocial
import cz.opicebot.akvarko.data.SpeciesApiException
import cz.opicebot.akvarko.data.adminHideSpeciesNote
import cz.opicebot.akvarko.data.adminSpeciesAction
import cz.opicebot.akvarko.data.adminSpeciesChange
import cz.opicebot.akvarko.data.addSpeciesNote
import cz.opicebot.akvarko.data.contentLangs
import cz.opicebot.akvarko.data.deleteSpeciesNote
import cz.opicebot.akvarko.data.friendly
import cz.opicebot.akvarko.data.proposeSpeciesChange
import cz.opicebot.akvarko.data.rateSpecies
import cz.opicebot.akvarko.data.speciesSocial
import cz.opicebot.akvarko.i18n.AppLang
import cz.opicebot.akvarko.i18n.num
import cz.opicebot.akvarko.i18n.plural
import cz.opicebot.akvarko.i18n.tr
import cz.opicebot.akvarko.ui.SectionTitle
import cz.opicebot.akvarko.ui.glass.GlassButton
import cz.opicebot.akvarko.ui.glass.GlassCard
import cz.opicebot.akvarko.ui.glass.GlassSegmented
import cz.opicebot.akvarko.ui.glass.GlassStyle
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonObject

private val StarColor = Color(0xFFFFB300)

/** Čitelné datum z ISO řetězce serveru. */
internal fun dateOnly(iso: String?): String = iso?.take(10).orEmpty()

internal fun ratingsText(n: Int) = "$n " + plural(n, "hodnocení", "hodnocení", "hodnocení", "rating", "ratings")

// ------------------------------------------------------------------ drobné komponenty

/** Hvězdičky (půlhvězdy pro průměr). */
@Composable
fun StarsDisplay(rating: Double?, modifier: Modifier = Modifier, size: Dp = 16.dp) {
    Row(modifier) {
        for (i in 1..5) {
            val r = rating ?: 0.0
            val icon = when {
                r >= i - 0.25 -> Icons.Rounded.Star
                r >= i - 0.75 -> Icons.Rounded.StarHalf
                else -> Icons.Rounded.StarBorder
            }
            Icon(icon, null, Modifier.size(size), tint = if (rating == null) MaterialTheme.colorScheme.onSurfaceVariant else StarColor)
        }
    }
}

/** Hvězdičky + číslo + počet hodnocení (do seznamu). */
@Composable
fun RatingLine(s: Species, modifier: Modifier = Modifier) {
    if (!s.community) return
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        StarsDisplay(s.rating, size = 14.dp)
        Spacer(Modifier.width(4.dp))
        Text(
            if (s.rating != null) "${num(s.rating)} (${s.ratings})" else tr("zatím bez hodnocení", "not rated yet"),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** Štítek „Komunitní“ / „Schváleno“. */
@Composable
fun CommunityBadge(s: Species, modifier: Modifier = Modifier) {
    if (!s.community) return
    val approved = s.isApproved
    val color = if (approved) Color(0xFF2E9E6A) else MaterialTheme.colorScheme.primary
    Row(
        modifier.clip(CircleShape).background(color.copy(alpha = 0.18f)).padding(horizontal = 8.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(if (approved) Icons.Rounded.Verified else Icons.Rounded.Groups, null, Modifier.size(13.dp), tint = color)
        Spacer(Modifier.width(4.dp))
        Text(
            if (approved) tr("Schváleno", "Approved") else tr("Komunitní", "Community"),
            style = MaterialTheme.typography.labelSmall, color = color, fontWeight = FontWeight.SemiBold,
        )
    }
}

@Composable
private fun StarsInput(value: Int, enabled: Boolean, onPick: (Int) -> Unit) {
    Row {
        for (i in 1..5) {
            Icon(
                if (i <= value) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                tr("$i z 5", "$i of 5"),
                Modifier.size(40.dp).clip(CircleShape).clickable(enabled = enabled) { onPick(if (i == value) 0 else i) }.padding(5.dp),
                tint = if (enabled) StarColor else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

// ------------------------------------------------------------------ sekce v detailu druhu

/**
 * Komunitní část detailu: zdroje, hodnocení věrohodnosti, poznámky, návrhy oprav, nástroje autora/admina.
 * [onEdit] otevře editor, [onRemoved] se zavolá po skrytí / smazání druhu adminem.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SpeciesCommunityLibrary(s: Species, onEdit: () -> Unit, onRemoved: () -> Unit) {
    val scope = rememberCoroutineScope()
    val api = AppGraph.api
    val settings by AppGraph.settings.flow.collectAsStateWithLifecycle(initialValue = null)
    val verified = settings?.verified == true
    val admin = settings?.isAdmin == true
    val langs = settings?.contentLangs ?: AppLang.code

    var social by remember(s.id) { mutableStateOf<SpeciesSocial?>(null) }
    var loadError by remember(s.id) { mutableStateOf<String?>(null) }
    var reload by remember(s.id) { mutableIntStateOf(0) }
    var message by remember { mutableStateOf<String?>(null) }
    var proposeOpen by remember { mutableStateOf(false) }

    LaunchedEffect(s.id, langs, reload) {
        runCatching { api.speciesSocial(s.id, langs) }
            .onSuccess { social = it; loadError = null }
            .onFailure { loadError = it.friendly() }
    }

    val soc = social
    val own = soc?.mine == true || AppGraph.species.isMine(s.id)
    val canEdit = soc?.canEdit == true || admin || (s.community && AppGraph.species.isMine(s.id))
    val shownRating = soc?.rating ?: s.rating
    val shownCount = soc?.ratings ?: s.ratings
    val sources = (soc?.sources ?: s.sources).orEmpty()

    // ---- zdroje + hodnocení (jen komunitní druhy)
    if (s.community) {
        SectionTitle(tr("Komunitní údaje", "Community data"))
        GlassCard(Modifier.fillMaxWidth(), style = GlassStyle.Light) {
            Column(Modifier.padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CommunityBadge(s)
                }
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.MenuBook, null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(6.dp))
                    Text(tr("Odkud autor čerpal", "Where the author got it"), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                }
                Text(sources.ifBlank { tr("Autor neuvedl zdroje.", "The author gave no sources.") }, style = MaterialTheme.typography.bodyMedium)

                Spacer(Modifier.height(14.dp))
                Text(tr("Věrohodnost údajů", "Reliability of the data"), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    StarsDisplay(shownRating, size = 22.dp)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        if (shownRating != null) "${num(shownRating)} · ${ratingsText(shownCount)}" else tr("zatím bez hodnocení", "not rated yet"),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
                Spacer(Modifier.height(6.dp))
                when {
                    own -> Text(tr("Vlastní druh hodnotit nemůžeš.", "You can’t rate your own species."), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    !verified -> Text(
                        tr("Hodnotit mohou ověřené účty (Nastavení → Účet).", "Only verified accounts can rate (Settings → Account)."),
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    else -> {
                        Text(tr("Tvoje hodnocení – dotkni se hvězdičky:", "Your rating – tap a star:"), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        StarsInput(soc?.myRating ?: 0, enabled = soc != null) { pick ->
                            scope.launch {
                                runCatching { api.rateSpecies(s.id, pick) }
                                    .onSuccess { r ->
                                        social = soc?.copy(rating = r.rating, ratings = r.ratings, myRating = r.myRating)
                                        AppGraph.species.updateRating(s.id, r.rating, r.ratings)
                                    }
                                    .onFailure { message = it.friendly() }
                            }
                        }
                    }
                }
            }
        }
    }

    // ---- nástroje autora / admina
    if (canEdit) {
        Spacer(Modifier.height(12.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (canEdit) GlassButton(onClick = onEdit) { Icon(Icons.Rounded.Edit, null, Modifier.size(18.dp)); Text(tr("Upravit druh", "Edit species")) }
            if (admin && s.community) {
                if (!s.isApproved) GlassButton(onClick = {
                    scope.launch {
                        runCatching { api.adminSpeciesAction(s.id, "approve") }
                            .onSuccess { AppGraph.species.refresh(); reload++ }
                            .onFailure { message = it.friendly() }
                    }
                }) { Icon(Icons.Rounded.Verified, null, Modifier.size(18.dp)); Text(tr("Schválit", "Approve")) }
                GlassButton(onClick = {
                    scope.launch {
                        runCatching { api.adminSpeciesAction(s.id, "hide") }
                            .onSuccess { AppGraph.species.removeLocal(s.id); AppGraph.species.refresh(); onRemoved() }
                            .onFailure { message = it.friendly() }
                    }
                }) { Icon(Icons.Rounded.VisibilityOff, null, Modifier.size(18.dp)); Text(tr("Skrýt", "Hide")) }
            }
        }
    }

    // ---- poznámky
    SectionTitle(tr("Poznámky z chovu", "Keeper notes"))
    GlassCard(Modifier.fillMaxWidth(), style = GlassStyle.Light) {
        Column(Modifier.padding(16.dp)) {
            val notes = soc?.notes.orEmpty()
            when {
                soc == null && loadError != null -> Text(loadError.orEmpty(), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
                soc == null -> Text("…", style = MaterialTheme.typography.bodyMedium)
                notes.isEmpty() -> Text(tr("Zatím žádné poznámky. Napiš první!", "No notes yet. Write the first one!"), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                else -> notes.forEach { n ->
                    NoteRow(n, admin,
                        onDelete = {
                            scope.launch {
                                runCatching { api.deleteSpeciesNote(n.id) }
                                    .onSuccess { social = soc?.copy(notes = notes.filter { it.id != n.id }) }
                                    .onFailure { message = it.friendly() }
                            }
                        },
                        onToggleHidden = {
                            scope.launch {
                                runCatching { api.adminHideSpeciesNote(n.id, !n.hidden) }
                                    .onSuccess { reload++ }
                                    .onFailure { message = it.friendly() }
                            }
                        })
                }
            }
            Spacer(Modifier.height(10.dp))
            if (verified) {
                NoteComposer { body, lang ->
                    api.addSpeciesNote(s.id, body, lang).also { reload++ }
                }
            } else {
                Text(
                    tr("Psát poznámky mohou ověřené účty (Nastavení → Účet).", "Only verified accounts can write notes (Settings → Account)."),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }

    // ---- návrhy oprav
    SectionTitle(tr("Návrhy oprav", "Suggested corrections"))
    GlassCard(Modifier.fillMaxWidth(), style = GlassStyle.Light) {
        Column(Modifier.padding(16.dp)) {
            val changes = soc?.changes.orEmpty()
            if (soc != null && changes.isEmpty()) {
                Text(tr("Údaje nesedí? Navrhni opravu, admin ji posoudí.", "Something wrong? Suggest a correction, an admin will review it."), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            changes.forEach { c ->
                ChangeCard(c, admin) { reload++; if (it) scope.launch { AppGraph.species.refresh() } }
                Spacer(Modifier.height(10.dp))
            }
            Spacer(Modifier.height(4.dp))
            if (verified) {
                GlassButton(onClick = { proposeOpen = true }) { Icon(Icons.Rounded.Edit, null, Modifier.size(18.dp)); Text(tr("Navrhnout opravu", "Suggest a correction")) }
            } else {
                Text(
                    tr("Opravy navrhují ověřené účty (Nastavení → Účet).", "Only verified accounts can suggest corrections (Settings → Account)."),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
    message?.let {
        Text(it, Modifier.padding(top = 8.dp, start = 6.dp), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
    }
    if (proposeOpen) ProposeDialog(s, onDismiss = { proposeOpen = false }, onSent = { proposeOpen = false; reload++ })
}

@Composable
private fun NoteRow(n: SpeciesNote, admin: Boolean, onDelete: () -> Unit, onToggleHidden: () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "${n.author}${if (n.mine) tr(" (ty)", " (you)") else ""} · ${n.lang.uppercase()} · ${dateOnly(n.createdAt)}" +
                    if (n.hidden) tr(" · skryto", " · hidden") else "",
                Modifier.weight(1f), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (admin) {
                Icon(
                    if (n.hidden) Icons.Rounded.Visibility else Icons.Rounded.VisibilityOff,
                    if (n.hidden) tr("Zobrazit", "Show") else tr("Skrýt", "Hide"),
                    Modifier.size(32.dp).clip(CircleShape).clickable(onClick = onToggleHidden).padding(6.dp),
                )
            }
            if (n.mine || admin) {
                Icon(Icons.Rounded.Delete, tr("Smazat", "Delete"), Modifier.size(32.dp).clip(CircleShape).clickable(onClick = onDelete).padding(6.dp))
            }
        }
        Text(n.body, style = MaterialTheme.typography.bodyMedium, color = if (n.hidden) MaterialTheme.colorScheme.onSurfaceVariant else Color.Unspecified)
    }
}

/** Pole pro novou poznámku + přepínač jazyka příspěvku (CZ/EN, výchozí jazyk appky). */
@Composable
private fun NoteComposer(send: suspend (String, String) -> Unit) {
    val scope = rememberCoroutineScope()
    var body by rememberSaveable { mutableStateOf("") }
    var langIdx by rememberSaveable { mutableIntStateOf(if (AppLang.isEn) 1 else 0) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val valid = body.trim().length in 3..600
    Column {
        OutlinedTextField(
            body, { body = it.take(600) }, Modifier.fillMaxWidth(),
            label = { Text(tr("Tvoje poznámka", "Your note")) },
            supportingText = { Text("${body.trim().length}/600") },
            minLines = 2, maxLines = 6,
        )
        Spacer(Modifier.height(6.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            GlassSegmented(listOf("CZ", "EN"), langIdx, { langIdx = it }, Modifier.width(120.dp))
            Spacer(Modifier.weight(1f))
            GlassButton(
                onClick = {
                    busy = true; error = null
                    scope.launch {
                        runCatching { send(body.trim(), if (langIdx == 1) "en" else "cs") }
                            .onSuccess { body = "" }
                            .onFailure { error = it.friendly() }
                        busy = false
                    }
                },
                enabled = valid && !busy,
            ) { Icon(Icons.Rounded.Send, null, Modifier.size(18.dp)); Text(tr("Odeslat", "Send")) }
        }
        error?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error) }
    }
}

/** Jeden návrh opravy: změny, důvod, zdroje a (pro admina u otevřených) přijmout / zamítnout. */
@Composable
internal fun ChangeCard(c: SpeciesChange, admin: Boolean, onDone: (changedSpecies: Boolean) -> Unit) {
    val scope = rememberCoroutineScope()
    var note by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val statusColor = when (c.status) {
        "accepted" -> Color(0xFF2E9E6A)
        "rejected" -> MaterialTheme.colorScheme.error
        else -> MaterialTheme.colorScheme.primary
    }
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Color.White.copy(alpha = 0.10f)).padding(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "${c.author}${if (c.mine) tr(" (ty)", " (you)") else ""} · ${c.lang.uppercase()} · ${dateOnly(c.createdAt)}",
                Modifier.weight(1f), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                when (c.status) { "accepted" -> tr("přijato", "accepted"); "rejected" -> tr("zamítnuto", "rejected"); else -> tr("čeká", "open") },
                style = MaterialTheme.typography.labelMedium, color = statusColor, fontWeight = FontWeight.SemiBold,
            )
        }
        Spacer(Modifier.height(6.dp))
        ChangeDiff(c)
        if (c.reason.isNotBlank()) {
            Spacer(Modifier.height(6.dp))
            Text(tr("Důvod", "Reason") + ": ${c.reason}", style = MaterialTheme.typography.bodyMedium)
        }
        if (!c.sources.isNullOrBlank()) {
            Text(tr("Zdroje", "Sources") + ": ${c.sources}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (!c.adminNote.isNullOrBlank()) {
            Text(tr("Poznámka admina", "Admin note") + ": ${c.adminNote}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (admin && c.status == "open") {
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                note, { note = it.take(300) }, Modifier.fillMaxWidth(),
                label = { Text(tr("Poznámka (nepovinná)", "Note (optional)")) }, singleLine = true,
            )
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                fun act(action: String) {
                    busy = true; error = null
                    scope.launch {
                        runCatching { AppGraph.api.adminSpeciesChange(c.id, action, note) }
                            .onSuccess { onDone(action == "accept") }
                            .onFailure { error = it.friendly() }
                        busy = false
                    }
                }
                GlassButton(onClick = { act("accept") }, enabled = !busy, tint = Color(0xFF2E9E6A)) { Icon(Icons.Rounded.Check, null, Modifier.size(18.dp)); Text(tr("Přijmout", "Accept")) }
                GlassButton(onClick = { act("reject") }, enabled = !busy) { Icon(Icons.Rounded.Close, null, Modifier.size(18.dp)); Text(tr("Zamítnout", "Reject")) }
            }
            error?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error) }
        }
    }
}

// ------------------------------------------------------------------ návrh opravy

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ProposeDialog(s: Species, onDismiss: () -> Unit, onSent: () -> Unit) {
    val scope = rememberCoroutineScope()
    val chosen = remember { mutableStateMapOf<String, String>() } // pole → nová hodnota (text)
    var reason by rememberSaveable { mutableStateOf("") }
    var sources by rememberSaveable { mutableStateOf("") }
    var langIdx by rememberSaveable { mutableIntStateOf(if (AppLang.isEn) 1 else 0) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var showErrors by remember { mutableStateOf(false) }

    fun fieldError(def: FieldDef): String? {
        val raw = chosen[def.key] ?: return null
        if (fieldJson(def, raw) == null) return tr("Neplatná hodnota.", "Invalid value.")
        if (raw.trim() == s.rawValue(def.key).trim()) return tr("Stejné jako teď.", "Same as now.")
        return null
    }
    val problems = buildList {
        if (chosen.isEmpty()) add(tr("Vyber aspoň jedno pole.", "Pick at least one field."))
        if (reason.trim().length !in 5..600) add(tr("Důvod: 5–600 znaků.", "Reason: 5–600 characters."))
        if (sources.length > 500) add(tr("Zdroje: nejvýš 500 znaků.", "Sources: at most 500 characters."))
        if (chosen.keys.any { k -> fieldDef(k)?.let { fieldError(it) } != null }) add(tr("Oprav zvýrazněné hodnoty.", "Fix the highlighted values."))
    }

    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        title = { Text(tr("Navrhnout opravu", "Suggest a correction")) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text(tr("Vyber, co nesedí:", "Pick what is wrong:"), style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    PROPOSABLE_FIELDS.forEach { def ->
                        FilterChip(
                            selected = def.key in chosen,
                            onClick = { if (def.key in chosen) chosen.remove(def.key) else chosen[def.key] = s.rawValue(def.key) },
                            label = { Text(def.label) },
                        )
                    }
                }
                chosen.keys.toList().forEach { k ->
                    val def = fieldDef(k) ?: return@forEach
                    Spacer(Modifier.height(8.dp))
                    val err = if (showErrors) fieldError(def) else null
                    when (def.type) {
                        FT.Bool -> SwitchLine(def.label, chosen[k] == "1") { chosen[k] = if (it) "1" else "0" }
                        FT.Choice -> {
                            Text(def.label, style = MaterialTheme.typography.labelMedium)
                            ChoicePicker(def.choices(), chosen[k] ?: "") { chosen[k] = it }
                        }
                        else -> FField(
                            def.label, chosen[k] ?: "", { chosen[k] = it }, error = err,
                            keyboard = when (def.type) { FT.Dec -> KeyboardType.Decimal; FT.Int -> KeyboardType.Number; else -> KeyboardType.Text },
                            minLines = 1, maxLines = if (def.multiline) 5 else 2,
                            hint = tr("Teď", "Now") + ": " + displayValue(def, s.rawValue(k).let { v -> kotlinx.serialization.json.JsonPrimitive(v) }),
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                FField(
                    tr("Proč? (5–600 znaků)", "Why? (5–600 characters)"), reason, { reason = it.take(600) },
                    error = if (showErrors && reason.trim().length !in 5..600) tr("Napiš důvod.", "Give a reason.") else null,
                    minLines = 2, maxLines = 5,
                )
                FField(
                    tr("Zdroje (nepovinné)", "Sources (optional)"), sources, { sources = it.take(500) },
                    minLines = 1, maxLines = 4, placeholder = tr("kniha, web, vlastní chov…", "book, website, own experience…"),
                )
                Spacer(Modifier.height(6.dp))
                Text(tr("Jazyk příspěvku", "Post language"), style = MaterialTheme.typography.labelMedium)
                GlassSegmented(listOf("CZ", "EN"), langIdx, { langIdx = it }, Modifier.width(140.dp).padding(top = 4.dp))
                error?.let { Text(it, Modifier.padding(top = 8.dp), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            TextButton(
                enabled = !busy,
                onClick = {
                    showErrors = true
                    if (problems.isNotEmpty()) { error = problems.first(); return@TextButton }
                    busy = true; error = null
                    val fields = JsonObject(chosen.mapNotNull { (k, raw) -> fieldDef(k)?.let { d -> fieldJson(d, raw)?.let { k to it } } }.toMap())
                    scope.launch {
                        try {
                            AppGraph.api.proposeSpeciesChange(s.id, fields, reason.trim(), sources.trim(), if (langIdx == 1) "en" else "cs")
                            onSent()
                        } catch (e: SpeciesApiException) {
                            busy = false
                            error = (e.fields.values.firstOrNull() ?: e.message) ?: e.friendly()
                        } catch (e: Exception) {
                            busy = false
                            error = e.friendly()
                        }
                    }
                },
            ) { Text(tr("Odeslat", "Send")) }
        },
        dismissButton = { TextButton(onClick = onDismiss, enabled = !busy) { Text(tr("Zrušit", "Cancel")) } },
    )
}

/** Malá nápověda s ikonou zámku, když není ověřený účet (seznam druhů). */
@Composable
internal fun VerifyHint(modifier: Modifier = Modifier) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Rounded.Lock, null, Modifier.size(14.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.width(6.dp))
        Text(
            tr("Přidávat druhy mohou ověřené účty: Nastavení → Účet.", "Only verified accounts can add species: Settings → Account."),
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
