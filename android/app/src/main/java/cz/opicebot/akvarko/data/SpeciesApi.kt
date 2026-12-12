package cz.opicebot.akvarko.data

import android.os.Build
import cz.opicebot.akvarko.AppGraph
import cz.opicebot.akvarko.BuildConfig
import cz.opicebot.akvarko.i18n.AppLang
import cz.opicebot.akvarko.i18n.tr
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.JsonDecoder
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.put
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/*
 * Komunitní knihovna ryb – API (viz CONTRACT.md, „Komunitní knihovna ryb“).
 * Čtení je veřejné, zápis jen pro ověřený účet (jinak 403 verify_required).
 */

/** Bool i z 0/1/"1" (PHP občas pošle číslo). */
object LooseBoolSerializer : KSerializer<Boolean> {
    override val descriptor: SerialDescriptor = PrimitiveSerialDescriptor("akv.LooseBool", PrimitiveKind.BOOLEAN)
    override fun deserialize(decoder: Decoder): Boolean =
        (decoder as? JsonDecoder)?.decodeJsonElement()?.looseBool() ?: decoder.decodeBoolean()
    override fun serialize(encoder: Encoder, value: Boolean) = encoder.encodeBoolean(value)
}

/** Katalog ze serveru: komunitní druhy (syrová data – parsuje SpeciesRepository) + opravy vestavěných druhů. */
class SpeciesCatalog(
    val version: String?,
    val species: List<JsonObject>,
    val overrides: Map<String, JsonObject>,
)

@Serializable
data class SpeciesNote(
    val id: Long,
    val author: String = "",
    val body: String = "",
    val lang: String = "cs",
    @SerialName("created_at") val createdAt: String? = null,
    @Serializable(with = LooseBoolSerializer::class) val mine: Boolean = false,
    @Serializable(with = LooseBoolSerializer::class) val hidden: Boolean = false,
)

/** Návrh opravy: `fields` = navržené hodnoty, `current` = hodnoty v době návrhu. */
@Serializable
data class SpeciesChange(
    val id: Long,
    val author: String = "",
    val fields: JsonElement? = null,
    val current: JsonElement? = null,
    val reason: String = "",
    val sources: String? = null,
    val lang: String = "cs",
    val status: String = "open",
    @SerialName("admin_note") val adminNote: String? = null,
    @SerialName("created_at") val createdAt: String? = null,
    @Serializable(with = LooseBoolSerializer::class) val mine: Boolean = false,
    // ve frontě admina: ke kterému druhu návrh patří (server může poslat různé tvary)
    @SerialName("species_id") val speciesIdRaw: String? = null,
    val species: JsonElement? = null,
    @SerialName("species_name") val speciesNameRaw: String? = null,
    @SerialName("species_cz") val speciesCz: String? = null,
    @SerialName("species_en") val speciesEn: String? = null,
) {
    /** pole → navržená hodnota (PHP pošle prázdné pole jako []). */
    val proposed: Map<String, JsonElement> get() = (fields as? JsonObject) ?: emptyMap()
    val before: Map<String, JsonElement> get() = (current as? JsonObject) ?: emptyMap()

    val speciesId: String
        get() = speciesIdRaw?.takeIf { it.isNotBlank() }
            ?: (species as? JsonPrimitive)?.contentOrNull
            ?: ((species as? JsonObject)?.get("id") as? JsonPrimitive)?.contentOrNull
            ?: ""

    /** Název druhu pro frontu – ze serveru, jinak z místní knihovny, jinak id. */
    val speciesName: String
        get() {
            val obj = species as? JsonObject
            val cz = speciesCz ?: (obj?.get("cz") as? JsonPrimitive)?.contentOrNull
            val en = speciesEn ?: (obj?.get("en") as? JsonPrimitive)?.contentOrNull
            val byLang = if (AppLang.isEn && !en.isNullOrBlank()) en else cz
            return byLang?.takeIf { it.isNotBlank() }
                ?: speciesNameRaw?.takeIf { it.isNotBlank() }
                ?: AppGraph.species[speciesId]?.name
                ?: speciesId
        }
}

@Serializable
data class SpeciesSocial(
    val notes: List<SpeciesNote> = emptyList(),
    val changes: List<SpeciesChange> = emptyList(),
    val rating: Double? = null,
    val ratings: Int = 0,
    @SerialName("my_rating") val myRating: Int = 0,
    val sources: String? = null,
    @SerialName("can_edit") @Serializable(with = LooseBoolSerializer::class) val canEdit: Boolean = false,
    @Serializable(with = LooseBoolSerializer::class) val community: Boolean = false,
    val status: String? = null,
    /** pokud server pošle, je to můj druh (nesmím ho hodnotit) */
    @Serializable(with = LooseBoolSerializer::class) val mine: Boolean = false,
)

@Serializable
data class SpeciesRateResult(
    val rating: Double? = null,
    val ratings: Int = 0,
    @SerialName("my_rating") val myRating: Int = 0,
)

/** Nový komunitní druh ve frontě admina (+ kdo ho přidal). */
class QueuedSpecies(val species: Species, val author: String, val createdAt: String?, val raw: JsonObject)

class SpeciesQueue(val newSpecies: List<QueuedSpecies>, val changes: List<SpeciesChange>) {
    val total get() = newSpecies.size + changes.size
}

@Serializable
private data class NoteResponse(val note: SpeciesNote)

@Serializable
private data class ChangeResponse(val change: SpeciesChange)

/**
 * Chyba zápisu druhu včetně chyb jednotlivých polí (`species_invalid` → `fields`) a id existujícího druhu (`species_exists`).
 * `cause` je běžná [ApiException], takže `friendly()` i kontrola `error` fungují stejně.
 */
class SpeciesApiException(
    val code: Int,
    val error: String,
    message: String,
    val fields: Map<String, String> = emptyMap(),
    val existingId: String? = null,
) : IOException(message, ApiException(code, error, message))

/** Kód chyby ze serveru (verify_required, species_exists…) nebo null. */
fun Throwable.apiError(): String? = when (this) {
    is ApiException -> error
    is SpeciesApiException -> error
    else -> null
}

private val sj get() = SpeciesRepository.json

private fun enc(s: String): String = URLEncoder.encode(s, "UTF-8").replace("+", "%20")

private fun JsonElement?.str(): String? = (this as? JsonPrimitive)?.contentOrNull

// ------------------------------------------------------------------ čtení

suspend fun Api.speciesCatalog(): SpeciesCatalog {
    val o = sj.parseToJsonElement(request("GET", "species/catalog", auth = true)).jsonObject
    val species = (o["species"] as? kotlinx.serialization.json.JsonArray)?.mapNotNull { it as? JsonObject } ?: emptyList()
    val overrides = (o["overrides"] as? JsonObject)
        ?.mapNotNull { (k, v) -> (v as? JsonObject)?.let { k to it } }
        ?.toMap() ?: emptyMap()
    return SpeciesCatalog(o["version"].str(), species, overrides)
}

/** Poznámky, návrhy oprav, hodnocení. [langs] = `AppSettings.contentLangs` (cs | en | cs,en). */
suspend fun Api.speciesSocial(id: String, langs: String): SpeciesSocial {
    runCatching { ensureRegistered() } // kvůli „moje“ (poznámky, hodnocení); čtení jde i bez účtu
    return sj.decodeFromString(request("GET", "species/${enc(id)}/social?langs=${enc(langs)}"))
}

// ------------------------------------------------------------------ zápis (ověřený účet)

/** Nový komunitní druh – hned veřejný se štítkem „Komunitní“. */
suspend fun Api.createSpecies(fields: JsonObject): Species {
    ensureRegistered()
    return parseSpeciesResponse(requestDetailed("POST", "species", fields))
}

/** Úprava: autor u svého komunitního druhu, admin u čehokoli (u vestavěného vznikne oprava = override). */
suspend fun Api.editSpecies(id: String, fields: JsonObject): Species {
    ensureRegistered()
    return parseSpeciesResponse(requestDetailed("POST", "species/${enc(id)}/edit", fields))
}

/** Hodnocení věrohodnosti údajů 1–5 hvězdiček, 0 = zrušit. */
suspend fun Api.rateSpecies(id: String, rating: Int): SpeciesRateResult {
    ensureRegistered()
    return sj.decodeFromString(request("POST", "species/${enc(id)}/rate", buildJsonObject { put("rating", rating) }))
}

suspend fun Api.addSpeciesNote(id: String, body: String, lang: String): SpeciesNote {
    ensureRegistered()
    val b = buildJsonObject { put("body", body); put("lang", lang) }
    return sj.decodeFromString<NoteResponse>(request("POST", "species/${enc(id)}/notes", b)).note
}

suspend fun Api.deleteSpeciesNote(noteId: Long) {
    request("POST", "species/notes/$noteId/delete", JsonObject(emptyMap()))
}

/** Návrh opravy: jen změněná pole + důvod (5–600) + volitelně zdroje (0–500). */
suspend fun Api.proposeSpeciesChange(id: String, fields: JsonObject, reason: String, sources: String, lang: String): SpeciesChange {
    ensureRegistered()
    val b = buildJsonObject {
        put("fields", fields)
        put("reason", reason)
        if (sources.isNotBlank()) put("sources", sources)
        put("lang", lang)
    }
    return sj.decodeFromString<ChangeResponse>(requestDetailed("POST", "species/${enc(id)}/changes", b)).change
}

// ------------------------------------------------------------------ admin (admin = běžný účet s is_admin)

suspend fun Api.adminSpeciesQueue(): SpeciesQueue {
    val o = sj.parseToJsonElement(request("GET", "admin/species/queue")).jsonObject
    val news = (o["new_species"] as? kotlinx.serialization.json.JsonArray)?.mapNotNull { el ->
        val obj = el as? JsonObject ?: return@mapNotNull null
        val s = SpeciesRepository.parseSpecies(obj) ?: return@mapNotNull null
        QueuedSpecies(s.copy(community = true), obj["author"].str() ?: "", obj["created_at"].str(), obj)
    } ?: emptyList()
    val changes = (o["changes"] as? kotlinx.serialization.json.JsonArray)?.mapNotNull { el ->
        runCatching { sj.decodeFromJsonElement(SpeciesChange.serializer(), el) }.getOrNull()
    } ?: emptyList()
    return SpeciesQueue(news, changes)
}

/** action: approve | hide | unhide | delete */
suspend fun Api.adminSpeciesAction(id: String, action: String, note: String? = null) {
    val b = buildJsonObject { put("action", action); if (!note.isNullOrBlank()) put("note", note) }
    request("POST", "admin/species/${enc(id)}", b)
}

/** action: accept | reject; [fields] = případně upravené hodnoty při přijetí. */
suspend fun Api.adminSpeciesChange(changeId: Long, action: String, note: String? = null, fields: JsonObject? = null) {
    val b = buildJsonObject {
        put("action", action)
        if (!note.isNullOrBlank()) put("note", note)
        if (fields != null) put("fields", fields)
    }
    request("POST", "admin/species/changes/$changeId", b)
}

suspend fun Api.adminHideSpeciesNote(noteId: Long, hidden: Boolean) {
    request("POST", "admin/species/notes/$noteId", buildJsonObject { put("hidden", hidden) })
}

// ------------------------------------------------------------------ interní

private fun parseSpeciesResponse(text: String): Species {
    val o = sj.parseToJsonElement(text).jsonObject
    return SpeciesRepository.parseSpecies(o["species"])
        ?: throw IOException(tr("Server vrátil neplatný druh.", "The server returned an invalid species."))
}

/**
 * Stejné volání jako [Api.request], jen při chybě přečte i `fields` a `id` z odpovědi
 * (ApiException je nenese) – kvůli chybám přímo u polí formuláře.
 */
private suspend fun Api.requestDetailed(method: String, path: String, body: JsonObject): String = withContext(Dispatchers.IO) {
    val token = AppGraph.settings.get().userToken
    val conn = (URL(BuildConfig.API_BASE + path).openConnection() as HttpURLConnection).apply {
        requestMethod = method
        connectTimeout = 15_000
        readTimeout = 20_000
        doOutput = true
        setRequestProperty("Accept", "application/json")
        setRequestProperty("Content-Type", "application/json; charset=utf-8")
        setRequestProperty("X-Akv-Lang", AppLang.code)
        setRequestProperty("User-Agent", "Akvarko/${BuildConfig.VERSION_NAME} (Android ${Build.VERSION.RELEASE})")
        if (token != null) setRequestProperty("Authorization", "Bearer $token")
    }
    try {
        conn.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
        val code = conn.responseCode
        val text = (if (code in 200..299) conn.inputStream else conn.errorStream)
            ?.bufferedReader(Charsets.UTF_8)?.use { it.readText() } ?: ""
        if (code !in 200..299) {
            val o = runCatching { json.parseToJsonElement(text).jsonObject }.getOrNull()
            val fields = (o?.get("fields") as? JsonObject)
                ?.mapNotNull { (k, v) -> v.str()?.let { k to it } }
                ?.toMap() ?: emptyMap()
            throw SpeciesApiException(
                code,
                o?.get("error").str() ?: "http_$code",
                o?.get("message").str()?.ifBlank { null } ?: tr("Chyba serveru ($code)", "Server error ($code)"),
                fields,
                o?.get("id").str(),
            )
        }
        text
    } finally {
        conn.disconnect()
    }
}
