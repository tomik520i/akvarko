package cz.opicebot.akvarko.data

import android.os.Build
import cz.opicebot.akvarko.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

class ApiException(val code: Int, val error: String, message: String, val ideaId: Long? = null) : IOException(message)

@Serializable
data class ApiUser(val id: Long, val name: String, val source: String = "app")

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
)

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
                throw ApiException(code, err?.error ?: "http_$code", err?.message?.ifBlank { null } ?: "Chyba serveru ($code)", err?.ideaId)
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

/** Srozumitelná česká hláška místo technické výjimky. */
fun Throwable.friendly(): String = when (this) {
    is ApiException -> message ?: "Chyba serveru."
    is javax.net.ssl.SSLException, is java.security.cert.CertificateException ->
        "Nepodařilo se ověřit zabezpečené spojení se serverem. Může za to antivir, firemní síť nebo veřejná Wi-Fi."
    is java.net.UnknownHostException, is java.net.ConnectException, is java.net.NoRouteToHostException ->
        "Nejsi připojen(a) k internetu, nebo je server nedostupný."
    is java.net.SocketTimeoutException -> "Server neodpovídá, zkus to za chvíli."
    else -> if (cause != null && cause !== this) cause!!.friendly() else "Nepodařilo se spojit se serverem."
}
