package cz.opicebot.akvarko.ui.guide

import android.content.Context
import cz.opicebot.akvarko.i18n.AppLang
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.int

/** Dvojjazyčný text z guide.json. */
@Serializable
data class GText(val cs: String = "", val en: String = "") {
    val text: String get() = if (AppLang.isEn && en.isNotBlank()) en else cs
}

@Serializable
data class GuideType(
    val id: String,
    val title: GText,
    val sub: GText,
    val icon: String = "",
    val difficulty: Int = 1,
    val temp: String = "",
    val setupCost: GText = GText(),
    val upkeep: GText = GText(),
    val equipment: List<GText> = emptyList(),
    val pros: List<GText> = emptyList(),
    val cons: List<GText> = emptyList(),
    val examples: List<String> = emptyList(),
)

@Serializable
data class GuideCompareRow(val label: GText, val values: Map<String, GText> = emptyMap())

@Serializable
data class GuideTip(val icon: String = "", val title: GText, val text: GText) {
    /** Druhá část ikony („fa|Material“) = jméno Material ikony. */
    val materialIcon: String get() = icon.substringAfter('|', "")
}

@Serializable
data class GuideComboRaw(
    val id: String,
    val title: GText,
    val water: String,
    val volume: Int,
    val temp: Double,
    val stock: List<List<JsonPrimitive>> = emptyList(),
    val why: GText = GText(),
    val level: String = "beginner",
)

@Serializable
data class GuideData(
    val types: List<GuideType> = emptyList(),
    val compare: List<GuideCompareRow> = emptyList(),
    val tips: List<GuideTip> = emptyList(),
    val combos: List<GuideComboRaw> = emptyList(),
)

/** Kombinace osádky z průvodce, přeložená do aktuálního jazyka – bere ji i zkušební akvárko. [water] = TROPICAL | COLD | MARINE. */
data class GuideCombo(
    val id: String,
    val title: String,
    val water: String,
    val volume: Int,
    val temp: Double,
    val stock: List<Pair<String, Int>>,
    val why: String,
    val level: String,
)

object Guide {
    private val json = Json { ignoreUnknownKeys = true }
    @Volatile private var cache: GuideData? = null

    /** Načte assets/guide.json (jen jednou). */
    fun load(context: Context): GuideData = cache ?: synchronized(this) {
        cache ?: runCatching {
            val text = context.applicationContext.assets.open("guide.json").bufferedReader(Charsets.UTF_8).use { it.readText() }
            json.decodeFromString<GuideData>(text)
        }.getOrDefault(GuideData()).also { cache = it }
    }

    /** Kombinace v aktuálním jazyce aplikace. */
    fun combos(context: Context): List<GuideCombo> = load(context).combos.map { c ->
        GuideCombo(
            id = c.id,
            title = c.title.text,
            water = c.water,
            volume = c.volume,
            temp = c.temp,
            stock = c.stock.mapNotNull { p -> if (p.size >= 2) p[0].content to p[1].int else null },
            why = c.why.text,
            level = c.level,
        )
    }
}
