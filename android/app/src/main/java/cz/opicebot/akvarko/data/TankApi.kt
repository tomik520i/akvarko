package cz.opicebot.akvarko.data

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.put

/*
 * Rodinný režim – API sdílených akvárií (viz TANKS.md). Všechno jen pro přihlášený účet,
 * zakládání / připojení / pozvánky jen pro ověřený (jinak 403 verify_required).
 */

@Serializable
data class TankMemberDto(
    @SerialName("user_id") val userId: Long = 0,
    val name: String = "",
    val role: String = "member",
    @Serializable(with = LooseBoolSerializer::class) val me: Boolean = false,
)

@Serializable
data class TankDto(
    val id: Long,
    val name: String = "",
    val role: String = "member",
    val version: Int = 0,
    @SerialName("updated_at") val updatedAt: String? = null,
    /** snímek akvária (objekt, nebo JSON zapsaný jako text) */
    val data: JsonElement? = null,
    val members: List<TankMemberDto> = emptyList(),
)

@Serializable
data class TankEventDto(
    val id: Long,
    @SerialName("tank_id") val tankId: Long,
    val kind: String = "fed",
    val at: String? = null,
    @SerialName("user_name") val userName: String? = null,
)

@Serializable
data class PollTanks(
    val events: List<TankEventDto> = emptyList(),
    @SerialName("max_id") val maxId: Long = 0,
    /** {tank_id: version}; PHP pošle prázdné pole jako [] – proto JsonElement */
    val versions: JsonElement? = null,
) {
    fun versionMap(): Map<Long, Int> = (versions as? JsonObject)?.mapNotNull { (k, v) ->
        val id = k.toLongOrNull() ?: return@mapNotNull null
        val ver = (v as? JsonPrimitive)?.contentOrNull?.toIntOrNull() ?: return@mapNotNull null
        id to ver
    }?.toMap() ?: emptyMap()
}

@Serializable private data class TanksResponse(val tanks: List<TankDto> = emptyList())
@Serializable private data class TankResponse(val tank: TankDto)
@Serializable private data class InviteResponse(val code: String, @SerialName("expires_at") val expiresAt: String? = null)
@Serializable private data class EventsResponse(val events: List<TankEventDto> = emptyList(), @SerialName("max_id") val maxId: Long = 0)

/** 409 `conflict` – někdo mezitím změnil akvárium; nese aktuální verzi ze serveru. */
class TankConflictException(val tank: TankDto?, message: String) : java.io.IOException(message)

suspend fun Api.tanks(): List<TankDto> = json.decodeFromString<TanksResponse>(request("GET", "tanks")).tanks

suspend fun Api.createTank(name: String, data: JsonObject): TankDto =
    json.decodeFromString<TankResponse>(request("POST", "tanks", buildJsonObject { put("name", name); put("data", data) })).tank

suspend fun Api.saveTankData(id: Long, name: String, data: JsonObject, baseVersion: Int): TankDto {
    val body = buildJsonObject { put("name", name); put("data", data); put("base_version", baseVersion) }
    try {
        return json.decodeFromString<TankResponse>(request("POST", "tanks/$id/data", body)).tank
    } catch (e: ApiException) {
        if (e.code == 409 && e.error == "conflict") throw TankConflictException(null, e.message ?: "conflict")
        throw e
    }
}

/** Server u 409 posílá i aktuální `tank`; ApiException nese jen hlášku, proto stav po konfliktu stáhneme znovu. */
suspend fun Api.tank(id: Long): TankDto? = tanks().firstOrNull { it.id == id }

suspend fun Api.inviteToTank(id: Long): Pair<String, String?> {
    val r = json.decodeFromString<InviteResponse>(request("POST", "tanks/$id/invite", JsonObject(emptyMap())))
    return r.code to r.expiresAt
}

suspend fun Api.joinTank(code: String): TankDto =
    json.decodeFromString<TankResponse>(request("POST", "tanks/join", buildJsonObject { put("code", code) })).tank

suspend fun Api.sendTankFeed(id: Long, clientId: String, kind: String, at: String): Long {
    val r = json.parseToJsonElement(
        request("POST", "tanks/$id/feed", buildJsonObject { put("client_id", clientId); put("kind", kind); put("at", at) })
    ).jsonObject
    return (r["event_id"] as? JsonPrimitive)?.contentOrNull?.toLongOrNull() ?: 0
}

suspend fun Api.tankEvents(after: Long): Pair<List<TankEventDto>, Long> {
    val r = json.decodeFromString<EventsResponse>(request("GET", "tanks/events?after=$after"))
    return r.events to r.maxId
}

suspend fun Api.leaveTank(id: Long) { request("POST", "tanks/$id/leave", JsonObject(emptyMap())) }

suspend fun Api.removeTankMember(id: Long, userId: Long) {
    request("POST", "tanks/$id/remove", buildJsonObject { put("user_id", userId) })
}

suspend fun Api.deleteTank(id: Long) { request("POST", "tanks/$id/delete", JsonObject(emptyMap())) }
