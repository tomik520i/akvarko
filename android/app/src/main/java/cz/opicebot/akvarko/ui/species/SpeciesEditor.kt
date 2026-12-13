package cz.opicebot.akvarko.ui.species

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.AssistChip
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateMap
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cz.opicebot.akvarko.AppGraph
import cz.opicebot.akvarko.data.Species
import cz.opicebot.akvarko.data.SpeciesApiException
import cz.opicebot.akvarko.data.SpeciesRepository
import cz.opicebot.akvarko.data.createSpecies
import cz.opicebot.akvarko.data.editSpecies
import cz.opicebot.akvarko.data.friendly
import cz.opicebot.akvarko.i18n.tr
import cz.opicebot.akvarko.ui.EmptyState
import cz.opicebot.akvarko.ui.SectionTitle
import cz.opicebot.akvarko.ui.glass.GlassButton
import cz.opicebot.akvarko.ui.glass.GlassCard
import cz.opicebot.akvarko.ui.glass.GlassPage
import cz.opicebot.akvarko.ui.glass.GlassSegmented
import cz.opicebot.akvarko.ui.glass.GlassStyle
import cz.opicebot.akvarko.ui.glass.LocalNavInset
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

internal val formSaver = Saver<SnapshotStateMap<String, String>, HashMap<String, String>>(
    save = { HashMap(it.toMap()) },
    restore = { m -> mutableStateMapOf<String, String>().also { it.putAll(m) } },
)

private fun defaultForm(): Map<String, String> = mapOf(
    "kind" to "fish", "water" to "fresh", "temper" to "P", "layer" to "M", "shrimp" to "0",
    "school" to "0", "pred" to "0",
    "feedJ" to "3", "feedJMax" to "3", "feedJPer" to "d", "feedA" to "2", "feedAMax" to "2", "feedAPer" to "d",
    "nip" to "0", "longFins" to "0", "snails" to "0", "males" to "0",
)

private fun Map<String, String>.num(k: String): Double? = this[k]?.trim()?.replace(',', '.')?.toDoubleOrNull()

/** Kontrola formuláře podle pravidel serveru (CONTRACT.md); klíč = pole formuláře. */
private fun validate(f: Map<String, String>, requireSources: Boolean): Map<String, String> {
    val e = LinkedHashMap<String, String>()
    fun s(k: String) = (f[k] ?: "").trim()

    val latin = s("latin")
    when {
        latin.length < 3 || latin.length > 80 -> e["latin"] = tr("3–80 znaků.", "3–80 characters.")
        !latin.first().isUpperCase() -> e["latin"] = tr("Začni velkým písmenem (např. Paracheirodon innesi).", "Start with a capital letter (e.g. Paracheirodon innesi).")
        latin.split(Regex("\\s+")).size < 2 -> e["latin"] = tr("Napiš aspoň dvě slova (rod a druh).", "Write at least two words (genus and species).")
        !Regex("^[\\p{L}0-9 .\\-'\"]+$").matches(latin) -> e["latin"] = tr("Jen písmena, čísla, mezery a . - ' \"", "Letters, digits, spaces and . - ' \" only")
    }
    if (s("cz").length !in 2..60) e["cz"] = tr("Český název: 2–60 znaků.", "Czech name: 2–60 characters.")
    if (s("en").length > 60) e["en"] = tr("Nejvýš 60 znaků.", "At most 60 characters.")
    val aka = s("aka").split(',', ';').map { it.trim() }.filter { it.isNotEmpty() }
    if (aka.size > 6) e["aka"] = tr("Nejvýš 6 dalších názvů.", "At most 6 other names.")
    else if (aka.any { it.length !in 2..40 }) e["aka"] = tr("Každý název 2–40 znaků.", "Each name 2–40 characters.")
    if (s("group").length !in 2..40) e["group"] = tr("Skupina: 2–40 znaků.", "Group: 2–40 characters.")

    val tMin = f.num("tMin"); val tMax = f.num("tMax")
    if (tMin == null || tMin < 5 || tMin > 35) e["tMin"] = tr("5–35 °C", "5–35 °C")
    if (tMax == null || tMax < 5 || tMax > 38) e["tMax"] = tr("5–38 °C", "5–38 °C")
    else if (tMin != null && tMax - tMin < 1) e["tMax"] = tr("Aspoň o 1 °C víc než minimum.", "At least 1 °C above the minimum.")
    val phMin = f.num("phMin"); val phMax = f.num("phMax")
    if (phMin == null || phMin < 4.0 || phMin > 9.5) e["phMin"] = tr("4,0–9,5", "4.0–9.5")
    if (phMax == null || phMax < 4.0 || phMax > 9.5) e["phMax"] = tr("4,0–9,5", "4.0–9.5")
    else if (phMin != null && phMax <= phMin) e["phMax"] = tr("Musí být větší než minimum.", "Must be above the minimum.")
    val size = f.num("size")
    if (size == null || size < 0.5 || size > 100) e["size"] = tr("0,5–100 cm", "0.5–100 cm")
    val vol = s("vol").toIntOrNull()
    if (vol == null || vol < 5 || vol > 5000) e["vol"] = tr("5–5000 l (celé číslo)", "5–5000 l (whole number)")
    val school = s("school").toIntOrNull()
    if (school == null || school < 0 || school > 100) e["school"] = tr("0–100 ks", "0–100 pcs")
    val pred = f.num("pred")
    if (pred == null || pred < 0 || pred > 2) e["pred"] = tr("0–2", "0–2")
    for (p in listOf("feedJ", "feedA")) {
        val lo = s(p).toIntOrNull()
        val hi = s(p + "Max").toIntOrNull()
        if (lo == null || lo < 1 || lo > 6) e[p] = tr("1–6", "1–6")
        if (hi == null || hi > 6) e[p + "Max"] = tr("1–6", "1–6")
        else if (lo != null && hi < lo) e[p + "Max"] = tr("Aspoň jako „od“.", "At least the “from” value.")
        if (s(p + "Per") !in setOf("d", "w")) e[p + "Per"] = tr("Za den nebo za týden.", "Per day or per week.")
        if (s(p + "Note").length > 160) e[p + "Note"] = tr("Nejvýš 160 znaků.", "At most 160 characters.")
        if (s(p + "NoteEn").length > 160) e[p + "NoteEn"] = tr("Nejvýš 160 znaků.", "At most 160 characters.")
    }

    if (s("diet").length > 300) e["diet"] = tr("Nejvýš 300 znaků.", "At most 300 characters.")
    if (s("dietEn").length > 300) e["dietEn"] = tr("Nejvýš 300 znaků.", "At most 300 characters.")
    if (s("note").length > 600) e["note"] = tr("Nejvýš 600 znaků.", "At most 600 characters.")
    if (s("noteEn").length > 600) e["noteEn"] = tr("Nejvýš 600 znaků.", "At most 600 characters.")

    val src = s("sources")
    if (requireSources && src.length < 5) e["sources"] = tr("Napiš aspoň stručně, odkud údaje máš (min. 5 znaků).", "Say briefly where the data comes from (min. 5 characters).")
    else if (src.length > 500) e["sources"] = tr("Nejvýš 500 znaků.", "At most 500 characters.")
    return e
}

private fun buildFields(f: Map<String, String>, withLatin: Boolean, withSources: Boolean): JsonObject {
    val m = LinkedHashMap<String, JsonElement>()
    if (withLatin) m["latin"] = JsonPrimitive((f["latin"] ?: "").trim())
    for (def in PROPOSABLE_FIELDS) {
        val v = fieldJson(def, f[def.key] ?: "") ?: continue
        m[def.key] = v
    }
    // starší verze appky čtou jen „feed“ = dospělci za den
    val fa = (f["feedA"] ?: "").trim().toIntOrNull()
    m["feed"] = JsonPrimitive(if (f["feedAPer"] == "w") 1 else (fa ?: 2).coerceIn(1, 6))
    if (withSources) m["sources"] = JsonPrimitive((f["sources"] ?: "").trim())
    return JsonObject(m)
}

/**
 * Editor druhu: nový komunitní druh (editId == null), úprava vlastního komunitního druhu,
 * nebo (admin) oprava vestavěného druhu.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SpeciesEditorScreen(editId: String?, onBack: () -> Unit, onSaved: (String) -> Unit, onOpenExisting: (String) -> Unit = {}, fromLocal: String? = null) {
    val repo = AppGraph.species
    val scope = rememberCoroutineScope()
    val context = androidx.compose.ui.platform.LocalContext.current
    val data by repo.state.collectAsStateWithLifecycle()
    val settings by AppGraph.settings.flow.collectAsStateWithLifecycle(initialValue = null)
    val editing = editId?.let { data[it] }
    val title = if (editId == null) tr("Nový druh", "New species") else tr("Upravit druh", "Edit species")

    if (editId != null && editing == null) {
        GlassPage(title = title, onBack = onBack, backIcon = Icons.AutoMirrored.Filled.ArrowBack) {
            EmptyState(Icons.Rounded.Info, tr("Druh nenalezen", "Species not found"), "")
        }
        return
    }
    if (editId == null && settings?.verified == false) {
        GlassPage(title = title, onBack = onBack, backIcon = Icons.AutoMirrored.Filled.ArrowBack) {
            EmptyState(
                Icons.Rounded.Lock,
                tr("Nejdřív ověř účet", "Verify your account first"),
                tr("Druhy do knihovny přidávají jen ověřené účty. Najdeš to v Nastavení → Účet.", "Only verified accounts can add species. See Settings → Account."),
            )
        }
        return
    }

    val localSource = if (editId == null) fromLocal?.takeIf { it.isNotBlank() }?.let { data[it] }?.takeIf { it.local } else null
    val builtinEdit = editing != null && !editing.community
    val requireSources = editId == null || editing?.community == true
    val form = rememberSaveable(editId, fromLocal, saver = formSaver) {
        mutableStateMapOf<String, String>().also { m ->
            m.putAll(defaultForm())
            if (editing != null) {
                m["latin"] = editing.latin
                PROPOSABLE_FIELDS.forEach { m[it.key] = editing.rawValue(it.key) }
                m["sources"] = editing.sources
            } else if (localSource != null) {
                m["latin"] = localSource.latin
                PROPOSABLE_FIELDS.forEach { m[it.key] = localSource.rawValue(it.key) }
                if (localSource.group == "Vlastní") m["group"] = ""
            }
        }
    }
    var serverErrors by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    var showErrors by rememberSaveable { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var generalError by remember { mutableStateOf<String?>(null) }
    var existingId by remember { mutableStateOf<String?>(null) }

    val local = validate(form, requireSources)
    fun err(k: String): String? = serverErrors[k] ?: if (showErrors) local[k] else null
    fun v(k: String) = form[k] ?: ""
    fun set(k: String, value: String) {
        form[k] = value
        if (k in serverErrors) serverErrors = serverErrors - k
    }

    fun save() {
        showErrors = true
        generalError = null
        existingId = null
        if (local.isNotEmpty()) {
            generalError = tr("Oprav prosím zvýrazněná pole.", "Please fix the highlighted fields.")
            return
        }
        busy = true
        scope.launch {
            try {
                val fields = buildFields(form, withLatin = editId == null, withSources = requireSources)
                val saved = if (editId == null) AppGraph.api.createSpecies(fields) else AppGraph.api.editSpecies(editId, fields)
                repo.putLocal(saved, mine = editId == null)
                if (localSource != null) replaceLocalWithPublished(context, localSource.id, saved.id)
                scope.launch { repo.refresh() }
                onSaved(saved.id)
            } catch (e: SpeciesApiException) {
                busy = false
                if (e.fields.isNotEmpty()) serverErrors = e.fields
                if (e.error == "species_exists") {
                    existingId = e.existingId ?: SpeciesRepository.slug(v("latin"))
                    generalError = tr("Takový druh už v knihovně je.", "This species is already in the library.")
                } else if (e.error == "verify_required") {
                    generalError = tr("Nejdřív ověř účet (Nastavení → Účet).", "Verify your account first (Settings → Account).")
                } else {
                    generalError = e.message ?: e.friendly()
                }
            } catch (e: Exception) {
                busy = false
                generalError = e.friendly()
            }
        }
    }

    GlassPage(title = title, onBack = onBack, backIcon = Icons.AutoMirrored.Filled.ArrowBack) {
        Column(
            Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState())
                .padding(start = 16.dp, end = 16.dp, bottom = LocalNavInset.current + 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            GlassCard(Modifier.fillMaxWidth(), style = GlassStyle.Light) {
                Row(Modifier.padding(14.dp), verticalAlignment = Alignment.Top) {
                    Icon(Icons.Rounded.Info, null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.padding(horizontal = 6.dp))
                    Text(
                        if (builtinEdit) tr(
                            "Jako admin upravuješ vestavěný druh – změna se projeví všem.",
                            "As an admin you are editing a built-in species – the change applies to everyone.",
                        ) else tr(
                            "Druh se hned zveřejní pro všechny se štítkem „Komunitní“. Admin ho může schválit, nebo skrýt. Údaje piš pečlivě a uveď zdroje.",
                            "The species is public immediately with the “Community” badge. An admin may approve or hide it. Be careful and cite your sources.",
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }

            SectionTitle(tr("Názvy", "Names"), Modifier.padding(top = 0.dp))
            GlassCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp)) {
                    FField(tr("Český název", "Czech name"), v("cz"), { set("cz", it) }, error = err("cz"))
                    FField(tr("Anglický název (nepovinné)", "English name (optional)"), v("en"), { set("en", it) }, error = err("en"))
                    FField(
                        tr("Latinský název", "Latin name"), v("latin"), { set("latin", it) }, error = err("latin"),
                        placeholder = "Paracheirodon innesi", enabled = editId == null,
                        hint = if (editId != null) tr("Latinský název (a id) se nedá měnit.", "The Latin name (and id) can’t be changed.") else null,
                    )
                    FField(
                        tr("Další názvy (oddělené čárkou)", "Other names (comma-separated)"), v("aka"), { set("aka", it) },
                        error = err("aka"), maxLines = 2,
                    )
                    FField(tr("Skupina", "Group"), v("group"), { set("group", it) }, error = err("group"), placeholder = tr("např. Tetry", "e.g. Tetras"))
                    val typed = SpeciesRepository.normalize(v("group").trim())
                    val sugg = data.groups.filter { SpeciesRepository.normalize(it) != typed && (typed.isEmpty() || SpeciesRepository.normalize(it).contains(typed)) }.take(8)
                    if (sugg.isNotEmpty()) {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            sugg.forEach { g -> AssistChip(onClick = { set("group", g) }, label = { Text(groupLabel(g)) }) }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(tr("Druh živočicha", "Kind"), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    ChoicePicker(kindChoices(), v("kind")) { set("kind", it) }
                    Spacer(Modifier.height(8.dp))
                    Text(tr("Voda", "Water"), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    ChoicePicker(waterChoices(), v("water").ifBlank { "fresh" }) { set("water", it) }
                }
            }

            SectionTitle(tr("Podmínky", "Conditions"), Modifier.padding(top = 0.dp))
            GlassCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        FField(tr("Teplota od °C", "Temp. from °C"), v("tMin"), { set("tMin", it) }, Modifier.weight(1f), err("tMin"), KeyboardType.Decimal)
                        FField(tr("do °C", "to °C"), v("tMax"), { set("tMax", it) }, Modifier.weight(1f), err("tMax"), KeyboardType.Decimal)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        FField(tr("pH od", "pH from"), v("phMin"), { set("phMin", it) }, Modifier.weight(1f), err("phMin"), KeyboardType.Decimal)
                        FField(tr("pH do", "pH to"), v("phMax"), { set("phMax", it) }, Modifier.weight(1f), err("phMax"), KeyboardType.Decimal)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        FField(tr("Velikost (cm)", "Size (cm)"), v("size"), { set("size", it) }, Modifier.weight(1f), err("size"), KeyboardType.Decimal)
                        FField(tr("Min. objem (l)", "Min. volume (l)"), v("vol"), { set("vol", it) }, Modifier.weight(1f), err("vol"), KeyboardType.Number)
                    }
                    FField(tr("Min. hejno (ks)", "Min. group (pcs)"), v("school"), { set("school", it) }, Modifier.fillMaxWidth(), err("school"), KeyboardType.Number, hint = tr("0 = bez hejna", "0 = not a schooler"))
                }
            }

            SectionTitle(tr("Krmení", "Feeding"), Modifier.padding(top = 0.dp))
            GlassCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp)) {
                    for ((p, title) in listOf("feedJ" to tr("Mláďata", "Juveniles"), "feedA" to tr("Dospělí", "Adults"))) {
                        Text(title, style = MaterialTheme.typography.titleSmall)
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            FField(tr("Krmení od", "Feedings from"), v(p), { set(p, it) }, Modifier.weight(1f), err(p), KeyboardType.Number)
                            FField(tr("do", "to"), v(p + "Max"), { set(p + "Max", it) }, Modifier.weight(1f), err(p + "Max"), KeyboardType.Number)
                        }
                        ChoicePicker(perChoices(), v(p + "Per").ifBlank { "d" }) { set(p + "Per", it) }
                        FField(tr("Čím a jak (česky)", "What and how (Czech)"), v(p + "Note"), { set(p + "Note", it) }, error = err(p + "Note"), maxLines = 3)
                        FField(tr("Čím a jak (anglicky)", "What and how (English)"), v(p + "NoteEn"), { set(p + "NoteEn", it) }, error = err(p + "NoteEn"), maxLines = 3)
                        Spacer(Modifier.height(8.dp))
                    }
                }
            }

            SectionTitle(tr("Povaha a soužití", "Behaviour"), Modifier.padding(top = 0.dp))
            GlassCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp)) {
                    Text(tr("Povaha", "Temperament"), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    ChoicePicker(temperChoices(), v("temper")) { set("temper", it) }
                    Spacer(Modifier.height(10.dp))
                    Text(tr("Kde plave", "Swims"), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    ChoicePicker(layerChoices(), v("layer")) { set("layer", it) }
                    Spacer(Modifier.height(10.dp))
                    Text(tr("Nebezpečí pro krevetky", "Danger to shrimp"), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    ChoicePicker(shrimpChoices(), v("shrimp")) { set("shrimp", it) }
                    Spacer(Modifier.height(8.dp))
                    SwitchLine(tr("Okusuje ploutve", "Nips fins"), v("nip") == "1") { set("nip", if (it) "1" else "0") }
                    SwitchLine(tr("Má dlouhé ploutve", "Has long fins"), v("longFins") == "1") { set("longFins", if (it) "1" else "0") }
                    SwitchLine(tr("Požírá šneky", "Eats snails"), v("snails") == "1") { set("snails", if (it) "1" else "0") }
                    SwitchLine(tr("Samci jsou mezi sebou agresivní", "Males fight each other"), v("males") == "1") { set("males", if (it) "1" else "0") }
                    FField(
                        tr("Dravost (0–2)", "Predation (0–2)"), v("pred"), { set("pred", it) }, error = err("pred"), keyboard = KeyboardType.Decimal,
                        hint = tr("0 = nežere ryby; 0,5 = ryby menší než půlka její délky…", "0 = doesn’t eat fish; 0.5 = fish under half its length…"),
                    )
                }
            }

            SectionTitle(tr("Potrava a poznámky", "Diet and notes"), Modifier.padding(top = 0.dp))
            GlassCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp)) {
                    FField(tr("Potrava (česky)", "Diet (Czech)"), v("diet"), { set("diet", it) }, error = err("diet"), minLines = 2, maxLines = 5)
                    FField(tr("Potrava (anglicky)", "Diet (English)"), v("dietEn"), { set("dietEn", it) }, error = err("dietEn"), minLines = 2, maxLines = 5)
                    FField(tr("Poznámka (česky)", "Note (Czech)"), v("note"), { set("note", it) }, error = err("note"), minLines = 2, maxLines = 6)
                    FField(tr("Poznámka (anglicky)", "Note (English)"), v("noteEn"), { set("noteEn", it) }, error = err("noteEn"), minLines = 2, maxLines = 6)
                }
            }

            if (requireSources) {
                SectionTitle(tr("Zdroje", "Sources"), Modifier.padding(top = 0.dp))
                GlassCard(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp)) {
                        FField(
                            tr("Odkud údaje máš", "Where the data comes from"), v("sources"), { set("sources", it.take(500)) }, error = err("sources"),
                            minLines = 3, maxLines = 8,
                            placeholder = tr("kniha, web, vlastní chov…", "book, website, own experience…"),
                            hint = tr("Povinné, zobrazí se veřejně. ${v("sources").length}/500", "Required, shown publicly. ${v("sources").length}/500"),
                        )
                    }
                }
            }

            generalError?.let {
                GlassCard(Modifier.fillMaxWidth(), style = GlassStyle.Light, tint = androidx.compose.ui.graphics.Color(0x33F44336)) {
                    Column(Modifier.padding(14.dp)) {
                        Text(it, style = MaterialTheme.typography.bodyMedium)
                        existingId?.let { id ->
                            Spacer(Modifier.height(8.dp))
                            GlassButton(onClick = { onOpenExisting(id) }) { Text(tr("Otevřít existující druh", "Open the existing species")) }
                        }
                    }
                }
            }

            GlassButton(
                onClick = { if (!busy) save() },
                enabled = !busy,
                modifier = Modifier.fillMaxWidth(),
                tint = MaterialTheme.colorScheme.primary,
            ) {
                if (busy) CircularProgressIndicator(Modifier.height(20.dp).padding(2.dp), strokeWidth = 2.dp, color = androidx.compose.ui.graphics.Color.White)
                else Icon(Icons.Rounded.Check, null)
                Text(if (editId == null) tr("Přidat do knihovny", "Add to the library") else tr("Uložit změny", "Save changes"))
            }
        }
    }
}

/** Po zveřejnění vlastního druhu: v akváriích ho nahradit novým id (sloučit počty), smazat lokální kopii. */
private suspend fun replaceLocalWithPublished(context: android.content.Context, from: String, to: String) {
    val dao = AppGraph.dao
    val rows = dao.stockOfSpecies(from)
    val aquariums = rows.map { it.aquariumId }.distinct()
    for (r in rows) {
        val twin = dao.stock(r.aquariumId).firstOrNull { it.speciesId == to && it.stage == r.stage }
        if (twin != null) {
            dao.updateStock(twin.copy(count = twin.count + r.count))
            dao.deleteStock(r)
        }
    }
    dao.replaceSpecies(from, to)
    aquariums.forEach { cz.opicebot.akvarko.data.TankShare.localChanged(context, it) }
    AppGraph.species.deleteLocal(from)
}

/** Výběr jedné z možností (segmentový přepínač). */
@Composable
internal fun ChoicePicker(choices: List<Pair<String, String>>, value: String, onPick: (String) -> Unit) {
    val idx = choices.indexOfFirst { it.first == value }.coerceAtLeast(0)
    GlassSegmented(choices.map { it.second }, idx, { onPick(choices[it].first) }, Modifier.padding(top = 4.dp))
}
