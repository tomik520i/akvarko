package cz.opicebot.akvarko.data

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.widget.Toast
import cz.opicebot.akvarko.AppGraph
import cz.opicebot.akvarko.data.db.Aquarium
import cz.opicebot.akvarko.data.db.FeedLog
import cz.opicebot.akvarko.data.db.FeedTime
import cz.opicebot.akvarko.data.db.StockEntry
import cz.opicebot.akvarko.feed.FeedScheduler
import cz.opicebot.akvarko.feed.Notifications
import cz.opicebot.akvarko.i18n.tr
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put
import java.io.File
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.UUID

/** Propojení lokálního akvária se sdíleným (uložené mimo Room, aby se schéma DB nemuselo měnit). */
@Serializable
data class TankLink(
    val aquariumId: Long,
    val tankId: Long,
    val version: Int,
    val role: String = "member",
    val members: List<TankMemberDto> = emptyList(),
    /** lokální změny, které ještě nedošly na server */
    val dirty: Boolean = false,
)

@Serializable
data class PendingFeed(val tankId: Long, val clientId: String, val kind: String, val at: String)

@Serializable
private data class TankStore(val links: List<TankLink> = emptyList(), val queue: List<PendingFeed> = emptyList())

/**
 * Rodinný režim: sdílená akvária. Lokální akvárium zůstává v Room, tady je jen propojení, synchronizace
 * (snímek `data` + `base_version`) a události krmení (odesílání s offline frontou, příjem z pollu).
 */
object TankShare {
    private const val FILE = "tank_links.json"
    private const val SYNC_DELAY_MS = 3_000L
    private const val RECENT_EVENT_MS = 3 * 60 * 60 * 1000L
    private const val PULL_MIN_GAP_MS = 15_000L

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val lenient = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private val fileLock = Any()
    private val netLock = Mutex()
    private val queueLock = Mutex()
    private val syncJobs = HashMap<Long, Job>()

    private lateinit var appContext: Context
    private lateinit var file: File
    private var store = TankStore()
    private val _links = MutableStateFlow<Map<Long, TankLink>>(emptyMap())

    /** aquariumId → propojení (pro UI) */
    val links: StateFlow<Map<Long, TankLink>> get() = _links

    @Volatile private var lastPullAt = 0L

    fun init(context: Context) {
        if (::file.isInitialized) return
        appContext = context.applicationContext
        file = File(appContext.filesDir, FILE)
        store = runCatching { lenient.decodeFromString<TankStore>(file.readText()) }.getOrDefault(TankStore())
        _links.value = store.links.associateBy { it.aquariumId }
    }

    fun hasLinks(): Boolean = ::file.isInitialized && _links.value.isNotEmpty()
    fun link(aquariumId: Long): TankLink? = _links.value[aquariumId]

    private fun mutate(block: (TankStore) -> TankStore) = synchronized(fileLock) {
        store = block(store)
        runCatching {
            val tmp = File(file.parentFile, "$FILE.tmp")
            tmp.writeText(lenient.encodeToString(TankStore.serializer(), store))
            if (!tmp.renameTo(file)) { file.writeText(tmp.readText()); tmp.delete() }
        }
        _links.value = store.links.associateBy { it.aquariumId }
    }

    private fun putLink(l: TankLink) = mutate { s -> s.copy(links = s.links.filter { it.aquariumId != l.aquariumId } + l) }
    private fun dropLink(aquariumId: Long) = mutate { s ->
        val tankId = s.links.firstOrNull { it.aquariumId == aquariumId }?.tankId
        s.copy(links = s.links.filter { it.aquariumId != aquariumId }, queue = s.queue.filter { it.tankId != tankId })
    }

    private fun toast(text: String) {
        Handler(Looper.getMainLooper()).post { Toast.makeText(appContext, text, Toast.LENGTH_LONG).show() }
    }

    // ------------------------------------------------------------------ snímek

    private suspend fun snapshot(aquariumId: Long): JsonObject? {
        val dao = AppGraph.dao
        val a = dao.get(aquariumId) ?: return null
        val stock = dao.stock(aquariumId)
        val feed = dao.feedTimes(aquariumId)
        return buildJsonObject {
            put("v", 1)
            put("name", a.name)
            put("volumeL", a.volumeL)
            put("waterType", a.waterType)
            if (a.targetTemp != null) put("targetTemp", a.targetTemp) else put("targetTemp", JsonNull)
            put("stock", buildJsonArray {
                stock.forEach { add(buildJsonObject { put("speciesId", it.speciesId); put("count", it.count); put("stage", it.stage) }) }
            })
            // vlastní (lokální) druhy z osádky – rodině se přenesou spolu s akváriem
            val custom = stock.map { it.speciesId }.distinct().mapNotNull { id -> AppGraph.species[id]?.takeIf { it.local } }.take(20)
            if (custom.isNotEmpty()) put("custom", buildJsonArray {
                custom.forEach { s -> add(lenient.encodeToJsonElement(Species.serializer(), s.copy(local = false))) }
            })
            put("feed", buildJsonArray {
                feed.forEach { add(buildJsonObject { put("minuteOfDay", it.minuteOfDay); put("daysMask", it.daysMask); put("enabled", it.enabled); put("everyDays", it.everyDays); put("anchorDay", it.anchorDay) }) }
            })
        }
    }

    private fun parseData(data: JsonElement?): JsonObject? = when (data) {
        is JsonObject -> data
        is JsonPrimitive -> data.contentOrNull?.let { runCatching { lenient.parseToJsonElement(it) as? JsonObject }.getOrNull() }
        else -> null
    }

    private fun JsonObject.int(key: String): Int? = (this[key] as? JsonPrimitive)?.intOrNull
    private fun JsonObject.str(key: String): String? = (this[key] as? JsonPrimitive)?.takeIf { it !is JsonNull }?.contentOrNull

    /** Přepíše lokální akvárium serverovou verzí (bez spuštění zpětné synchronizace). */
    private suspend fun applyData(context: Context, aquariumId: Long, tank: TankDto) {
        val dao = AppGraph.dao
        val a = dao.get(aquariumId) ?: return
        val snap = parseData(tank.data)
        if (snap == null) {
            if (tank.name.isNotBlank() && tank.name != a.name) dao.update(a.copy(name = tank.name))
            return
        }
        val temp = (snap["targetTemp"] as? JsonPrimitive)?.takeIf { it !is JsonNull }?.doubleOrNull
        dao.update(
            a.copy(
                name = snap.str("name")?.takeIf { it.isNotBlank() } ?: tank.name.ifBlank { a.name },
                volumeL = snap.int("volumeL")?.coerceIn(1, 10000) ?: a.volumeL,
                waterType = snap.str("waterType")?.takeIf { WaterType.isValid(it) } ?: a.waterType,
                targetTemp = if (snap.containsKey("targetTemp")) temp else a.targetTemp,
            )
        )
        (snap["custom"] as? JsonArray)?.let { arr ->
            val list = arr.take(20).mapNotNull { SpeciesRepository.parseSpecies(it) }
            if (list.isNotEmpty()) AppGraph.species.importLocal(list)
        }
        (snap["stock"] as? JsonArray)?.let { arr ->
            val wanted = arr.mapNotNull { e ->
                val o = e as? JsonObject ?: return@mapNotNull null
                val id = o.str("speciesId") ?: return@mapNotNull null
                val n = o.int("count") ?: return@mapNotNull null
                if (n > 0) id to (n to (if (o.str("stage") == "JUV") "JUV" else "ADULT")) else null
            }.toMap()
            val existing = dao.stock(aquariumId)
            existing.filter { it.speciesId !in wanted }.forEach { dao.deleteStock(it) }
            wanted.forEach { (id, ns) ->
                val (n, stage) = ns
                val e = existing.firstOrNull { it.speciesId == id }
                if (e == null) dao.insertStock(StockEntry(aquariumId = aquariumId, speciesId = id, count = n, stage = stage))
                else if (e.count != n || e.stage != stage) dao.updateStock(e.copy(count = n, stage = stage))
            }
        }
        (snap["feed"] as? JsonArray)?.let { arr ->
            val wanted = arr.mapNotNull { e ->
                val o = e as? JsonObject ?: return@mapNotNull null
                val m = o.int("minuteOfDay")?.takeIf { it in 0 until 1440 } ?: return@mapNotNull null
                FeedTime(
                    aquariumId = aquariumId,
                    minuteOfDay = m,
                    daysMask = o.int("daysMask") ?: FeedTime.ALL_DAYS,
                    enabled = (o["enabled"] as? JsonPrimitive)?.contentOrNull != "false",
                    everyDays = (o.int("everyDays") ?: 0).let { if (it in 2..14) it else 0 },
                    anchorDay = (o["anchorDay"] as? JsonPrimitive)?.longOrNull ?: 0L,
                )
            }
            dao.feedTimes(aquariumId).forEach { FeedScheduler.cancel(context, it) }
            FeedScheduler.cancelReminder(context, aquariumId)
            dao.deleteFeedTimes(aquariumId)
            wanted.forEach { ft ->
                val id = dao.insertFeedTime(ft)
                dao.feedTime(id)?.let { FeedScheduler.schedule(context, it) }
            }
        }
    }

    // ------------------------------------------------------------------ sdílení, pozvánky, připojení

    /** Vytvoří sdílení lokálního akvária (jen ověřený účet). */
    suspend fun share(aquariumId: Long): TankLink {
        link(aquariumId)?.let { return it }
        val snap = snapshot(aquariumId) ?: error("aquarium missing")
        val a = AppGraph.dao.get(aquariumId)!!
        val tank = AppGraph.api.createTank(a.name, snap)
        val l = TankLink(aquariumId, tank.id, tank.version, tank.role, tank.members)
        putLink(l)
        startEventTracking()
        return l
    }

    /** První propojení: výchozí bod událostí 0 místo -1, ať se neztratí krmení, které někdo zapíše hned po připojení. */
    private suspend fun startEventTracking() {
        AppGraph.settings.setLastTankEventId(0)   // jen zvyšuje – už nastavenou hodnotu nepřepíše
    }

    suspend fun invite(tankId: Long): Pair<String, String?> = AppGraph.api.inviteToTank(tankId)

    /** Připojí se podle kódu; vytvoří lokální akvárium ze snímku. Vrací id lokálního akvária. */
    suspend fun join(context: Context, code: String): Long {
        val norm = code.uppercase().filter { it.isLetterOrDigit() }
        val tank = AppGraph.api.joinTank(norm)
        _links.value.values.firstOrNull { it.tankId == tank.id }?.let { return it.aquariumId }
        val dao = AppGraph.dao
        val snap = parseData(tank.data)
        val temp = (snap?.get("targetTemp") as? JsonPrimitive)?.takeIf { it !is JsonNull }?.doubleOrNull
        val id = dao.insert(
            Aquarium(
                name = snap?.str("name")?.takeIf { it.isNotBlank() } ?: tank.name.ifBlank { tr("Sdílené akvárium", "Shared aquarium") },
                volumeL = snap?.int("volumeL")?.coerceIn(1, 10000) ?: 100,
                waterType = snap?.str("waterType")?.takeIf { WaterType.isValid(it) } ?: "TROPICAL",
                targetTemp = temp,
            )
        )
        // stejná cesta jako při synchronizaci: osádka a časy krmení + naplánování připomínek
        putLink(TankLink(id, tank.id, tank.version, tank.role, tank.members))
        startEventTracking()
        applyData(context, id, tank)
        return id
    }

    suspend fun leave(aquariumId: Long) {
        val l = link(aquariumId) ?: return
        AppGraph.api.leaveTank(l.tankId)
        dropLink(aquariumId)
    }

    suspend fun unshare(aquariumId: Long) {
        val l = link(aquariumId) ?: return
        AppGraph.api.deleteTank(l.tankId)
        dropLink(aquariumId)
    }

    suspend fun removeMember(aquariumId: Long, userId: Long) {
        val l = link(aquariumId) ?: return
        AppGraph.api.removeTankMember(l.tankId, userId)
        putLink(l.copy(members = l.members.filter { it.userId != userId }))
    }

    /** Lokální akvárium se maže: propojení zrušit a (best effort) opustit sdílení, ať akvárium nevisí na serveru. */
    fun onLocalDelete(aquariumId: Long) {
        val l = link(aquariumId) ?: return
        dropLink(aquariumId)
        scope.launch { runCatching { AppGraph.api.leaveTank(l.tankId) } }
    }

    // ------------------------------------------------------------------ synchronizace dat

    /** Volat po každé změně jména / osádky / časů krmení – po ~3 s odešle snímek. */
    fun localChanged(context: Context, aquariumId: Long) {
        val l = link(aquariumId) ?: return
        putLink(l.copy(dirty = true))
        synchronized(syncJobs) {
            syncJobs[aquariumId]?.cancel()
            syncJobs[aquariumId] = scope.launch {
                delay(SYNC_DELAY_MS)
                runCatching { push(context, aquariumId) }
            }
        }
    }

    private suspend fun push(context: Context, aquariumId: Long) = netLock.withLock { pushLocked(context, aquariumId) }

    private suspend fun pushLocked(context: Context, aquariumId: Long) {
        val l = link(aquariumId) ?: return
        val snap = snapshot(aquariumId) ?: return
        val a = AppGraph.dao.get(aquariumId) ?: return
        try {
            val tank = AppGraph.api.saveTankData(l.tankId, a.name, snap, l.version)
            putLink((link(aquariumId) ?: l).copy(version = tank.version, role = tank.role, members = tank.members.ifEmpty { l.members }, dirty = false))
        } catch (e: TankConflictException) {
            val server = AppGraph.api.tank(l.tankId)
            if (server == null) { dropLink(aquariumId); return }
            applyData(context, aquariumId, server)
            putLink(l.copy(version = server.version, role = server.role, members = server.members, dirty = false))
            toast(tr("Akvárium mezitím upravil někdo jiný – načetla se jeho verze", "Someone else edited the aquarium in the meantime – their version was loaded"))
        } catch (e: ApiException) {
            // nemáme na zápis právo (vyhozen) – synchronizaci zahodíme, stav srovná další pull
            if (e.code == 403 || e.code == 404) putLink(l.copy(dirty = false))
            else throw e
        }
    }

    /** Stáhne sdílená akvária: aktualizuje členy, převezme novější verze, odpojí zrušená. */
    suspend fun pull(context: Context, force: Boolean = false) {
        if (!hasLinks()) return
        val now = System.currentTimeMillis()
        if (!force && now - lastPullAt < PULL_MIN_GAP_MS) return
        lastPullAt = now
        netLock.withLock {
            val server = AppGraph.api.tanks().associateBy { it.id }
            for (l in _links.value.values) {
                val t = server[l.tankId]
                if (t == null) {
                    dropLink(l.aquariumId)
                    val name = AppGraph.dao.get(l.aquariumId)?.name ?: ""
                    toast(tr("Sdílení akvária „$name“ skončilo, kopie v appce zůstala.", "Sharing of “$name” ended, the copy stays in the app."))
                    continue
                }
                val cur = link(l.aquariumId) ?: continue
                if (cur.dirty) {
                    putLink(cur.copy(role = t.role, members = t.members))
                    runCatching { pushLocked(context, l.aquariumId) }
                } else if (t.version != cur.version) {
                    applyData(context, l.aquariumId, t)
                    putLink(cur.copy(version = t.version, role = t.role, members = t.members))
                } else {
                    putLink(cur.copy(role = t.role, members = t.members))
                }
            }
        }
        flushQueue()
    }

    fun pullAsync(context: Context, force: Boolean = false) {
        if (!hasLinks()) return
        scope.launch { runCatching { pull(context, force) } }
    }

    // ------------------------------------------------------------------ krmení: ven

    private val isoUtc = DateTimeFormatter.ISO_INSTANT

    /** Nakrmeno / přeskočeno u propojeného akvária → událost pro ostatní (offline do fronty). */
    fun reportFeed(aquariumId: Long, kind: String) {
        val l = link(aquariumId) ?: return
        val ev = PendingFeed(l.tankId, UUID.randomUUID().toString(), kind, isoUtc.format(Instant.now().truncatedTo(java.time.temporal.ChronoUnit.SECONDS)))
        mutate { it.copy(queue = it.queue + ev) }
        scope.launch { runCatching { flushQueue() } }
    }

    suspend fun flushQueue() {
        if (!::file.isInitialized || store.queue.isEmpty()) return
        queueLock.withLock {
            for (ev in store.queue.toList()) {
                try {
                    AppGraph.api.sendTankFeed(ev.tankId, ev.clientId, ev.kind, ev.at)
                    mutate { s -> s.copy(queue = s.queue.filter { it.clientId != ev.clientId }) }
                } catch (e: ApiException) {
                    // trvalá chyba (vyhozen, akvárium zrušeno…) – událost zahodit; 5xx / 429 zkusit později
                    if (e.code in 400..499 && e.code != 429) mutate { s -> s.copy(queue = s.queue.filter { it.clientId != ev.clientId }) }
                    else return
                } catch (_: Exception) {
                    return // offline – zkusí se při dalším pollu
                }
            }
        }
    }

    // ------------------------------------------------------------------ krmení: dovnitř (poll)

    private fun parseAt(at: String?): Long {
        if (at.isNullOrBlank()) return System.currentTimeMillis()
        val s = at.trim()
        return runCatching { Instant.parse(s).toEpochMilli() }.getOrNull()
            ?: runCatching { java.time.OffsetDateTime.parse(s).toInstant().toEpochMilli() }.getOrNull()
            ?: runCatching { LocalDateTime.parse(s.replace(' ', 'T')).toInstant(ZoneOffset.UTC).toEpochMilli() }.getOrNull()
            ?: System.currentTimeMillis()
    }

    /** Zpracuje část `tanks` z pollu: události ostatních, změny verzí, odeslání čekajících událostí. */
    suspend fun onPoll(context: Context, t: PollTanks?, settings: AppSettings) {
        if (!hasLinks()) return
        flushQueue()
        if (t == null) return
        val dao = AppGraph.dao
        val now = System.currentTimeMillis()
        val seedOnly = settings.lastTankEventId < 0   // první poll: jen výchozí bod, žádné staré události
        for (e in t.events.sortedBy { it.id }) {
            if (seedOnly || e.id <= settings.lastTankEventId) continue
            val l = _links.value.values.firstOrNull { it.tankId == e.tankId } ?: continue
            val a = dao.get(l.aquariumId) ?: continue
            val at = parseAt(e.at).coerceAtMost(now)
            if (e.kind == "fed") {
                dao.insertLog(FeedLog(aquariumId = a.id, at = at, action = "FED"))
                if (now - at < RECENT_EVENT_MS) {
                    FeedScheduler.cancelReminder(context, a.id)
                    Notifications.cancelFeed(context, a.id)
                    val quiet = FeedScheduler.applyQuietHours(now, settings) != now
                    if (settings.notifyFamilyFeeds && !quiet) {
                        Notifications.showFamilyFed(context, a, e.userName?.takeIf { it.isNotBlank() } ?: tr("Někdo z rodiny", "Someone in the family"))
                    }
                }
            } else {
                dao.insertLog(FeedLog(aquariumId = a.id, at = at, action = "SKIPPED"))
            }
        }
        val maxId = maxOf(t.maxId, t.events.maxOfOrNull { it.id } ?: 0)
        if (maxId > settings.lastTankEventId) AppGraph.settings.setLastTankEventId(maxId)

        // změna verze / zrušené sdílení → stáhnout
        val versions = t.versionMap()
        val links = _links.value.values
        val changed = links.any { versions[it.tankId] != it.version }
        if (changed) pull(context, force = true)
    }
}
