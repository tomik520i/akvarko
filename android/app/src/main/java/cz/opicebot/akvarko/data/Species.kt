package cz.opicebot.akvarko.data

import android.content.Context
import cz.opicebot.akvarko.i18n.AppLang
import cz.opicebot.akvarko.i18n.tr
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.text.Normalizer

@Serializable
data class Species(
    val id: String,
    val latin: String,
    val cz: String,
    val en: String = "",
    val aka: List<String> = emptyList(),
    val group: String,
    val kind: String = "fish",          // fish | shrimp | snail | amphibian (axolotl)
    val tMin: Double,
    val tMax: Double,
    val phMin: Double,
    val phMax: Double,
    val size: Double,                   // max. délka dospělce v cm
    val vol: Int,                       // min. objem akvária v litrech
    val temper: String = "P",           // P mírumilovná | S polo-agresivní | A agresivní
    val school: Int = 0,                // min. počet v hejnu (0 = není hejnová)
    val layer: String = "M",            // H hladina | M střed | D dno
    val nip: Boolean = false,           // okusuje ploutve
    val longFins: Boolean = false,      // má dlouhé ploutve
    val pred: Double = 0.0,             // požírá ryby menší než pred × vlastní délka
    val shrimp: Int = 0,                // 0 krevetkám neublíží | 1 mladé | 2 i dospělé
    val snails: Boolean = false,        // požírá šneky
    val males: Boolean = false,         // samci mezi sebou agresivní
    val feed: Int = 2,                  // doporučené krmení za den
    val diet: String = "",
    val dietEn: String = "",
    val note: String = "",
    val noteEn: String = "",
) {
    /** Název v jazyce appky. */
    val name get() = if (AppLang.isEn && en.isNotBlank()) en else cz
    /** Krátký název bez závorky („Krevetka červená (cherry)“ → „Krevetka červená“). */
    val shortName get() = name.substringBefore(" (")
    val dietText get() = if (AppLang.isEn && dietEn.isNotBlank()) dietEn else diet
    val noteText get() = if (AppLang.isEn && noteEn.isNotBlank()) noteEn else note

    val isFish get() = kind == "fish"
    val isShrimp get() = kind == "shrimp"
    val isSnail get() = kind == "snail"
    val isAmphibian get() = kind == "amphibian"

    val temperLabel
        get() = when (temper) {
            "A" -> tr("agresivní / teritoriální", "aggressive / territorial")
            "S" -> tr("polo-agresivní", "semi-aggressive")
            else -> tr("mírumilovná", "peaceful")
        }
    val layerLabel
        get() = when (layer) {
            "H" -> tr("u hladiny", "top")
            "D" -> tr("u dna", "bottom")
            else -> tr("ve středu", "middle")
        }
}

/** Vestavěná databáze druhů (assets/species.json). */
class SpeciesRepository(context: Context) {
    private val json = Json { ignoreUnknownKeys = true }

    val all: List<Species> by lazy {
        val text = context.assets.open("species.json").bufferedReader(Charsets.UTF_8).use { it.readText() }
        json.decodeFromString<List<Species>>(text)
    }

    private val byId: Map<String, Species> by lazy { all.associateBy { it.id } }

    private val searchIndex: Map<String, String> by lazy {
        all.associate { s -> s.id to normalize((listOf(s.cz, s.en, s.latin) + s.aka).filter { it.isNotBlank() }.joinToString(" | ")) }
    }

    operator fun get(id: String): Species? = byId[id]

    val groups: List<String> by lazy { all.map { it.group }.distinct() }

    /** Vyhledávání bez diakritiky, s tolerancí jednoho překlepu u delších slov. */
    fun search(query: String): List<Species> {
        val q = normalize(query).trim()
        if (q.isEmpty()) return all
        val words = q.split(' ').filter { it.isNotBlank() }
        val scored = all.mapNotNull { s ->
            val hay = searchIndex[s.id] ?: return@mapNotNull null
            var score = 0
            for (w in words) {
                score += when {
                    hay.startsWith(w) -> 100
                    hay.contains(" $w") || hay.contains("($w") -> 60
                    hay.contains(w) -> 40
                    w.length >= 4 && hay.split(' ', '|', '(', ')').any { t -> t.length >= 3 && levenshtein(t, w) <= 1 } -> 20
                    else -> return@mapNotNull null
                }
            }
            s to score
        }
        return scored.sortedWith(compareByDescending<Pair<Species, Int>> { it.second }.thenBy { it.first.name }).map { it.first }
    }

    companion object {
        fun normalize(s: String): String =
            Normalizer.normalize(s.lowercase(), Normalizer.Form.NFD)
                .replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")

        fun levenshtein(a: String, b: String): Int {
            if (kotlin.math.abs(a.length - b.length) > 1) return 2
            val dp = IntArray(b.length + 1) { it }
            for (i in 1..a.length) {
                var prev = dp[0]
                dp[0] = i
                for (j in 1..b.length) {
                    val tmp = dp[j]
                    dp[j] = minOf(dp[j] + 1, dp[j - 1] + 1, prev + if (a[i - 1] == b[j - 1]) 0 else 1)
                    prev = tmp
                }
            }
            return dp[b.length]
        }
    }
}
