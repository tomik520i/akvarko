package cz.opicebot.akvarko.ui.species

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import cz.opicebot.akvarko.data.Species
import cz.opicebot.akvarko.data.SpeciesChange
import cz.opicebot.akvarko.data.looseBool
import cz.opicebot.akvarko.data.looseDouble
import cz.opicebot.akvarko.i18n.groupName
import cz.opicebot.akvarko.i18n.num
import cz.opicebot.akvarko.i18n.tr
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

/** Typ pole druhu ve formulářích (návrh opravy, zobrazení změn). */
internal enum class FT { Text, Dec, Int, Bool, Choice, List }

internal class FieldDef(
    val key: String,
    private val cs: String,
    private val en: String,
    val type: FT,
    val choices: () -> List<Pair<String, String>> = { emptyList() },
    val multiline: Boolean = false,
) {
    val label get() = tr(cs, en)
}

internal fun kindChoices() = listOf(
    "fish" to tr("Ryba", "Fish"),
    "shrimp" to tr("Krevetka", "Shrimp"),
    "snail" to tr("Šnek", "Snail"),
    "amphibian" to tr("Obojživelník", "Amphibian"),
)

internal fun waterChoices() = listOf(
    "fresh" to tr("Sladká", "Fresh"),
    "brackish" to tr("Brakická", "Brackish"),
    "marine" to tr("Mořská", "Marine"),
)

internal fun temperChoices() = listOf(
    "P" to tr("Mírumilovná", "Peaceful"),
    "S" to tr("Polo-agresivní", "Semi-aggr."),
    "A" to tr("Agresivní", "Aggressive"),
)

internal fun layerChoices() = listOf(
    "H" to tr("Hladina", "Top"),
    "M" to tr("Střed", "Middle"),
    "D" to tr("Dno", "Bottom"),
)

internal fun perChoices() = listOf(
    "d" to tr("Za den", "Per day"),
    "w" to tr("Za týden", "Per week"),
)

internal fun shrimpChoices() = listOf(
    "0" to tr("Neublíží", "Safe"),
    "1" to tr("Mladé", "Babies"),
    "2" to tr("I dospělé", "Adults too"),
)

/** Pole, která jde navrhnout k opravě (bez id a latinského názvu). */
internal val PROPOSABLE_FIELDS: List<FieldDef> = listOf(
    FieldDef("cz", "Český název", "Czech name", FT.Text),
    FieldDef("en", "Anglický název", "English name", FT.Text),
    FieldDef("aka", "Další názvy", "Other names", FT.List),
    FieldDef("group", "Skupina", "Group", FT.Text),
    FieldDef("kind", "Druh živočicha", "Kind", FT.Choice, ::kindChoices),
    FieldDef("water", "Voda", "Water", FT.Choice, ::waterChoices),
    FieldDef("tMin", "Teplota od (°C)", "Temp. from (°C)", FT.Dec),
    FieldDef("tMax", "Teplota do (°C)", "Temp. to (°C)", FT.Dec),
    FieldDef("phMin", "pH od", "pH from", FT.Dec),
    FieldDef("phMax", "pH do", "pH to", FT.Dec),
    FieldDef("size", "Velikost (cm)", "Size (cm)", FT.Dec),
    FieldDef("vol", "Min. objem (l)", "Min. volume (l)", FT.Int),
    FieldDef("temper", "Povaha", "Temperament", FT.Choice, ::temperChoices),
    FieldDef("school", "Min. hejno (ks)", "Min. group (pcs)", FT.Int),
    FieldDef("layer", "Kde plave", "Swims", FT.Choice, ::layerChoices),
    FieldDef("nip", "Okusuje ploutve", "Nips fins", FT.Bool),
    FieldDef("longFins", "Dlouhé ploutve", "Long fins", FT.Bool),
    FieldDef("pred", "Dravost (násobek délky)", "Predation (× own length)", FT.Dec),
    FieldDef("shrimp", "Nebezpečí pro krevetky", "Danger to shrimp", FT.Choice, ::shrimpChoices),
    FieldDef("snails", "Požírá šneky", "Eats snails", FT.Bool),
    FieldDef("males", "Samci agresivní mezi sebou", "Males fight each other", FT.Bool),
    FieldDef("feedJ", "Mláďata: krmení od", "Juveniles: feedings from", FT.Int),
    FieldDef("feedJMax", "Mláďata: krmení do", "Juveniles: feedings to", FT.Int),
    FieldDef("feedJPer", "Mláďata: za", "Juveniles: per", FT.Choice, ::perChoices),
    FieldDef("feedJNote", "Mláďata: čím krmit (česky)", "Juveniles: what to feed (Czech)", FT.Text, multiline = true),
    FieldDef("feedJNoteEn", "Mláďata: čím krmit (anglicky)", "Juveniles: what to feed (English)", FT.Text, multiline = true),
    FieldDef("feedA", "Dospělí: krmení od", "Adults: feedings from", FT.Int),
    FieldDef("feedAMax", "Dospělí: krmení do", "Adults: feedings to", FT.Int),
    FieldDef("feedAPer", "Dospělí: za", "Adults: per", FT.Choice, ::perChoices),
    FieldDef("feedANote", "Dospělí: čím krmit (česky)", "Adults: what to feed (Czech)", FT.Text, multiline = true),
    FieldDef("feedANoteEn", "Dospělí: čím krmit (anglicky)", "Adults: what to feed (English)", FT.Text, multiline = true),
    FieldDef("diet", "Potrava (česky)", "Diet (Czech)", FT.Text, multiline = true),
    FieldDef("dietEn", "Potrava (anglicky)", "Diet (English)", FT.Text, multiline = true),
    FieldDef("note", "Poznámka (česky)", "Note (Czech)", FT.Text, multiline = true),
    FieldDef("noteEn", "Poznámka (anglicky)", "Note (English)", FT.Text, multiline = true),
)

internal fun fieldDef(key: String): FieldDef? = PROPOSABLE_FIELDS.firstOrNull { it.key == key }

internal fun fieldLabel(key: String): String = fieldDef(key)?.label ?: when (key) {
    "latin" -> tr("Latinský název", "Latin name")
    "sources" -> tr("Zdroje", "Sources")
    else -> key
}

private fun raw(d: Double): String = if (d % 1.0 == 0.0) d.toLong().toString() else d.toString()

/** Hodnota pole druhu jako text pro formulář. */
internal fun Species.rawValue(key: String): String = when (key) {
    "latin" -> latin
    "cz" -> cz
    "en" -> en
    "aka" -> aka.joinToString(", ")
    "group" -> group
    "kind" -> kind
    "water" -> water
    "tMin" -> raw(tMin)
    "tMax" -> raw(tMax)
    "phMin" -> raw(phMin)
    "phMax" -> raw(phMax)
    "size" -> raw(size)
    "vol" -> vol.toString()
    "temper" -> temper
    "school" -> school.toString()
    "layer" -> layer
    "nip" -> if (nip) "1" else "0"
    "longFins" -> if (longFins) "1" else "0"
    "pred" -> raw(pred)
    "shrimp" -> shrimp.toString()
    "snails" -> if (snails) "1" else "0"
    "males" -> if (males) "1" else "0"
    "feed" -> feed.toString()
    "feedJ" -> feedJ.toString()
    "feedJMax" -> feedJMax.toString()
    "feedJPer" -> feedJPer
    "feedJNote" -> feedJNote
    "feedJNoteEn" -> feedJNoteEn
    "feedA" -> feedA.toString()
    "feedAMax" -> feedAMax.toString()
    "feedAPer" -> feedAPer
    "feedANote" -> feedANote
    "feedANoteEn" -> feedANoteEn
    "diet" -> diet
    "dietEn" -> dietEn
    "note" -> note
    "noteEn" -> noteEn
    "sources" -> sources
    else -> ""
}

/** Text z formuláře → JSON hodnota podle typu pole; null = nesmysl (nejde převést). */
internal fun fieldJson(def: FieldDef, rawText: String): JsonElement? {
    val t = rawText.trim()
    return when (def.type) {
        FT.Text -> JsonPrimitive(t)
        FT.Dec -> t.replace(',', '.').toDoubleOrNull()?.let { JsonPrimitive(it) }
        FT.Int -> t.toIntOrNull()?.let { JsonPrimitive(it) }
        FT.Bool -> JsonPrimitive(t == "1")
        FT.Choice -> if (def.key == "shrimp") t.toIntOrNull()?.let { JsonPrimitive(it) } else JsonPrimitive(t)
        FT.List -> JsonArray(t.split(',', ';').map { it.trim() }.filter { it.isNotEmpty() }.map { JsonPrimitive(it) })
    }
}

/** Hodnota pole z návrhu / serveru čitelně (pro „teď → navrženo“). */
internal fun displayValue(def: FieldDef?, el: JsonElement?): String {
    if (el == null || el is JsonNull) return "–"
    val type = def?.type ?: FT.Text
    return when (type) {
        FT.Bool -> if (el.looseBool()) tr("ano", "yes") else tr("ne", "no")
        FT.Dec, FT.Int -> el.looseDouble()?.let { num(it) } ?: "–"
        FT.Choice -> {
            val k = if (def?.key == "shrimp") el.looseDouble()?.toInt()?.toString() else (el as? JsonPrimitive)?.contentOrNull
            def?.choices?.invoke()?.firstOrNull { it.first == k }?.second ?: (k ?: "–")
        }
        FT.List -> (el as? JsonArray)?.mapNotNull { (it as? JsonPrimitive)?.contentOrNull }?.joinToString(", ")?.ifBlank { null } ?: "–"
        FT.Text -> ((el as? JsonPrimitive)?.contentOrNull ?: el.toString()).ifBlank { "–" }
    }
}

/** „pole: teď → navrženo“ pro každé navržené pole. */
@Composable
internal fun ChangeDiff(change: SpeciesChange, modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        change.proposed.forEach { (k, v) ->
            val def = fieldDef(k)
            Column {
                Text(fieldLabel(k), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(displayValue(def, change.before[k]), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("  →  ", style = MaterialTheme.typography.bodyMedium)
                    Text(displayValue(def, v), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
                }
            }
        }
    }
}

/** Textové pole formuláře s chybou. */
@Composable
internal fun FField(
    label: String,
    value: String,
    onChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    error: String? = null,
    keyboard: KeyboardType = KeyboardType.Text,
    minLines: Int = 1,
    maxLines: Int = 1,
    placeholder: String? = null,
    hint: String? = null,
    enabled: Boolean = true,
) {
    OutlinedTextField(
        value, onChange, modifier.fillMaxWidth().padding(vertical = 3.dp),
        label = { Text(label) },
        placeholder = placeholder?.let { { Text(it) } },
        isError = error != null,
        supportingText = (error ?: hint)?.let { { Text(it) } },
        keyboardOptions = KeyboardOptions(keyboardType = keyboard),
        minLines = minLines,
        maxLines = maxLines,
        singleLine = maxLines == 1,
        enabled = enabled,
    )
}

@Composable
internal fun SwitchLine(title: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(title, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
        Spacer(Modifier.width(8.dp))
        Switch(checked, onChange)
    }
}

internal fun groupLabel(g: String) = groupName(g)
