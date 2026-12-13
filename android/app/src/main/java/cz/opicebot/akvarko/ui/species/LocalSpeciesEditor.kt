package cz.opicebot.akvarko.ui.species

import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cz.opicebot.akvarko.AppGraph
import cz.opicebot.akvarko.data.Species
import cz.opicebot.akvarko.data.SpeciesRepository
import cz.opicebot.akvarko.data.TankShare
import cz.opicebot.akvarko.i18n.tr
import cz.opicebot.akvarko.ui.EmptyState
import cz.opicebot.akvarko.ui.SectionTitle
import cz.opicebot.akvarko.ui.glass.GlassButton
import cz.opicebot.akvarko.ui.glass.GlassCard
import cz.opicebot.akvarko.ui.glass.GlassPage
import cz.opicebot.akvarko.ui.glass.GlassStyle
import cz.opicebot.akvarko.ui.glass.LocalNavInset
import kotlinx.coroutines.launch

private const val LOCAL_GROUP = "Vlastní"

/** Pole, která se po chybě rozbalí ve skládací kartě „Více podrobností“. */
private val DETAIL_KEYS = setOf("latin", "group", "pred", "diet", "note", "feedANote", "feedJNote")

private fun Map<String, String>.dec(k: String): Double? = this[k]?.trim()?.replace(',', '.')?.toDoubleOrNull()

private fun defaultLocalForm(water: String): Map<String, String> {
    val marine = water == "marine"
    return mapOf(
        "kind" to "fish", "water" to water,
        "tMin" to (if (marine) "24" else "22"), "tMax" to (if (marine) "27" else "26"),
        "phMin" to (if (marine) "8,0" else "6,5"), "phMax" to (if (marine) "8,4" else "7,5"),
        "size" to (if (marine) "8" else "5"), "vol" to (if (marine) "200" else "60"),
        "school" to "0", "temper" to "P", "layer" to "M", "shrimp" to "0", "pred" to "0",
        "nip" to "0", "longFins" to "0", "snails" to "0", "males" to "0",
        "feedA" to "1", "feedAMax" to "2", "feedAPer" to "d",
        "feedJ" to "2", "feedJMax" to "3", "feedJPer" to "d",
    )
}

private fun validateLocal(f: Map<String, String>): Map<String, String> {
    val e = LinkedHashMap<String, String>()
    fun s(k: String) = (f[k] ?: "").trim()
    val tooLong = tr("Nejvýš 600 znaků.", "At most 600 characters.")

    if (s("cz").length !in 2..60) e["cz"] = tr("Název: 2–60 znaků.", "Name: 2–60 characters.")
    if (s("latin").length > 80) e["latin"] = tr("Nejvýš 80 znaků.", "At most 80 characters.")
    if (s("group").length > 40) e["group"] = tr("Nejvýš 40 znaků.", "At most 40 characters.")

    val tMin = f.dec("tMin"); val tMax = f.dec("tMax")
    if (tMin == null || tMin < 0 || tMin > 40) e["tMin"] = tr("0–40 °C", "0–40 °C")
    if (tMax == null || tMax < 0 || tMax > 40) e["tMax"] = tr("0–40 °C", "0–40 °C")
    else if (tMin != null && tMax < tMin) e["tMax"] = tr("Aspoň jako minimum.", "At least the minimum.")
    val phMin = f.dec("phMin"); val phMax = f.dec("phMax")
    if (phMin == null || phMin < 3.0 || phMin > 10.0) e["phMin"] = tr("3,0–10,0", "3.0–10.0")
    if (phMax == null || phMax < 3.0 || phMax > 10.0) e["phMax"] = tr("3,0–10,0", "3.0–10.0")
    else if (phMin != null && phMax < phMin) e["phMax"] = tr("Aspoň jako minimum.", "At least the minimum.")
    val size = f.dec("size")
    if (size == null || size < 0.3 || size > 150) e["size"] = tr("0,3–150 cm", "0.3–150 cm")
    val vol = s("vol").toIntOrNull()
    if (vol == null || vol < 1 || vol > 10000) e["vol"] = tr("1–10000 l (celé číslo)", "1–10000 l (whole number)")
    val school = s("school").toIntOrNull()
    if (school == null || school < 0 || school > 100) e["school"] = tr("0–100 ks", "0–100 pcs")
    val pred = f.dec("pred")
    if (pred == null || pred < 0 || pred > 2) e["pred"] = tr("0–2", "0–2")
    for (p in listOf("feedJ", "feedA")) {
        val lo = s(p).toIntOrNull()
        val hi = s(p + "Max").toIntOrNull()
        if (lo == null || lo < 1 || lo > 6) e[p] = tr("1–6", "1–6")
        if (hi == null || hi < 1 || hi > 6) e[p + "Max"] = tr("1–6", "1–6")
        else if (lo != null && hi < lo) e[p + "Max"] = tr("Aspoň jako „od“.", "At least the “from” value.")
        if (s(p + "Per") !in setOf("d", "w")) e[p + "Per"] = tr("Za den nebo za týden.", "Per day or per week.")
        if (s(p + "Note").length > 600) e[p + "Note"] = tooLong
    }
    if (s("diet").length > 600) e["diet"] = tooLong
    if (s("note").length > 600) e["note"] = tooLong
    return e
}

/**
 * Vlastní (lokální) druh: žije jen v telefonu, bez účtu a bez schvalování.
 * [editId] = úprava vlastního druhu, [fromId] = kopie existujícího druhu, jinak nový (předvyplněný název a voda).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LocalSpeciesEditorScreen(
    editId: String?,
    fromId: String?,
    prefillName: String?,
    waterHint: String?,
    onBack: () -> Unit,
    onSaved: (String) -> Unit,
) {
    val repo = AppGraph.species
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val data by repo.state.collectAsStateWithLifecycle()
    val title = if (editId == null) tr("Vlastní druh", "Custom species") else tr("Upravit vlastní druh", "Edit custom species")
    val editing = editId?.let { data[it] }?.takeIf { it.local }
    val source: Species? = editing ?: fromId?.takeIf { it.isNotBlank() }?.let { data[it] }

    if (editId != null && editing == null) {
        GlassPage(title = title, onBack = onBack, backIcon = Icons.AutoMirrored.Filled.ArrowBack) {
            EmptyState(Icons.Rounded.Info, tr("Druh nenalezen", "Species not found"), "")
        }
        return
    }

    val form = rememberSaveable(editId, fromId, saver = formSaver) {
        mutableStateMapOf<String, String>().also { m ->
            m.putAll(defaultLocalForm(if (waterHint == "MARINE") "marine" else "fresh"))
            if (source != null) {
                m["latin"] = source.latin
                PROPOSABLE_FIELDS.forEach { m[it.key] = source.rawValue(it.key) }
                // vlastní druh má jeden název a jeden text pro oba jazyky – předvyplnit to, co uživatel právě vidí
                m["diet"] = source.dietText; m["note"] = source.noteText
                m["feedANote"] = source.feedANoteText; m["feedJNote"] = source.feedJNoteText
                if (editing == null) {
                    // pomlčka, ne závorka: shortName závorku usekne a kopie by v akváriu vypadala jako originál
                    m["cz"] = source.name + tr(" – vlastní", " – custom")
                    m["group"] = ""
                } else {
                    m["cz"] = source.name
                    if (source.group == LOCAL_GROUP) m["group"] = ""
                }
            } else {
                m["cz"] = prefillName?.trim().orEmpty()
            }
        }
    }
    var showErrors by rememberSaveable { mutableStateOf(false) }
    var moreOpen by rememberSaveable { mutableStateOf(false) }
    var busy by rememberSaveable { mutableStateOf(false) }

    val errors = validateLocal(form)
    fun err(k: String): String? = if (showErrors) errors[k] else null
    fun v(k: String) = form[k] ?: ""
    fun set(k: String, value: String) { form[k] = value }
    val detailsOpen = moreOpen || (showErrors && DETAIL_KEYS.any { it in errors })

    fun save() {
        showErrors = true
        if (errors.isNotEmpty() || busy) return
        busy = true
        fun txt(k: String) = v(k).trim()
        fun d(k: String) = v(k).trim().replace(',', '.').toDouble()
        fun i(k: String) = v(k).trim().toInt()
        val name = txt("cz")
        val id = editId ?: repo.newLocalId(name)
        val feedA = i("feedA")
        val keep = source
        val s = Species(
            id = id,
            latin = txt("latin"),
            cz = name,
            en = "", // jeden název, jak ho uživatel napsal, v obou jazycích
            aka = keep?.aka ?: emptyList(),
            group = txt("group").ifBlank { LOCAL_GROUP },
            kind = v("kind").ifBlank { "fish" },
            water = v("water").ifBlank { "fresh" },
            tMin = d("tMin"), tMax = d("tMax"), phMin = d("phMin"), phMax = d("phMax"),
            size = d("size"), vol = i("vol"),
            temper = v("temper").ifBlank { "P" },
            school = i("school"),
            layer = v("layer").ifBlank { "M" },
            nip = v("nip") == "1", longFins = v("longFins") == "1",
            pred = d("pred"),
            shrimp = v("shrimp").toIntOrNull() ?: 0,
            snails = v("snails") == "1", males = v("males") == "1",
            feed = if (v("feedAPer") == "w") 1 else feedA.coerceIn(1, 6),
            feedJ = i("feedJ"), feedJMax = i("feedJMax"), feedJPer = v("feedJPer").ifBlank { "d" },
            feedA = feedA, feedAMax = i("feedAMax"), feedAPer = v("feedAPer").ifBlank { "d" },
            feedJNote = txt("feedJNote"), feedANote = txt("feedANote"), diet = txt("diet"), note = txt("note"),
            local = true,
        )
        scope.launch {
            repo.saveLocal(s)
            AppGraph.dao.stockOfSpecies(id).map { it.aquariumId }.distinct().forEach { TankShare.localChanged(context, it) }
            onSaved(id)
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
                    Icon(Icons.Rounded.PhoneAndroid, null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.padding(horizontal = 6.dp))
                    Text(
                        tr(
                            "Vlastní druh je jen tvůj: uloží se v telefonu, nikam se neposílá a nic se neschvaluje. Když akvárko sdílíš s rodinou, druh se jim přenese spolu s ním.",
                            "A custom species is yours only: it is saved on this phone, never sent anywhere and needs no approval. If you share the tank with family, the species goes along with it.",
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }

            SectionTitle(tr("Základ", "Basics"), Modifier.padding(top = 0.dp))
            GlassCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp)) {
                    FField(tr("Název", "Name"), v("cz"), { set("cz", it) }, error = err("cz"))
                    Spacer(Modifier.height(4.dp))
                    Text(tr("Druh živočicha", "Kind"), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    ChoicePicker(kindChoices(), v("kind")) { set("kind", it) }
                    Spacer(Modifier.height(8.dp))
                    Text(tr("Voda", "Water"), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    ChoicePicker(waterChoices(), v("water").ifBlank { "fresh" }) { set("water", it) }
                    Spacer(Modifier.height(8.dp))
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
                    FField(
                        tr("Min. hejno (ks)", "Min. group (pcs)"), v("school"), { set("school", it) }, Modifier.fillMaxWidth(), err("school"),
                        KeyboardType.Number, hint = tr("0 = bez hejna", "0 = not a schooler"),
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(tr("Povaha", "Temperament"), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    ChoicePicker(temperChoices(), v("temper")) { set("temper", it) }
                }
            }

            SectionTitle(tr("Krmení", "Feeding"), Modifier.padding(top = 0.dp))
            GlassCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp)) {
                    for ((p, label) in listOf("feedA" to tr("Dospělí", "Adults"), "feedJ" to tr("Mláďata", "Juveniles"))) {
                        Text(label, style = MaterialTheme.typography.titleSmall)
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            FField(tr("Krmení od", "Feedings from"), v(p), { set(p, it) }, Modifier.weight(1f), err(p), KeyboardType.Number)
                            FField(tr("do", "to"), v(p + "Max"), { set(p + "Max", it) }, Modifier.weight(1f), err(p + "Max"), KeyboardType.Number)
                        }
                        ChoicePicker(perChoices(), v(p + "Per").ifBlank { "d" }) { set(p + "Per", it) }
                        Spacer(Modifier.height(8.dp))
                    }
                }
            }

            GlassCard(Modifier.fillMaxWidth()) {
                Column {
                    Row(
                        Modifier.fillMaxWidth().clickable { moreOpen = !detailsOpen }.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(tr("Více podrobností", "More details"), Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
                        Icon(if (detailsOpen) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore, null)
                    }
                    if (detailsOpen) {
                        Column(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp)) {
                            FField(
                                tr("Latinský název (nepovinné)", "Latin name (optional)"), v("latin"), { set("latin", it) }, error = err("latin"),
                                placeholder = "Paracheirodon innesi",
                            )
                            FField(
                                tr("Skupina (nepovinné)", "Group (optional)"), v("group"), { set("group", it) }, error = err("group"),
                                placeholder = tr("Vlastní", "Custom"),
                            )
                            val typed = SpeciesRepository.normalize(v("group").trim())
                            val sugg = data.groups.filter { SpeciesRepository.normalize(it) != typed && (typed.isEmpty() || SpeciesRepository.normalize(it).contains(typed)) }.take(8)
                            if (sugg.isNotEmpty()) {
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    sugg.forEach { g -> AssistChip(onClick = { set("group", g) }, label = { Text(groupLabel(g)) }) }
                                }
                            }
                            Spacer(Modifier.height(8.dp))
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
                            FField(tr("Potrava", "Diet"), v("diet"), { set("diet", it) }, error = err("diet"), minLines = 2, maxLines = 5)
                            FField(tr("Poznámka", "Note"), v("note"), { set("note", it) }, error = err("note"), minLines = 2, maxLines = 6)
                            FField(tr("Krmení dospělých: čím a jak", "Adults feeding: what and how"), v("feedANote"), { set("feedANote", it) }, error = err("feedANote"), maxLines = 3)
                            FField(tr("Krmení mláďat: čím a jak", "Juveniles feeding: what and how"), v("feedJNote"), { set("feedJNote", it) }, error = err("feedJNote"), maxLines = 3)
                        }
                    }
                }
            }

            if (showErrors && errors.isNotEmpty()) {
                Text(tr("Oprav prosím zvýrazněná pole.", "Please fix the highlighted fields."), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
            }

            GlassButton(
                onClick = { save() },
                enabled = !busy,
                modifier = Modifier.fillMaxWidth(),
                tint = MaterialTheme.colorScheme.primary,
            ) {
                Icon(Icons.Rounded.Check, null)
                Text(tr("Uložit vlastní druh", "Save custom species"))
            }
        }
    }
}
