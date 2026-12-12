package cz.opicebot.akvarko.data

import android.os.Build
import cz.opicebot.akvarko.BuildConfig
import cz.opicebot.akvarko.i18n.AppLang
import cz.opicebot.akvarko.i18n.tr
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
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
    /** ověřený e-mail (jinak null) – vidí ho jen majitel účtu */
    val email: String? = null,
    /** e-mail čekající na potvrzení odkazem */
    @SerialName("email_pending") val emailPending: String? = null,
    /** ověřený účet smí zapisovat do komunity */
    val verified: Boolean = false,
    @SerialName("has_password") val hasPassword: Boolean = false,
    @SerialName("is_admin") val isAdmin: Boolean = false,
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

/** Odpověď účtových akcí (e-mail, heslo). `mailSent` chybí-li, bereme jako odesláno. */
@Serializable
data class AccountResponse(val user: ApiUser? = null, @SerialName("mail_sent") val mailSent: Boolean? = null)

@Serializable
data class LoginResponse(val token: String, val user: ApiUser)

@Serializable
data class MessagesResponse(val messages: List<ApiMessage> = emptyList())

@Serializable
data class MessageResponse(val message: ApiMessage)

@Serializable
data class PollUser(
    val messages: List<ApiMessage> = emptyList(),
    @SerialName("idea_comments") val ideaComments: List<IdeaComment> = emptyList(),
    @SerialName("idea_comments_max") val ideaCommentsMax: Long = 0,
    /** volitelně stav účtu (pokud ho server v pollu posílá) */
    val verified: Boolean? = null,
    @SerialName("is_admin") val isAdmin: Boolean? = null,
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
    /** jazyk příspěvku: cs | en */
    val lang: String = "cs",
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
data class PollResponse(
    val user: PollUser? = null,
    val admin: PollAdmin? = null,
    val version: VersionInfo? = null,
    /** rodinný režim: události krmení ostatních + verze mých sdílených akvárií */
    val tanks: PollTanks? = null,
)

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

    /** čas posledního úspěšného načtení stavu účtu (me) – kvůli zbytečně častým dotazům */
    @Volatile private var accountRefreshedAt = 0L
    private val registerLock = Mutex()

    /**
     * Společné volání API (používá i SpeciesApi.kt).
     * Admin práva plynou z běžného účtu (Bearer), [admin] = true jen vynutí poslání tokenu.
     * Chyba `verify_required` (účet není ověřený) na pozadí obnoví stav účtu, ať UI hned ukáže správný stav.
     */
    internal suspend fun request(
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
            if ((auth || admin) && s.userToken != null) setRequestProperty("Authorization", "Bearer ${s.userToken}")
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
        } catch (e: ApiException) {
            // server tvrdí, že účet není ověřený -> obnovit stav účtu (zamkne zápisy v UI), chybu předat dál
            if (e.error == "verify_required" && path != "me" && !path.startsWith("me?")) {
                runCatching { conn.disconnect(); me() }
            }
            throw e
        } finally {
            conn.disconnect()
        }
    }

    /** Uloží stav účtu z odpovědi serveru; když se účet právě stal adminem, nastaví výchozí bod schránky. */
    private suspend fun storeAccount(u: ApiUser) {
        val before = settings.get()
        if (u.isAdmin && !before.isAdmin) {
            val maxId = runCatching { adminThreads().maxOfOrNull { it.lastId } ?: 0L }.getOrDefault(0L)
            settings.setAdminBaseline(maxId)
        }
        if (u.name.isNotBlank()) settings.setUserName(u.name)
        settings.setAccount(u.email, u.emailPending, u.verified, u.hasPassword, u.isAdmin)
        accountRefreshedAt = System.currentTimeMillis()
    }

    private fun deviceInfo(): Map<String, String> = mapOf(
        "device_model" to "${Build.MANUFACTURER} ${Build.MODEL}",
        "android_version" to Build.VERSION.RELEASE,
        "app_version" to BuildConfig.VERSION_NAME,
    )

    /** Zajistí anonymní účet – při prvním spuštění ho vytvoří. */
    suspend fun ensureRegistered(): AppSettings {
        settings.get().let { if (it.userToken != null) return it }
        registerLock.withLock { // poll a obnova účtu při startu běží souběžně – ať nevzniknou dva účty
            val s = settings.get()
            if (s.userToken != null) return s
            val body = buildJsonObject { deviceInfo().forEach { (k, v) -> put(k, v) } }
            val r = json.decodeFromString<RegisterResponse>(request("POST", "register", body, auth = false))
            settings.setUser(r.token, r.user.id, r.user.name)
            settings.setAccount(null, null, verified = false, hasPassword = false, isAdmin = false)
            return settings.get()
        }
    }

    /** Můj účet ze serveru – uloží i stav účtu (e-mail, ověření, admin). */
    suspend fun me(): ApiUser {
        ensureRegistered()
        try {
            val u = json.decodeFromString<MeResponse>(request("GET", "me?app_version=${BuildConfig.VERSION_NAME}")).user
            storeAccount(u)
            return u
        } catch (e: ApiException) {
            // token už neplatí (účet smazaný) -> příště se založí nový anonymní
            if (e.code == 401 && e.error == "unauthorized") settings.clearUser()
            throw e
        }
    }

    /**
     * Obnoví stav účtu na pozadí (při startu, otevření Nastavení / Komunity). Chyby sítě ignoruje.
     * Když se stav načetl před méně než [maxAgeMs] ms, nedělá nic. Vrací účet nebo null.
     */
    suspend fun refreshAccount(maxAgeMs: Long = 15_000): ApiUser? {
        if (System.currentTimeMillis() - accountRefreshedAt < maxAgeMs) return null
        return runCatching { me() }.getOrNull()
    }

    /** Změna přezdívky. Chyby serveru: name_invalid (422), name_taken (409) – hláška je v [ApiException.message]. */
    suspend fun rename(name: String): ApiUser {
        ensureRegistered()
        val u = json.decodeFromString<MeResponse>(request("POST", "me", buildJsonObject { put("name", name) })).user
        storeAccount(u)
        return u
    }

    suspend fun deleteAccount() {
        if (settings.get().userToken == null) return
        request("POST", "me/delete", JsonObject(emptyMap()))
        settings.clearUser()
    }

    // ------------------------------------------------------------- e-mail, heslo, přihlášení

    /**
     * Přidá / změní e-mail (pošle ověřovací odkaz). [password] je povinné, pokud účet ještě nemá heslo.
     * Vrací, jestli server e-mail odeslal. Chyby: email_invalid, password_weak, email_taken, rate_limited.
     */
    suspend fun setEmail(email: String, password: String? = null): Boolean {
        ensureRegistered()
        val b = buildJsonObject {
            put("email", email.trim())
            if (password != null) put("password", password)
        }
        val r = json.decodeFromString<AccountResponse>(request("POST", "account/email", b))
        r.user?.let { storeAccount(it) } ?: refreshAccount(0)
        return r.mailSent ?: true
    }

    /** Znovu pošle ověřovací odkaz na čekající e-mail. Vrací, jestli se odeslal. */
    suspend fun resendVerify(): Boolean {
        val r = json.decodeFromString<AccountResponse>(request("POST", "account/email/resend", JsonObject(emptyMap())))
        r.user?.let { storeAccount(it) }
        return r.mailSent ?: true
    }

    /** Změna (nebo první nastavení) hesla. [current] je povinné, pokud heslo už existuje (jinak wrong_password). */
    suspend fun changePassword(current: String?, new: String) {
        val b = buildJsonObject {
            if (current != null) put("current", current)
            put("password", new)
        }
        val r = json.decodeFromString<AccountResponse>(request("POST", "account/password", b))
        r.user?.let { storeAccount(it) } ?: refreshAccount(0)
    }

    /**
     * Přihlášení k existujícímu (ověřenému) účtu e-mailem a heslem. Pošle i Bearer dosavadního účtu z tohoto telefonu –
     * server pak anonymní účet uklidí. Nový token i stav účtu uloží. Chyby: bad_login (401), rate_limited.
     */
    suspend fun login(email: String, password: String): ApiUser {
        val b = buildJsonObject {
            put("email", email.trim())
            put("password", password)
            deviceInfo().forEach { (k, v) -> put(k, v) }
        }
        val r = json.decodeFromString<LoginResponse>(request("POST", "auth/login", b))
        settings.setUser(r.token, r.user.id, r.user.name)
        settings.setAccount(null, null, verified = false, hasPassword = false, isAdmin = false)
        storeAccount(r.user)
        // staré odpovědi admina tohohle účtu nehlásit jako nové
        runCatching {
            myMessages().filter { it.sender == "admin" }.maxOfOrNull { it.id }?.let { settings.setLastUserMsgId(it) }
        }
        return r.user
    }

    /**
     * Odhlášení z tohoto telefonu: zneplatní token na serveru a založí nový anonymní účet.
     * Bez internetu vyhodí výjimku (token by na serveru zůstal platný).
     */
    suspend fun logout() {
        if (settings.get().userToken != null) {
            try {
                request("POST", "auth/logout", JsonObject(emptyMap()))
            } catch (e: ApiException) {
                // 4xx = token už neplatí – nevadí, odhlásit i tak; chyba serveru (5xx) -> zkusit později
                if (e.code >= 500) throw e
            }
        }
        settings.clearUser()
        runCatching { ensureRegistered() } // nový anonymní účet; když nevyjde, založí se při dalším volání
    }

    /** Pošle odkaz na obnovu hesla (server vždy odpoví ok – nic neprozradí). */
    suspend fun forgotPassword(email: String) {
        request("POST", "auth/forgot", buildJsonObject { put("email", email.trim()) }, auth = false)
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
            (if (s.lastAdminIdeaId >= 0) "&admin_ideas_after=${s.lastAdminIdeaId}" else "") +
            (if (s.userToken != null && TankShare.hasLinks()) "&tank_after=${maxOf(0L, s.lastTankEventId)}" else "")
        return json.decodeFromString(request("GET", q, auth = s.userToken != null))
    }

    suspend fun version(): VersionInfo? =
        json.decodeFromString<PollResponse>(request("GET", "version", auth = false)).version

    // ------------------------------------------------------------- fórum nápadů
    /**
     * sort: top | new | active, status: open | all | new | planned | progress | done | declined.
     * Jazyk příspěvků podle Nastavení ([AppSettings.contentLangs]: cs | en | cs,en).
     */
    suspend fun ideas(sort: String, status: String, q: String = ""): List<Idea> {
        runCatching { ensureRegistered() } // kvůli značce „už jsem lajkl“; seznam jde načíst i bez účtu
        val langs = settings.get().contentLangs
        val query = "ideas?sort=$sort&status=$status&langs=" + java.net.URLEncoder.encode(langs, "UTF-8") +
            (if (q.isNotBlank()) "&q=" + java.net.URLEncoder.encode(q.trim(), "UTF-8") else "")
        return json.decodeFromString<IdeasResponse>(request("GET", query)).ideas
    }

    suspend fun idea(id: Long): IdeaDetail {
        runCatching { ensureRegistered() }
        return json.decodeFromString(request("GET", "ideas/$id"))
    }

    /** Nový nápad (jen ověřený účet). [lang] = jazyk příspěvku cs | en. */
    suspend fun createIdea(title: String, body: String, lang: String = AppLang.code): IdeaDetail {
        ensureRegistered()
        return json.decodeFromString(request("POST", "ideas", buildJsonObject { put("title", title); put("body", body); put("lang", lang) }))
    }

    suspend fun voteIdea(id: Long, on: Boolean): VoteResponse {
        ensureRegistered()
        return json.decodeFromString(request("POST", "ideas/$id/vote", buildJsonObject { put("on", on) }))
    }

    /** Admin (účet s is_admin) komentuje jako „Admin“. */
    suspend fun commentIdea(id: Long, body: String): IdeaDetail {
        ensureRegistered()
        return json.decodeFromString(request("POST", "ideas/$id/comments", buildJsonObject { put("body", body) }))
    }

    suspend fun deleteIdea(id: Long) {
        request("POST", "ideas/$id/delete", JsonObject(emptyMap()))
    }

    suspend fun deleteComment(id: Long): IdeaDetail =
        json.decodeFromString(request("POST", "comments/$id/delete", JsonObject(emptyMap())))

    suspend fun adminUpdateIdea(id: Long, status: String? = null, note: String? = null, hidden: Boolean? = null): IdeaDetail {
        val b = buildJsonObject {
            status?.let { put("status", it) }
            note?.let { put("admin_note", it) }
            hidden?.let { put("hidden", it) }
        }
        return json.decodeFromString(request("POST", "admin/ideas/$id", b))
    }

    suspend fun adminHideComment(id: Long, hidden: Boolean): IdeaDetail =
        json.decodeFromString(request("POST", "admin/comments/$id", buildJsonObject { put("hidden", hidden) }))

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

    // ------------------------------------------------------------- admin (účet s is_admin, žádné zvláštní přihlášení)
    suspend fun adminThreads(): List<ApiThread> =
        json.decodeFromString<ThreadsResponse>(request("GET", "admin/threads")).threads

    suspend fun adminThread(userId: Long): ThreadResponse =
        json.decodeFromString(request("GET", "admin/threads/$userId"))

    suspend fun adminReply(userId: Long, body: String): ThreadResponse =
        json.decodeFromString(request("POST", "admin/threads/$userId", buildJsonObject { put("body", body) }))

    suspend fun adminMarkRead(userId: Long) {
        request("POST", "admin/threads/$userId/read", JsonObject(emptyMap()))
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
