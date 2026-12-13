package cz.opicebot.akvarko.data

import android.content.Context
import android.util.Log
import cz.opicebot.akvarko.AppGraph
import cz.opicebot.akvarko.i18n.AppLang
import cz.opicebot.akvarko.i18n.tr
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonObject
import java.io.File
import java.text.Normalizer
import kotlin.math.roundToInt

@Serializable
data class Species(
    val id: String,
    val latin: String,
    val cz: String,
    val en: String = "",
    val aka: List<String> = emptyList(),
    val group: String,
    val kind: String = "fish",          // fish | shrimp | snail | amphibian (axolotl)
    val water: String = "fresh",        // fresh sladká | brackish brakická | marine mořská (chybí = fresh)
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
    val feed: Int = 2,                  // dospělci za den (zpětná kompatibilita se starými verzemi)
    val feedJ: Int = minOf(feed + 1, 6),    // mláďata: spodní hranice počtu krmení
    val feedJMax: Int = feedJ,              // mláďata: horní hranice
    val feedJPer: String = "d",             // d za den | w za týden
    val feedA: Int = feed,                  // dospělci: spodní hranice
    val feedAMax: Int = feedA,
    val feedAPer: String = "d",
    val feedJNote: String = "",
    val feedJNoteEn: String = "",
    val feedANote: String = "",
    val feedANoteEn: String = "",
    val diet: String = "",
    val dietEn: String = "",
    val note: String = "",
    val noteEn: String = "",
    // ---- komunitní knihovna (vestavěné druhy mají výchozí hodnoty)
    val community: Boolean = false,     // přidal ho uživatel appky
    val local: Boolean = false,         // vlastní druh – jen v tomhle telefonu (a u rodiny přes sdílení)
    val status: String = "",            // community | approved (u komunitních)
    val sources: String = "",           // odkud autor čerpal (veřejné)
    val rating: Double? = null,         // věrohodnost údajů – průměr 1–5, null = zatím nehodnoceno
    val ratings: Int = 0,               // počet hodnocení
) {
    /** Název v jazyce appky. */
    val name get() = if (AppLang.isEn && en.isNotBlank()) en else cz
    /** Krátký název bez závorky („Krevetka červená (cherry)“ → „Krevetka červená“). */
    val shortName get() = name.substringBefore(" (")
    val dietText get() = if (AppLang.isEn && dietEn.isNotBlank()) dietEn else diet
    val noteText get() = if (AppLang.isEn && noteEn.isNotBlank()) noteEn else note
    val feedJNoteText get() = if (AppLang.isEn && feedJNoteEn.isNotBlank()) feedJNoteEn else feedJNote
    val feedANoteText get() = if (AppLang.isEn && feedANoteEn.isNotBlank()) feedANoteEn else feedANote

    /** Text frekvence krmení: „3–5× denně“ / „2× týdně“. */
    fun feedFreqText(juvenile: Boolean): String {
        val lo = if (juvenile) feedJ else feedA
        val hi = maxOf(lo, if (juvenile) feedJMax else feedAMax)
        val per = if (juvenile) feedJPer else feedAPer
        val n = if (hi == lo) "$lo×" else "$lo–$hi×"
        return n + if (per == "w") tr(" týdně", " a week") else tr(" denně", " a day")
    }
    /** Krmení za týden (spodní hranice) pro daný stav. */
    fun feedPerWeek(juvenile: Boolean): Int {
        val n = if (juvenile) feedJ else feedA
        return if ((if (juvenile) feedJPer else feedAPer) == "w") n else n * 7
    }
    /** Krmení za týden (horní hranice) pro daný stav. */
    fun feedPerWeekMax(juvenile: Boolean): Int {
        val n = maxOf(if (juvenile) feedJ else feedA, if (juvenile) feedJMax else feedAMax)
        return if ((if (juvenile) feedJPer else feedAPer) == "w") n else n * 7
    }

    val isFish get() = kind == "fish"
    val isShrimp get() = kind == "shrimp"
    val isSnail get() = kind == "snail"
    val isAmphibian get() = kind == "amphibian"
    val isMarine get() = water == "marine"
    val isBrackish get() = water == "brackish"
    val isFresh get() = !isMarine && !isBrackish

    /** Komunitní druh, který admin už schválil. */
    val isApproved get() = community && status == "approved"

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

/**
 * Neměnný snímek knihovny druhů: vestavěné (s opravami ze serveru) + komunitní.
 * Každá změna vytvoří nový snímek, takže `StateFlow` vždy pošle novou hodnotu.
 */
class SpeciesData internal constructor(
    /** Vestavěné → komunitní (skryté komunitní druhy tu nejsou). */
    val all: List<Species>,
    /** Komunitní druhy, které server skryl nebo smazal, ale v mých akváriích pořád jsou. */
    private val retired: Map<String, Species>,
    /** Kdy se naposledy podařilo stáhnout katalog (0 = nikdy). */
    val fetchedAt: Long,
    /** Druhy, které jsem do knihovny přidal já. */
    val mine: Set<String>,
) {
    val byId: Map<String, Species> = all.associateBy { it.id }
    val groups: List<String> = all.map { it.group }.distinct()
    val community: List<Species> get() = all.filter { it.community }

    operator fun get(id: String): Species? = byId[id] ?: retired[id]

    private val searchIndex: Map<String, String> by lazy {
        all.associate { s -> s.id to SpeciesRepository.normalize((listOf(s.cz, s.en, s.latin) + s.aka).filter { it.isNotBlank() }.joinToString(" | ")) }
    }

    /** Vyhledávání bez diakritiky, s tolerancí jednoho překlepu u delších slov. */
    fun search(query: String): List<Species> {
        val q = SpeciesRepository.normalize(query).trim()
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
                    w.length >= 4 && hay.split(' ', '|', '(', ')').any { t -> t.length >= 3 && SpeciesRepository.levenshtein(t, w) <= 1 } -> 20
                    else -> return@mapNotNull null
                }
            }
            s to score
        }
        return scored.sortedWith(compareByDescending<Pair<Species, Int>> { it.second }.thenBy { it.first.name }).map { it.first }
    }
}

/** Co si appka pamatuje z katalogu v souboru (funguje i offline). */
@Serializable
private data class CatalogCache(
    val fetchedAt: Long = 0,
    val version: String? = null,
    val species: List<Species> = emptyList(),
    val overrides: Map<String, JsonObject> = emptyMap(),
    val retired: List<Species> = emptyList(),
    val mine: List<String> = emptyList(),
)

/**
 * Knihovna druhů = vestavěná databáze (assets/species.json) + komunitní katalog ze serveru
 * (`GET species/catalog`): schválené opravy se aplikují na vestavěné druhy, komunitní druhy se přidají na konec.
 * Katalog se drží v souboru, takže appka funguje i offline. Synchronní přístupy (`all`, `get`, `search`, `groups`)
 * vždy čtou aktuální snímek, obrazovky můžou poslouchat [state].
 */
class SpeciesRepository(context: Context) {
    private val app = context.applicationContext
    private val cacheFile get() = File(app.filesDir, CACHE_FILE)
    private val mutex = Mutex()
    @Volatile private var cache = CatalogCache()
    @Volatile private var localList: List<Species> = emptyList()
    @Volatile private var lastAttempt = 0L

    private val builtin: List<Species> by lazy {
        val text = app.assets.open("species.json").bufferedReader(Charsets.UTF_8).use { it.readText() }
        json.decodeFromString<List<Species>>(text)
    }
    private val builtinIds: Set<String> by lazy { builtin.map { it.id }.toSet() }

    private val _state: MutableStateFlow<SpeciesData> by lazy {
        cache = readCache()
        localList = readLocals()
        MutableStateFlow(build(cache))
    }

    /** Aktuální knihovna – po obnovení katalogu nebo vlastní změně přijde nový snímek. */
    val state: StateFlow<SpeciesData> get() = _state

    val all: List<Species> get() = _state.value.all
    val groups: List<String> get() = _state.value.groups
    operator fun get(id: String): Species? = _state.value[id]
    fun search(query: String): List<Species> = _state.value.search(query)

    /** Je to vestavěný druh (ne komunitní)? */
    fun isBuiltin(id: String): Boolean = id in builtinIds

    /** Je to můj vlastní (lokální) druh? */
    fun isLocal(id: String): Boolean { _state.value; return localList.any { it.id == id } }

    /** Vlastní druhy uložené v telefonu. */
    val locals: List<Species> get() { _state.value; return localList }

    /** Nové unikátní id vlastního druhu: „my-nazev-ab12“. */
    fun newLocalId(name: String): String {
        val base = "my-" + slug(name).take(40).trimEnd('-').ifBlank { "druh" } + "-"
        val chars = "abcdefghijklmnopqrstuvwxyz0123456789"
        val taken = all.map { it.id }.toSet() + localList.map { it.id }
        while (true) {
            val id = base + (1..4).map { chars.random() }.joinToString("")
            if (id !in taken) return id
        }
    }

    /** Uloží (nový / upravený) vlastní druh. */
    suspend fun saveLocal(s: Species) = withContext(Dispatchers.IO) {
        ensureLoaded()
        mutex.withLock {
            val v = s.copy(local = true, community = false, status = "", sources = "", rating = null, ratings = 0)
            if (v.id in builtinIds || cache.species.any { it.id == v.id }) return@withLock
            localList = if (localList.any { it.id == v.id }) localList.map { if (it.id == v.id) v else it } else localList + v
            writeLocals(localList)
            _state.value = build(cache)
        }
    }

    /** Smaže vlastní druh (kontrola, jestli není v akváriu, je na volajícím). */
    suspend fun deleteLocal(id: String) = withContext(Dispatchers.IO) {
        ensureLoaded()
        mutex.withLock {
            if (localList.none { it.id == id }) return@withLock
            localList = localList.filter { it.id != id }
            writeLocals(localList)
            _state.value = build(cache)
        }
    }

    /** Přijme vlastní druhy od rodiny (sdílené akvárko); vestavěné a komunitní id přeskočí. */
    suspend fun importLocal(list: List<Species>) = withContext(Dispatchers.IO) {
        ensureLoaded()
        if (list.isEmpty()) return@withContext
        mutex.withLock {
            var cur = localList
            for (s in list) {
                if (s.id in builtinIds || cache.species.any { it.id == s.id }) continue
                val v = s.copy(local = true, community = false, status = "", sources = "", rating = null, ratings = 0)
                cur = if (cur.any { it.id == v.id }) cur.map { if (it.id == v.id) v else it } else cur + v
            }
            if (cur == localList) return@withLock
            localList = cur
            writeLocals(localList)
            _state.value = build(cache)
        }
    }

    /** Přidal jsem tenhle druh já? */
    fun isMine(id: String): Boolean = id in _state.value.mine

    /** Stáhne katalog, pokud je starší než [maxAgeMs]. Neúspěch nevadí – zůstane poslední uložený. */
    suspend fun refreshIfStale(maxAgeMs: Long = 6 * 60 * 60 * 1000L): Boolean {
        val now = System.currentTimeMillis()
        if (now - _state.value.fetchedAt < maxAgeMs) return false
        if (now - lastAttempt < 2 * 60 * 1000L) return false // offline: nezkoušet při každém otevření
        return refresh()
    }

    /** Stáhne katalog hned (po vlastních změnách). Vrací true, když se podařilo. */
    suspend fun refresh(): Boolean = withContext(Dispatchers.IO) {
        ensureLoaded() // načíst uložený katalog, ať se nepřepíše prázdným
        lastAttempt = System.currentTimeMillis()
        val catalog = try {
            AppGraph.api.speciesCatalog()
        } catch (e: Exception) {
            Log.w(TAG, "catalog refresh failed: ${e.message}")
            return@withContext false
        }
        // ids akvárií mimo zámek (Room) – kvůli tomu, které skryté druhy si nechat
        val used = runCatching { AppGraph.dao.observeAllStock().first().map { it.speciesId }.toSet() }.getOrNull()
        mutex.withLock {
            val prev = cache
            val fresh = catalog.species.mapNotNull { parseSpecies(it) }
                .filter { it.id !in builtinIds }
                .distinctBy { it.id }
                .map { it.copy(community = true, status = it.status.ifBlank { "community" }) }
            val freshIds = fresh.map { it.id }.toSet()
            val mineFromServer = catalog.species.mapNotNull { o ->
                val id = (o["id"] as? JsonPrimitive)?.contentOrNull
                if (id != null && o["mine"]?.looseBool() == true) id else null
            }
            // druhy, které z katalogu zmizely (skryté / smazané): poslední kopii si necháme, pokud je mám v akváriu
            val retired = (prev.species + prev.retired)
                .filter { it.id !in freshIds && it.id !in builtinIds }
                .distinctBy { it.id }
                .filter { used == null || it.id in used }
            val overrides = catalog.overrides.filterKeys { it in builtinIds }
            cache = CatalogCache(
                fetchedAt = System.currentTimeMillis(),
                version = catalog.version,
                species = fresh,
                overrides = overrides,
                retired = retired,
                mine = (prev.mine + mineFromServer).distinct(),
            )
            writeCache(cache)
            _state.value = build(cache)
        }
        true
    }

    /**
     * Okamžitě uloží druh vrácený serverem (nový / upravený komunitní druh, nebo adminem opravený vestavěný)
     * – ještě před dalším stažením katalogu, takže změna je vidět i bez připojení.
     */
    suspend fun putLocal(species: Species, mine: Boolean = false) = withContext(Dispatchers.IO) {
        ensureLoaded()
        if (species.id in builtinIds) {
            mutex.withLock {
                val o = jsonAll.encodeToJsonElement(Species.serializer(), species).jsonObject
                    .filterKeys { it !in setOf("id", "community", "status", "rating", "ratings", "sources") }
                cache = cache.copy(overrides = cache.overrides + (species.id to JsonObject(o)))
                writeCache(cache)
                _state.value = build(cache)
            }
            return@withContext
        }
        mutex.withLock {
            val s = species.copy(community = true, status = species.status.ifBlank { "community" })
            val list = cache.species.filter { it.id != s.id } + s
            cache = cache.copy(
                species = list,
                retired = cache.retired.filter { it.id != s.id },
                mine = if (mine) (cache.mine + s.id).distinct() else cache.mine,
            )
            writeCache(cache)
            _state.value = build(cache)
        }
    }

    /** Po hodnocení hvězdičkami: nový průměr a počet hned i v seznamu. */
    suspend fun updateRating(id: String, rating: Double?, ratings: Int) = withContext(Dispatchers.IO) {
        ensureLoaded()
        mutex.withLock {
            if (cache.species.none { it.id == id }) return@withLock
            cache = cache.copy(species = cache.species.map { if (it.id == id) it.copy(rating = rating, ratings = ratings) else it })
            writeCache(cache)
            _state.value = build(cache)
        }
    }

    /** Admin druh skryl / smazal: zmizí ze seznamu hned (kopie zůstane jen pro akvária). */
    suspend fun removeLocal(id: String) = withContext(Dispatchers.IO) {
        ensureLoaded()
        mutex.withLock {
            val s = cache.species.firstOrNull { it.id == id } ?: return@withLock
            cache = cache.copy(species = cache.species.filter { it.id != id }, retired = cache.retired.filter { it.id != id } + s)
            writeCache(cache)
            _state.value = build(cache)
        }
    }

    // ------------------------------------------------------------------ interní

    private fun ensureLoaded(): SpeciesData = _state.value

    private fun build(c: CatalogCache): SpeciesData {
        val base = builtin.map { b -> c.overrides[b.id]?.let { applyOverride(b, it) } ?: b }
        val community = c.species.filter { it.id !in builtinIds }.distinctBy { it.id }
        val communityIds = community.map { it.id }.toSet()
        val mineLocal = localList.filter { it.id !in builtinIds && it.id !in communityIds }
            .distinctBy { it.id }
            .map { it.copy(local = true, community = false) }
        val all = base + community + mineLocal
        val ids = all.map { it.id }.toSet()
        val retired = c.retired.filter { it.id !in ids }.associateBy { it.id }
        return SpeciesData(all, retired, c.fetchedAt, c.mine.toSet())
    }

    private fun applyOverride(b: Species, o: JsonObject): Species = runCatching {
        val merged = JsonObject(json.encodeToJsonElement(Species.serializer(), b).jsonObject + normalizeSpeciesJson(o).filterKeys { it != "id" })
        json.decodeFromJsonElement(Species.serializer(), merged).copy(id = b.id, community = false)
    }.getOrElse { b }

    private fun readCache(): CatalogCache = runCatching {
        val f = cacheFile
        if (!f.exists()) CatalogCache() else json.decodeFromString<CatalogCache>(f.readText(Charsets.UTF_8))
    }.getOrElse {
        Log.w(TAG, "catalog cache unreadable: ${it.message}")
        CatalogCache()
    }

    private val localFile get() = File(app.filesDir, LOCAL_FILE)

    private fun readLocals(): List<Species> = runCatching {
        val f = localFile
        if (!f.exists()) emptyList() else json.decodeFromString<List<Species>>(f.readText(Charsets.UTF_8))
    }.getOrElse {
        Log.w(TAG, "local species unreadable: ${it.message}")
        emptyList()
    }

    private fun writeLocals(list: List<Species>) {
        runCatching {
            val tmp = File(app.filesDir, "$LOCAL_FILE.tmp")
            tmp.writeText(json.encodeToString(kotlinx.serialization.builtins.ListSerializer(Species.serializer()), list), Charsets.UTF_8)
            if (!tmp.renameTo(localFile)) {
                localFile.delete()
                tmp.renameTo(localFile)
            }
        }.onFailure { Log.w(TAG, "local species write failed: ${it.message}") }
    }

    private fun writeCache(c: CatalogCache) {
        runCatching {
            val tmp = File(app.filesDir, "$CACHE_FILE.tmp")
            tmp.writeText(json.encodeToString(CatalogCache.serializer(), c), Charsets.UTF_8)
            if (!tmp.renameTo(cacheFile)) {
                cacheFile.delete()
                tmp.renameTo(cacheFile)
            }
        }.onFailure { Log.w(TAG, "catalog cache write failed: ${it.message}") }
    }

    companion object {
        private const val TAG = "SpeciesRepository"
        private const val CACHE_FILE = "species_catalog.json"
        private const val LOCAL_FILE = "species_local.json"

        /** Tolerantní JSON pro druhy (čísla v uvozovkách, null místo výchozí hodnoty…). */
        internal val json = Json {
            ignoreUnknownKeys = true
            isLenient = true
            coerceInputValues = true
            explicitNulls = false
        }

        /** I s výchozími hodnotami (oprava „nip: false“ musí přepsat vestavěné „true“). */
        private val jsonAll = Json(json) { encodeDefaults = true }

        private val BOOL_FIELDS = setOf("nip", "longFins", "snails", "males", "community", "local", "mine")
        private val NUM_FIELDS = setOf("tMin", "tMax", "phMin", "phMax", "size", "pred", "rating")
        private val INT_FIELDS = setOf("vol", "school", "shrimp", "feed", "feedJ", "feedJMax", "feedA", "feedAMax", "ratings")
        private val STR_FIELDS = setOf("id", "latin", "cz", "en", "group", "kind", "temper", "water", "layer", "diet", "dietEn", "note", "noteEn", "status", "sources", "feedJPer", "feedAPer", "feedJNote", "feedJNoteEn", "feedANote", "feedANoteEn")

        /** Srovná typy polí druhu ze serveru (0/1 místo bool, čísla jako text, aka jako text…). */
        fun normalizeSpeciesJson(o: JsonObject): JsonObject = buildJsonObject {
            for ((k, v) in o) {
                if (v is JsonNull) continue
                when (k) {
                    in BOOL_FIELDS -> put(k, JsonPrimitive(v.looseBool()))
                    in NUM_FIELDS -> v.looseDouble()?.let { put(k, JsonPrimitive(it)) }
                    in INT_FIELDS -> v.looseDouble()?.let { put(k, JsonPrimitive(it.roundToInt())) }
                    in STR_FIELDS -> put(k, JsonPrimitive((v as? JsonPrimitive)?.contentOrNull ?: v.toString()))
                    "aka" -> put(k, JsonArray(akaList(v).map { JsonPrimitive(it) }))
                    else -> put(k, v)
                }
            }
        }

        /** Druh z JSON ze serveru; nesmyslná data → null (nikdy výjimka). */
        fun parseSpecies(el: JsonElement?): Species? {
            val o = el as? JsonObject ?: return null
            return runCatching { json.decodeFromJsonElement(Species.serializer(), normalizeSpeciesJson(o)) }
                .getOrNull()
                ?.takeIf { it.id.isNotBlank() && it.cz.isNotBlank() }
        }

        private fun akaList(v: JsonElement): List<String> = when (v) {
            is JsonArray -> v.mapNotNull { (it as? JsonPrimitive)?.contentOrNull?.trim() }
            is JsonPrimitive -> v.contentOrNull?.split(',')?.map { it.trim() } ?: emptyList()
            else -> emptyList()
        }.filter { it.isNotEmpty() }

        fun normalize(s: String): String =
            Normalizer.normalize(s.lowercase(), Normalizer.Form.NFD)
                .replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")

        /** id druhu z latinského názvu – stejně jako server (ascii, malá písmena, ostatní znaky → „-“, max 64). */
        fun slug(latin: String): String =
            normalize(latin.trim())
                .replace(Regex("[^a-z0-9]+"), "-")
                .trim('-')
                .take(64)
                .trimEnd('-')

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

/** true / 1 / "1" / "true" / "yes" → true. */
internal fun JsonElement.looseBool(): Boolean {
    val p = this as? JsonPrimitive ?: return false
    p.booleanOrNull?.let { return it }
    p.doubleOrNull?.let { return it != 0.0 }
    return p.contentOrNull?.trim()?.lowercase() in setOf("true", "yes", "on")
}

/** Číslo i z textu („7,5“). */
internal fun JsonElement.looseDouble(): Double? {
    val p = this as? JsonPrimitive ?: return null
    p.doubleOrNull?.let { return it }
    p.booleanOrNull?.let { return if (it) 1.0 else 0.0 }
    return p.contentOrNull?.trim()?.replace(',', '.')?.toDoubleOrNull()
}
