package cz.opicebot.akvarko.data

import kotlinx.serialization.Serializable

/*
 * Komunitní mapa soužití: `GET community/map` (veřejné, bez účtu).
 * Počty pod prahem [CommMap.k] server neposílá (null), takže nejde poznat konkrétního chovatele.
 */

@Serializable
data class CommEdge(
    val a: String,
    val b: String,
    val users: Int? = null,
    val good: Int = 0,
    val mixed: Int = 0,
    val bad: Int = 0,
) {
    val rated get() = good + mixed + bad
}

@Serializable
data class CommTotals(val keepers: Int? = null, val tanks: Int? = null, val ratings: Int? = null)

@Serializable
data class CommMap(
    val k: Int = 3,
    val totals: CommTotals = CommTotals(),
    val keepers: Map<String, Int> = emptyMap(),
    val edges: List<CommEdge> = emptyList(),
    val tempers: Map<String, TemperVotes> = emptyMap(),
) {
    private val byPair: Map<String, CommEdge> by lazy { edges.associateBy { pairKey(it.a, it.b) } }
    fun edge(a: String, b: String): CommEdge? = byPair[pairKey(a, b)]

    companion object {
        fun pairKey(a: String, b: String) = if (a < b) "$a|$b" else "$b|$a"
    }
}

/** Mapa komunity se drží v paměti po dobu běhu appky; offline mapa funguje jen z pravidel. */
object CommunityMapCache {
    @Volatile var data: CommMap? = null
}

/** Stáhne komunitní mapu (výsledek si pamatuje do konce relace; [force] ho obnoví). */
suspend fun Api.communityMap(force: Boolean = false): CommMap {
    if (!force) CommunityMapCache.data?.let { return it }
    val text = request("GET", "community/map", auth = false)
    return json.decodeFromString<CommMap>(text).also { CommunityMapCache.data = it }
}
