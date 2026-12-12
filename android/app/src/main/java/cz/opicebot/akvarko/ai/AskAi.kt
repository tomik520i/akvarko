package cz.opicebot.akvarko.ai

import android.content.Context
import cz.opicebot.akvarko.compat.Compatibility
import cz.opicebot.akvarko.compat.Level
import cz.opicebot.akvarko.compat.Report
import cz.opicebot.akvarko.compat.StockItem
import cz.opicebot.akvarko.data.Species
import cz.opicebot.akvarko.i18n.AppLang
import cz.opicebot.akvarko.i18n.num
import cz.opicebot.akvarko.i18n.tr
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/** Záměry (šablony v assets/ai_prompts.json). */
object AskIntent {
    const val TANK_CHECK = "tank_check"
    const val PLAN_TANK = "plan_tank"
    const val SPECIES_CHECK = "species_check"
    const val PROBLEM = "problem"
    const val ISSUE_EXPLAIN = "issue_explain"
    const val GUIDE_TOPIC = "guide_topic"
    const val FEEDING = "feeding"
}

/**
 * Data, ze kterých se skládá dotaz pro AI. Žádné osobní údaje (jméno, e-mail, poloha).
 * [report] se nemusí zadávat – dopočítá se z pravidel kompatibility.
 */
data class AskAiContext(
    val volumeL: Int? = null,
    val waterType: String? = null,      // TROPICAL | COLD | MARINE
    val temp: Double? = null,
    val stock: List<StockItem> = emptyList(),
    val report: Report? = null,
    val species: Species? = null,       // species_check
    val issue: String? = null,          // issue_explain: „název: popis“
    val topic: String? = null,          // guide_topic: nadpis + text
    val feeding: String? = null,        // feeding: doporučení appky (např. „2× denně“)
)

object AskAi {
    @Volatile private var cached: JsonObject? = null

    private fun config(context: Context): JsonObject = cached ?: context.applicationContext.assets.open("ai_prompts.json")
        .bufferedReader().use { Json.parseToJsonElement(it.readText()).jsonObject }.also { cached = it }

    private fun lang() = if (AppLang.isEn) "en" else "cs"
    private fun JsonObject.l(key: String): String = this[key]!!.jsonObject[lang()]!!.jsonPrimitive.content

    fun intentLabel(context: Context, intent: String): String =
        config(context)["intents"]!!.jsonObject[intent]?.jsonObject?.l("label") ?: intent

    fun examples(context: Context, intent: String): List<String> =
        config(context)["intents"]!!.jsonObject[intent]?.jsonObject?.get("examples")?.jsonObject?.get(lang())?.jsonArray?.map { it.jsonPrimitive.content }.orEmpty()

    private val WATER = mapOf(
        "TROPICAL" to ("teplá sladká voda" to "warm freshwater"),
        "COLD" to ("studená sladká voda" to "cold freshwater"),
        "MARINE" to ("mořská voda" to "marine (saltwater)"),
    )

    private fun stockLine(s: Species, count: Int, juvenile: Boolean = false): String {
        val parts = mutableListOf(
            tr("teplota", "temperature") + " ${num(s.tMin)}–${num(s.tMax)} °C",
            "pH ${num(s.phMin)}–${num(s.phMax)}",
            tr("dospělý max.", "adult up to") + " ${num(s.size)} cm",
            tr("min. akvárium", "min. tank") + " ${s.vol} l",
            tr("povaha", "temperament") + " ${s.temperLabel}",
            if (s.school > 0) tr("hejno min. ${s.school} ks", "school of at least ${s.school}") else tr("není hejnová", "not a schooling species"),
        )
        if (s.isMarine) parts += tr("mořský", "marine") else if (s.isBrackish) parts += tr("brakický", "brackish")
        return "- ${count}× ${s.name}" + (if (juvenile) tr(" (mláďata)", " (juveniles)") else "") + " (${s.latin}): ${parts.joinToString(", ")}"
    }

    private fun speciesBlock(s: Species): String = buildList {
        add("- " + tr("Český název", "Czech name") + ": ${s.cz}")
        add("- " + tr("Anglický název", "English name") + ": ${s.en.ifBlank { "–" }}")
        add("- " + tr("Latinský název", "Latin name") + ": ${s.latin}")
        add("- " + tr("Skupina", "Group") + ": ${s.group}")
        add("- " + tr("Druh vody", "Water") + ": " + when { s.isMarine -> tr("mořský", "marine"); s.isBrackish -> tr("brakický", "brackish"); else -> tr("sladkovodní", "freshwater") })
        add("- " + tr("Teplota", "Temperature") + ": ${num(s.tMin)}–${num(s.tMax)} °C")
        add("- pH: ${num(s.phMin)}–${num(s.phMax)}")
        add("- " + tr("Velikost dospělce", "Adult size") + ": ${num(s.size)} cm")
        add("- " + tr("Minimální akvárium", "Minimum tank") + ": ${s.vol} l")
        add("- " + tr("Povaha", "Temperament") + ": ${s.temperLabel}")
        add("- " + tr("Kde plave", "Swims") + ": ${s.layerLabel}")
        add("- " + tr("Minimální hejno", "Minimum school") + ": " + if (s.school > 0) "${s.school}" else tr("není hejnová", "not a schooling species"))
        add("- " + tr("Krmení", "Feeding") + ": " + tr("mláďata ${s.feedFreqText(true)}, dospělí ${s.feedFreqText(false)}", "juveniles ${s.feedFreqText(true)}, adults ${s.feedFreqText(false)}"))
        listOf(s.feedJNoteText to tr("Mláďata – čím krmit", "Juveniles – what to feed"), s.feedANoteText to tr("Dospělí – čím krmit", "Adults – what to feed")).forEach { (t, l) -> if (t.isNotBlank()) add("- $l: $t") }
        val fl = buildList {
            if (s.kind != "fish") add(tr("druh: ", "type: ") + s.kind)
            if (s.nip) add(tr("okusuje ploutve", "nips fins"))
            if (s.longFins) add(tr("dlouhé ploutve", "long fins"))
            if (s.pred > 0) add(tr("dravec (menší než cca ${num(s.size * s.pred)} cm)", "predator (smaller than about ${num(s.size * s.pred)} cm)"))
            if (s.shrimp == 2) add(tr("loví dospělé krevetky", "hunts adult shrimp")) else if (s.shrimp == 1) add(tr("loví mladé krevetky", "hunts baby shrimp"))
            if (s.snails) add(tr("požírá šneky", "eats snails"))
            if (s.males) add(tr("samci mezi sebou agresivní", "males aggressive to each other"))
        }
        add("- " + tr("Zvláštnosti", "Special traits") + ": ${fl.joinToString(", ").ifBlank { "–" }}")
        add("- " + tr("Potrava", "Diet") + ": ${s.dietText.ifBlank { "–" }}")
        add("- " + tr("Poznámka", "Note") + ": ${s.noteText.ifBlank { "–" }}")
        if (s.aka.isNotEmpty()) add("- " + tr("Další názvy", "Other names") + ": ${s.aka.joinToString(", ")}")
        if (s.community) {
            add("- " + tr("Zdroj karty", "Card origin") + ": " + tr("komunitní druh přidaný uživatelem", "community species added by a user") + if (s.isApproved) tr(" (schváleno)", " (approved)") else "")
            add("- " + tr("Zdroje autora", "Author’s sources") + ": ${s.sources.ifBlank { tr("neuvedeny", "not given") }}")
            add("- " + tr("Věrohodnost podle komunity", "Community credibility rating") + ": " +
                (if (s.ratings > 0 && s.rating != null) "${num(s.rating)}/5 (${s.ratings})" else tr("zatím nehodnoceno", "not rated yet")))
        }
    }.joinToString("\n")

    /** Složí finální text dotazu. [question] smí být prázdná. */
    fun build(context: Context, intent: String, ctx: AskAiContext, question: String): String {
        val cfg = config(context)
        val template = cfg["intents"]!!.jsonObject[intent]?.jsonObject?.l("template") ?: return ""
        val stock = ctx.stock.filter { it.count > 0 }
        val report = ctx.report ?: if (ctx.volumeL != null && stock.isNotEmpty()) Compatibility.analyze(ctx.volumeL, ctx.temp, stock, ctx.waterType) else null
        val tank = buildList {
            ctx.volumeL?.let { add("- " + tr("Objem", "Volume") + ": $it l") }
            WATER[ctx.waterType]?.let { add("- " + tr("Typ vody", "Water type") + ": " + tr(it.first, it.second)) }
            ctx.temp?.let { add("- " + tr("Teplota", "Temperature") + ": ${num(it)} °C") }
        }.joinToString("\n").ifBlank { tr("- (údaje nezadány)", "- (not provided)") }
        val issues = report?.issues?.takeIf { it.isNotEmpty() }?.joinToString("\n") {
            val lv = when (it.level) { Level.OK -> tr("v pořádku", "ok"); Level.WARN -> tr("pozor", "caution"); Level.BAD -> tr("problém", "problem") }
            "- [$lv] ${it.title}" + if (it.detail.isNotBlank()) ": ${it.detail}" else ""
        } ?: tr("- žádné", "- none")
        val verdict = when (report?.level) {
            Level.OK -> tr("hodí se", "fine"); Level.WARN -> tr("opatrně", "caution"); Level.BAD -> tr("nehodí se", "not suitable")
            null -> tr("nezjištěn", "not available")
        }
        val vals = mapOf(
            "tank" to tank,
            "stock" to (stock.takeIf { it.isNotEmpty() }?.joinToString("\n") { stockLine(it.species, it.count, it.juvenile) } ?: tr("- (zatím žádné ryby)", "- (no fish yet)")),
            "verdict" to verdict,
            "issues" to issues,
            "species" to (ctx.species?.let(::speciesBlock) ?: ""),
            "issue" to (ctx.issue ?: ""),
            "topic" to (ctx.topic ?: ""),
            "feeding" to (ctx.feeding ?: tr("(není k dispozici)", "(not available)")),
            "question" to question.trim().ifBlank { cfg.l("noQuestion") },
        )
        val common = cfg["common"]!!.jsonObject
        var out = template.replace(Regex("\\{\\{(role|note)\\}\\}")) { common.l(it.groupValues[1]) }
        out = out.replace(Regex("\\{\\{(\\w+)\\}\\}")) { m -> vals[m.groupValues[1]] ?: m.value }
        return out.replace(Regex("\n{3,}"), "\n\n").trim()
    }
}
