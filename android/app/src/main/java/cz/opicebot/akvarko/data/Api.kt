package cz.opicebot.akvarko.data

import android.os.Build
import cz.opicebot.akvarko.BuildConfig
import cz.opicebot.akvarko.i18n.AppLang
import cz.opicebot.akvarko.i18n.tr
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.add
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

class ApiException(val code: Int, val error: String, message: String, val ideaId: Long? = null) : IOException(message)

@Serializable
data class ApiUser(
    val id: Long,
    val name: String,
    val source: String = "app",
    @SerialName("share_stats") val shareStats: Boolean = false,
    @SerialName("web_sync") val webSync: Boolean = false,
)

@Serializable
data class ApiMessage(
    val id: Long,
    @SerialName("user_id") val userId: Long,
    val sender: String,
    val kind: String? = null,
    val body: String,
    @SerialName("created_at") val createdAt: String,
    @SerialName("read_at") val readAt: String? = null,
    @SerialName("user_name") val userName: String? = null,
)

@Serializable
data class ApiThread(
    @SerialName("user_id") val userId: Long,
    val name: String,
    val source: String,
    @SerialName("contact_name") val contactName: String? = null,
    @SerialName("contact_email") val contactEmail: String? = null,
    val device: String? = null,
    @SerialName("app_version") val appVersion: String? = null,
    val banned: Boolean = false,
    @SerialName("last_id") val lastId: Long,
    @SerialName("last_body") val lastBody: String,
    @SerialName("last_sender") val lastSender: String,
    @SerialName("last_at") val lastAt: String,
    val unread: Int,
)

@Serializable
data class VersionInfo(
    val versionCode: Int = 0,
    val versionName: String = "",
    val apk: String = "",
    val date: String = "",
    val sizeMb: Double = 0.0,
    val changelog: List<String> = emptyList(),
    val changelogEn: List<String> = emptyList(),
) {
    /** Novinky v jazyce appky (anglické, pokud je server má). */
    val notes: List<String> get() = if (AppLang.isEn && changelogEn.isNotEmpty()) changelogEn else changelog
}

@Serializable
data class RegisterResponse(val token: String, val user: ApiUser)

@Serializable
data class MeResponse(val user: ApiUser)

@Serializable
data class MessagesResponse(val messages: List<ApiMessage> = emptyList())

@Serializable
data class MessageResponse(val message: ApiMessage)

@Serializable
data class PollUser(
    val messages: List<ApiMessage> = emptyList(),
    @SerialName("idea_comments") val ideaComments: List<IdeaComment> = emptyList(),
    @SerialName("idea_comments_max") val ideaCommentsMax: Long = 0,
)

@Serializable
data class PollAdmin(
    val messages: List<ApiMessage> = emptyList(),
    val unread: Int = 0,
    val ideas: List<Idea> = emptyList(),
    @SerialName("ideas_max") val ideasMax: Long = 0,
)

// ---------------------------------------------------------------- fórum nápadů

@Serializable
data class Idea(
    val id: Long,
    val title: String,
    val body: String = "",
    val status: String = "new",
    @SerialName("admin_note") val adminNote: String? = null,
    val votes: Int = 0,
    val comments: Int = 0,
    val author: String = "",
    val mine: Boolean = false,
    val voted: Boolean = false,
    val hidden: Boolean = false,
    @SerialName("created_at") val createdAt: String? = null,
    @SerialName("last_activity_at") val lastActivityAt: String? = null,
)

@Serializable
data class IdeaComment(
    val id: Long,
    @SerialName("idea_id") val ideaId: Long,
    val body: String,
    val author: String = "",
    @SerialName("is_admin") val isAdmin: Boolean = false,
    @SerialName("is_system") val isSystem: Boolean = false,
    val mine: Boolean = false,
    val hidden: Boolean = false,
    @SerialName("created_at") val createdAt: String? = null,
    @SerialName("idea_title") val ideaTitle: String? = null,
)

@Serializable
data class IdeasResponse(val ideas: List<Idea> = emptyList())

@Serializable
data class IdeaDetail(val idea: Idea, val comments: List<IdeaComment> = emptyList())

@Serializable
data class VoteResponse(val votes: Int = 0, val voted: Boolean = false)

@Serializable
data class PollResponse(val user: PollUser? = null, val admin: PollAdmin? = null, val version: VersionInfo? = null)

@Serializable
data class AdminLoginResponse(@SerialName("admin_token") val adminToken: String)

@Serializable
data class ThreadsResponse(val threads: List<ApiThread> = emptyList())

@Serializable
data class ThreadUser(
    val id: Long,
    val name: String,
    val source: String,
    @SerialName("contact_email") val contactEmail: String? = null,
    val device: String? = null,
    val android: String? = null,
    @SerialName("app_version") val appVersion: String? = null,
)

@Serializable
data class ThreadResponse(val user: ThreadUser, val messages: List<ApiMessage> = emptyList())

// ---------------------------------------------------------------- komunitní mapa

/** Dvojice druhů: kolik lidí je chová spolu (null = méně než 3) a jejich zkušenosti. */
@Serializable
data class PairExp(
    val id: String = "",
    val a: String = "",
    val b: String = "",
    val users: Int? = null,
    val good: Int = 0,
    val mixed: Int = 0,
    val bad: Int = 0,
) {
    val rated get() = good + mixed + bad
}

@Serializable
data class TemperVotes(val calm: Int = 0, val semi: Int = 0, val aggressive: Int = 0) {
    val total get() = calm + semi + aggressive
}

@Serializable
data class MyCommunity(val temper: String? = null, val ratings: Map<String, Int> = emptyMap())

@Serializable
data class CommunitySpecies(
    val species: String = "",
    val keepers: Int? = null,
    val partners: List<PairExp> = emptyList(),
    val temper: TemperVotes = TemperVotes(),
    val mine: MyCommunity = MyCommunity(),
)

@Serializable
data class Addition(val id: String, val users: Int)

@Serializable
data class CommunitySimilar(
    @SerialName("users_exact") val usersExact: Int? = null,
    @SerialName("users_similar") val usersSimilar: Int? = null,
    val additions: List<Addition> = emptyList(),
    val pairs: List<PairExp> = emptyList(),
    /** moje hodnocení dvojic v osádce: "a|b" → 1 / 0 / -1 */
    val mine: Map<String, Int> = emptyMap(),
)

/** Jedno akvárium pro synchronizaci (jen se souhlasem v Nastavení). */
data class SyncAquarium(
    val localId: Long,
    val name: String,
    val volumeL: Int,
    val waterType: String,
    val targetTemp: Double?,
    val level: String?,
    val streakDays: Int,
    val feeds30d: Int,
    val lastFedAt: String?,
    val stock: List<Pair<String, Int>>,
)

@Serializable
data class WebLoginInfo(val confirmed: Boolean = false, val browser: String? = null, val country: String? = null)

@Serializable
private data class WebLinkResponse(val url: String)

@Serializable
private data class ErrorResponse(val error: String = "", val message: String = "", @SerialName("idea_id") val ideaId: Long? = null)

/** Jednoduchý HTTP klient pro /akvarko/api/v1/. */
class Api(private val settings: SettingsStore) {
    val json = Json { ignoreUnknownKeys = true; explicitNulls = false }
    private val base = BuildConfig.API_BASE

    private suspend fun request(
        method: String,
        path: String,
        body: JsonObject? = null,
        auth: Boolean = true,
        admin: Boolean = false,
    ): String = withContext(Dispatchers.IO) {
        val s = settings.get()
        val conn = (URL(base + path).openConnection() as HttpURLConnection).apply {
            requestMethod = method
            connectTimeout = 15_000
            readTimeout = 20_000
            setRequestProperty("Accept", "application/json")
            setRequestProperty("X-Akv-Lang", AppLang.code)
            setRequestProperty("User-Agent", "Akvarko/${BuildConfig.VERSION_NAME} (Android ${Build.VERSION.RELEASE})")
            if (auth && s.userToken != null) setRequestProperty("Authorization", "Bearer ${s.userToken}")
            if (admin && s.adminToken != null) setRequestProperty("X-Admin-Token", s.adminToken)
            if (body != null) {
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
            }
        }
        try {
            if (body != null) conn.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
            val code = conn.responseCode
            val text = (if (code in 200..299) conn.inputStream else conn.errorStream)
                ?.bufferedReader(Charsets.UTF_8)?.use { it.readText() } ?: ""
            if (code !in 200..299) {
                val err = runCatching { json.decodeFromString<ErrorResponse>(text) }.getOrNull()
                throw ApiException(code, err?.error ?: "http_$code", err?.message?.ifBlank { null } ?: tr("Chyba serveru ($code)", "Server error ($code)"), err?.ideaId)
            }
            text
        } finally {
            conn.disconnect()
        }
    }

    /** Zajistí anonymní účet – při prvním spuštění ho vytvoří. */
    suspend fun ensureRegistered(): AppSettings {
        val s = settings.get()
        if (s.userToken != null) return s
        val body = buildJsonObject {
            put("device_model", "${Build.MANUFACTURER} ${Build.MODEL}")
            put("android_version", Build.VERSION.RELEASE)
            put("app_version", BuildConfig.VERSION_NAME)
        }
        val r = json.decodeFromString<RegisterResponse>(request("POST", "register", body, auth = false))
        settings.setUser(r.token, r.user.id, r.user.name)
        return settings.get()
    }

    suspend fun me(): ApiUser {
        ensureRegistered()
        return json.decodeFromString<MeResponse>(request("GET", "me?app_version=${BuildConfig.VERSION_NAME}")).user
    }

    suspend fun rename(name: String): ApiUser {
        ensureRegistered()
        val u = json.decodeFromString<MeResponse>(request("POST", "me", buildJsonObject { put("name", name) })).user
        settings.setUserName(u.name)
        return u
    }

    suspend fun deleteAccount() {
        if (settings.get().userToken == null) return
        request("POST", "me/delete", JsonObject(emptyMap()))
        settings.setUser(null, 0, null)
    }

    suspend fun myMessages(): List<ApiMessage> {
        ensureRegistered()
        return json.decodeFromString<MessagesResponse>(request("GET", "messages")).messages
    }

    suspend fun sendMessage(kind: String, body: String): ApiMessage {
        ensureRegistered()
        val b = buildJsonObject {
            put("kind", kind); put("body", body); put("app_version", BuildConfig.VERSION_NAME)
        }
        return json.decodeFromString<MessageResponse>(request("POST", "messages", b)).message
    }

    suspend fun markMyMessagesRead(upTo: Long) {
        request("POST", "messages/read", buildJsonObject { put("up_to", JsonPrimitive(upTo)) })
    }

    suspend fun poll(): PollResponse {
        val s = settings.get()
        val q = "poll?user_after=${s.lastUserMsgId}&admin_after=${s.lastAdminMsgId}" +
            (if (s.lastIdeaCommentId >= 0) "&ideas_after=${s.lastIdeaCommentId}" else "") +
            (if (s.lastAdminIdeaId >= 0) "&admin_ideas_after=${s.lastAdminIdeaId}" else "")
        return json.decodeFromString(request("GET", q, auth = s.userToken != null, admin = s.adminToken != null))
    }

    suspend fun version(): VersionInfo? =
        json.decodeFromString<PollResponse>(request("GET", "version", auth = false)).version

    // ------------------------------------------------------------- fórum nápadů
    /** sort: top | new | active, status: open | all | new | planned | progress | done | declined */
    suspend fun ideas(sort: String, status: String, q: String = ""): List<Idea> {
        runCatching { ensureRegistered() } // kvůli značce „už jsem lajkl“; seznam jde načíst i bez účtu
        val query = "ideas?sort=$sort&status=$status" +
            (if (q.isNotBlank()) "&q=" + java.net.URLEncoder.encode(q.trim(), "UTF-8") else "")
        return json.decodeFromString<IdeasResponse>(request("GET", query, admin = true)).ideas
    }

    suspend fun idea(id: Long): IdeaDetail {
        runCatching { ensureRegistered() }
        return json.decodeFromString(request("GET", "ideas/$id", admin = true))
    }

    suspend fun createIdea(title: String, body: String): IdeaDetail {
        ensureRegistered()
        return json.decodeFromString(request("POST", "ideas", buildJsonObject { put("title", title); put("body", body) }))
    }

    suspend fun voteIdea(id: Long, on: Boolean): VoteResponse {
        ensureRegistered()
        return json.decodeFromString(request("POST", "ideas/$id/vote", buildJsonObject { put("on", on) }))
    }

    /** Admin (přihlášený v appce) komentuje jako „Admin“. */
    suspend fun commentIdea(id: Long, body: String): IdeaDetail {
        ensureRegistered()
        return json.decodeFromString(request("POST", "ideas/$id/comments", buildJsonObject { put("body", body) }, admin = true))
    }

    suspend fun deleteIdea(id: Long) {
        request("POST", "ideas/$id/delete", JsonObject(emptyMap()), admin = true)
    }

    suspend fun deleteComment(id: Long): IdeaDetail =
        json.decodeFromString(request("POST", "comments/$id/delete", JsonObject(emptyMap()), admin = true))

    suspend fun adminUpdateIdea(id: Long, status: String? = null, note: String? = null, hidden: Boolean? = null): IdeaDetail {
        val b = buildJsonObject {
            status?.let { put("status", it) }
            note?.let { put("admin_note", it) }
            hidden?.let { put("hidden", it) }
        }
        return json.decodeFromString(request("POST", "admin/ideas/$id", b, admin = true))
    }

    suspend fun adminHideComment(id: Long, hidden: Boolean): IdeaDetail =
        json.decodeFromString(request("POST", "admin/comments/$id", buildJsonObject { put("hidden", hidden) }, admin = true))

    // ------------------------------------------------------------- komunitní mapa
    suspend fun communitySpecies(id: String): CommunitySpecies {
        runCatching { ensureRegistered() } // kvůli „moje hodnocení“; data jdou načíst i bez účtu
        return json.decodeFromString(request("GET", "community/species/$id"))
    }

    suspend fun communitySimilar(speciesIds: List<String>): CommunitySimilar {
        runCatching { ensureRegistered() } // vlastní akvária se z počtů vyřadí
        val b = buildJsonObject { putJsonArray("species") { speciesIds.forEach { add(it) } } }
        return json.decodeFromString(request("POST", "community/similar", b))
    }

    /** temper: calm | semi | aggressive | null (zrušit hlas) */
    suspend fun rateTemper(speciesId: String, temper: String?): CommunitySpecies {
        ensureRegistered()
        return json.decodeFromString(request("POST", "community/temper", buildJsonObject { put("species", speciesId); put("temper", temper) }))
    }

    /** rating: 1 v pohodě | 0 občas potíže | -1 špatná zkušenost | null zrušit. Vrací komunitní data pro druh [a]. */
    suspend fun ratePair(a: String, b: String, rating: Int?): CommunitySpecies {
        ensureRegistered()
        return json.decodeFromString(request("POST", "community/rate", buildJsonObject { put("a", a); put("b", b); put("rating", rating) }))
    }

    /** Nahraje akvária (nebo je smaže, když jsou oba souhlasy vypnuté). */
    suspend fun syncAquariums(shareStats: Boolean, webSync: Boolean, aquariums: List<SyncAquarium>) {
        ensureRegistered()
        val b = buildJsonObject {
            put("share_stats", shareStats)
            put("web_sync", webSync)
            putJsonArray("aquariums") {
                if (shareStats || webSync) for (a in aquariums) add(buildJsonObject {
                    put("local_id", a.localId)
                    put("name", a.name)
                    put("volume_l", a.volumeL)
                    put("water_type", a.waterType)
                    put("target_temp", a.targetTemp)
                    put("level", a.level)
                    put("streak_days", a.streakDays)
                    put("feeds_30d", a.feeds30d)
                    put("last_fed_at", a.lastFedAt)
                    putJsonArray("stock") {
                        for ((id, count) in a.stock) add(buildJsonObject { put("id", id); put("count", count) })
                    }
                })
            }
        }
        request("POST", "sync/aquariums", b)
    }

    /** Kód z webu: bez confirm vrátí, o jaký prohlížeč jde; s confirm prohlížeč přihlásí. */
    suspend fun webLoginCode(code: String, confirm: Boolean): WebLoginInfo {
        ensureRegistered()
        return json.decodeFromString(request("POST", "weblogin/code", buildJsonObject { put("code", code); put("confirm", confirm) }))
    }

    /** Jednorázový odkaz, který otevře web rovnou přihlášený (platí 5 minut). */
    suspend fun webLoginLink(): String {
        ensureRegistered()
        return json.decodeFromString<WebLinkResponse>(request("POST", "weblogin/link", JsonObject(emptyMap()))).url
    }

    // ------------------------------------------------------------- admin
    suspend fun adminLogin(username: String, password: String): String {
        val b = buildJsonObject {
            put("username", username); put("password", password); put("device", "${Build.MANUFACTURER} ${Build.MODEL}")
        }
        val token = json.decodeFromString<AdminLoginResponse>(request("POST", "admin/login", b, auth = false)).adminToken
        // nastavit „poslední viděnou“ zprávu, ať po přihlášení nepřijde lavina notifikací
        settings.setAdmin(token, username, 0)
        val maxId = runCatching { adminThreads().maxOfOrNull { it.lastId } ?: 0 }.getOrDefault(0)
        settings.setAdmin(token, username, maxId)
        return token
    }

    suspend fun adminLogout() {
        runCatching { request("POST", "admin/logout", JsonObject(emptyMap()), auth = false, admin = true) }
        settings.setAdmin(null, null, 0)
    }

    suspend fun adminThreads(): List<ApiThread> =
        json.decodeFromString<ThreadsResponse>(request("GET", "admin/threads", auth = false, admin = true)).threads

    suspend fun adminThread(userId: Long): ThreadResponse =
        json.decodeFromString(request("GET", "admin/threads/$userId", auth = false, admin = true))

    suspend fun adminReply(userId: Long, body: String): ThreadResponse =
        json.decodeFromString(request("POST", "admin/threads/$userId", buildJsonObject { put("body", body) }, auth = false, admin = true))

    suspend fun adminMarkRead(userId: Long) {
        request("POST", "admin/threads/$userId/read", JsonObject(emptyMap()), auth = false, admin = true)
    }
}

/** Srozumitelná hláška místo technické výjimky. */
fun Throwable.friendly(): String = when (this) {
    is ApiException -> message ?: tr("Chyba serveru.", "Server error.")
    is javax.net.ssl.SSLException, is java.security.cert.CertificateException -> tr(
        "Nepodařilo se ověřit zabezpečené spojení se serverem. Může za to antivir, firemní síť nebo veřejná Wi-Fi.",
        "Couldn’t verify the secure connection to the server. An antivirus, a company network or public Wi-Fi may be the cause.",
    )
    is java.net.UnknownHostException, is java.net.ConnectException, is java.net.NoRouteToHostException ->
        tr("Nejsi připojen(a) k internetu, nebo je server nedostupný.", "You’re offline, or the server is unavailable.")
    is java.net.SocketTimeoutException -> tr("Server neodpovídá, zkus to za chvíli.", "The server isn’t responding, try again shortly.")
    else -> if (cause != null && cause !== this) cause!!.friendly() else tr("Nepodařilo se spojit se serverem.", "Couldn’t connect to the server.")
}
