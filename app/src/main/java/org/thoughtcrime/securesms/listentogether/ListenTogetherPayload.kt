package org.thoughtcrime.securesms.listentogether

import app.pollinate.data.listentogether.PartyMember
import app.pollinate.data.listentogether.PartyQueue
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.encodeToJsonElement
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put
import org.session.libsignal.utilities.AccountId

data class ListenTogetherPayload(
    val v: Int = 1,
    val seq: Long = 0L,
    val trackId: String = "",
    val positionMs: Long = 0L,
    val isPlaying: Boolean = false,
    val anchorMs: Long = 0L,
    val sentAtMs: Long = 0L,
    val startAtMs: Long? = null,
    val type: String = "SYNC",
    val id: String? = null,
    val t1: Long? = null,
    val t2: Long? = null,
    val t3: Long? = null,
    val sentCounts: Map<String, Int>? = null,
    val report: TestReport? = null,
    val title: String? = null,
    val hostAccountId: String? = null,
    val hostOnlyControl: Boolean? = null,
    val maxMembers: Int? = null,
    val targetMemberId: String? = null,
    val senderName: String? = null,
    val members: List<PartyMember>? = null,
    val queue: PartyQueue? = null,
) {
    data class JamInviteMessage(
        val jamId: String,
        val title: String,
        val hostAccountId: String = "",
        val hostName: String = "",
        val maxMembers: Int = 5,
    ) {
        fun toWireMessage(): String {
            val json = buildJsonObject {
                put("jamId", jamId)
                put("title", title)
                if (hostAccountId.isNotBlank()) put("hostAccountId", hostAccountId)
                if (hostName.isNotBlank()) put("hostName", hostName)
                if (maxMembers != 5) put("maxMembers", maxMembers)
            }
            return PREFIX_JAM1 + json.toString()
        }
    }

    data class SongShareMessage(
        val mediaId: String,
        val title: String,
        val artist: String,
        val durationMs: Long,
        val thumbUrl: String? = null,
    ) {
        fun toWireMessage(): String {
            val json = buildJsonObject {
                put("mediaId", mediaId)
                put("title", title)
                put("artist", artist)
                put("durationMs", durationMs)
                if (!thumbUrl.isNullOrBlank()) {
                    put("thumbUrl", thumbUrl)
                }
            }
            return PREFIX_SONG1 + json.toString()
        }
    }

    data class TestReport(
        val recvCounts: Map<String, Int> = emptyMap(),
        val staleIgnored: Int = 0,
        val screenOnRecv: Int = 0,
        val screenOffRecv: Int = 0,
        val latenciesMs: List<Long> = emptyList(),
        val heartbeatDriftsMs: List<Long> = emptyList(),
        val hardSeeksAfterPlay: Int = 0,
        val resumedAfter45sPause: Boolean = false,
        val notifMode: String? = null,
        val jamServiceRunning: Boolean? = null,
        val batteryOptIgnored: Boolean? = null,
    )

    fun toJson(): String {
        val json = buildJsonObject {
            put("v", v)
            put("type", type)
            when (type) {
                TYPE_PING -> {
                    id?.let { put("id", it) }
                    t1?.let { put("t1", it) }
                }
                TYPE_PONG -> {
                    id?.let { put("id", it) }
                    t1?.let { put("t1", it) }
                    t2?.let { put("t2", it) }
                    t3?.let { put("t3", it) }
                }
                TYPE_TEST_END -> {
                    put("seq", seq)
                    put("sentAtMs", sentAtMs)
                    put(
                        "sentCounts",
                        buildJsonObject {
                            sentCounts?.forEach { (k, count) -> put(k, count) }
                        },
                    )
                }
                TYPE_LEAVE -> {
                    id?.let { put("id", it) }
                    targetMemberId?.let { put("targetMemberId", it) }
                    put("seq", seq)
                    put("sentAtMs", sentAtMs)
                }
                TYPE_KICK -> {
                    id?.let { put("id", it) }
                    targetMemberId?.let { put("targetMemberId", it) }
                    put("seq", seq)
                    put("sentAtMs", sentAtMs)
                }
                TYPE_CONTROL_POLICY -> {
                    id?.let { put("id", it) }
                    hostOnlyControl?.let { put("hostOnlyControl", it) }
                    maxMembers?.let { put("maxMembers", it) }
                    put("seq", seq)
                    put("sentAtMs", sentAtMs)
                }
                TYPE_QUEUE_UPDATE -> {
                    id?.let { put("id", it) }
                    queue?.let { put("queue", jsonFormat.encodeToJsonElement(PartyQueue.serializer(), it)) }
                    put("seq", seq)
                    put("sentAtMs", sentAtMs)
                }
                TYPE_PARTY_STATE -> {
                    id?.let { put("id", it) }
                    title?.takeIf { it.isNotBlank() }?.let { put("title", it) }
                    hostAccountId?.takeIf { it.isNotBlank() }?.let { put("hostAccountId", it) }
                    hostOnlyControl?.let { put("hostOnlyControl", it) }
                    maxMembers?.let { put("maxMembers", it) }
                    members?.let { list ->
                        put("members", buildJsonArray {
                            list.forEach { add(jsonFormat.encodeToJsonElement(PartyMember.serializer(), it)) }
                        })
                    }
                    queue?.let { put("queue", jsonFormat.encodeToJsonElement(PartyQueue.serializer(), it)) }
                    put("seq", seq)
                    put("trackId", trackId)
                    put("positionMs", positionMs)
                    put("isPlaying", isPlaying)
                    put("anchorMs", anchorMs)
                    put("sentAtMs", sentAtMs)
                }
                TYPE_JOIN -> {
                    id?.let { put("id", it) }
                    if (!title.isNullOrBlank()) put("title", title)
                    if (!senderName.isNullOrBlank()) put("senderName", senderName)
                    put("seq", seq)
                    put("trackId", trackId)
                    put("positionMs", positionMs)
                    put("isPlaying", isPlaying)
                    put("anchorMs", anchorMs)
                    put("sentAtMs", sentAtMs)
                }
                TYPE_END -> {
                    id?.let { put("id", it) }
                    put("seq", seq)
                    put("sentAtMs", sentAtMs)
                }
                TYPE_NEXT_TRACK -> {
                    id?.let { put("id", it) }
                    put("seq", seq)
                    put("trackId", trackId)
                    put("sentAtMs", sentAtMs)
                }
                TYPE_TEST_REPORT -> {
                    put("seq", seq)
                    put("sentAtMs", sentAtMs)
                    val r = report ?: TestReport()
                    put(
                        "report",
                        buildJsonObject {
                            put(
                                "recvCounts",
                                buildJsonObject {
                                    r.recvCounts.forEach { (k, count) -> put(k, count) }
                                },
                            )
                            put("staleIgnored", r.staleIgnored)
                            put("screenOnRecv", r.screenOnRecv)
                            put("screenOffRecv", r.screenOffRecv)
                            put("latenciesMs", buildJsonArray { r.latenciesMs.forEach { add(JsonPrimitive(it)) } })
                            put("heartbeatDriftsMs", buildJsonArray { r.heartbeatDriftsMs.forEach { add(JsonPrimitive(it)) } })
                            put("hardSeeksAfterPlay", r.hardSeeksAfterPlay)
                            put("resumedAfter45sPause", r.resumedAfter45sPause)
                            if (r.notifMode != null) put("notifMode", r.notifMode)
                            if (r.jamServiceRunning != null) put("jamServiceRunning", r.jamServiceRunning)
                            if (r.batteryOptIgnored != null) put("batteryOptIgnored", r.batteryOptIgnored)
                        },
                    )
                }
                else -> {
                    put("seq", seq)
                    put("trackId", trackId)
                    put("positionMs", positionMs)
                    put("isPlaying", isPlaying)
                    put("anchorMs", anchorMs)
                    put("sentAtMs", sentAtMs)
                    startAtMs?.let { put("startAtMs", it) }
                }
            }
        }
        return json.toString()
    }

    companion object {
        const val PREFIX_LT1 = "\u2063LT1:"
        const val PREFIX_JAM1 = "\u2063JAM1:"
        const val PREFIX_SONG1 = "\u2063SONG1:"
        const val TYPE_PING = "PING"
        const val TYPE_PONG = "PONG"
        const val TYPE_JOIN = "JOIN"
        const val TYPE_END = "END"
        const val TYPE_LEAVE = "LEAVE"
        const val TYPE_KICK = "KICK"
        const val TYPE_PARTY_STATE = "PARTY_STATE"
        const val TYPE_QUEUE_UPDATE = "QUEUE_UPDATE"
        const val TYPE_CONTROL_POLICY = "CONTROL_POLICY"
        const val TYPE_NEXT_TRACK = "NEXT_TRACK"
        const val TYPE_TEST_END = "TEST_END"
        const val TYPE_TEST_REPORT = "TEST_REPORT"

        private val jsonFormat = Json { ignoreUnknownKeys = true }

        private fun JsonObject.str(key: String): String? =
            (this[key] as? JsonPrimitive)?.contentOrNull

        private fun JsonObject.intVal(key: String): Int? =
            (this[key] as? JsonPrimitive)?.intOrNull

        private fun JsonObject.longVal(key: String): Long? =
            (this[key] as? JsonPrimitive)?.longOrNull

        private fun JsonObject.boolVal(key: String): Boolean? =
            (this[key] as? JsonPrimitive)?.booleanOrNull

        private fun JsonObject.objVal(key: String): JsonObject? =
            this[key] as? JsonObject

        private fun JsonObject.arrVal(key: String): JsonArray? =
            this[key] as? JsonArray

        private fun JsonArray?.toLongList(): List<Long> {
            if (this == null) return emptyList()
            return mapNotNull { it.jsonPrimitive.longOrNull }
        }

        fun join(
            jamId: String,
            title: String? = null,
            seq: Long = 0L,
            trackId: String = "",
            positionMs: Long = 0L,
            isPlaying: Boolean = false,
            anchorMs: Long = 0L,
            sentAtMs: Long = 0L,
            senderName: String? = null,
        ): ListenTogetherPayload = ListenTogetherPayload(
            seq = seq,
            trackId = trackId,
            positionMs = positionMs,
            isPlaying = isPlaying,
            anchorMs = anchorMs,
            sentAtMs = sentAtMs,
            type = TYPE_JOIN,
            id = jamId,
            title = title,
            senderName = senderName,
        )

        fun leave(jamId: String?, memberId: String, seq: Long = 0L, sentAtMs: Long = 0L): ListenTogetherPayload =
            ListenTogetherPayload(
                seq = seq,
                sentAtMs = sentAtMs,
                type = TYPE_LEAVE,
                id = jamId,
                targetMemberId = memberId,
            )

        fun kick(jamId: String?, targetMemberId: String, seq: Long = 0L, sentAtMs: Long = 0L): ListenTogetherPayload =
            ListenTogetherPayload(
                seq = seq,
                sentAtMs = sentAtMs,
                type = TYPE_KICK,
                id = jamId,
                targetMemberId = targetMemberId,
            )

        fun controlPolicy(
            jamId: String?,
            hostOnlyControl: Boolean,
            maxMembers: Int? = null,
            seq: Long = 0L,
            sentAtMs: Long = 0L,
        ): ListenTogetherPayload = ListenTogetherPayload(
            seq = seq,
            sentAtMs = sentAtMs,
            type = TYPE_CONTROL_POLICY,
            id = jamId,
            hostOnlyControl = hostOnlyControl,
            maxMembers = maxMembers,
        )

        fun queueUpdate(
            jamId: String?,
            queue: PartyQueue,
            seq: Long = 0L,
            sentAtMs: Long = 0L,
        ): ListenTogetherPayload = ListenTogetherPayload(
            seq = seq,
            sentAtMs = sentAtMs,
            type = TYPE_QUEUE_UPDATE,
            id = jamId,
            queue = queue,
        )

        fun nextTrack(
            jamId: String?,
            trackId: String,
            seq: Long = 0L,
            sentAtMs: Long = 0L,
        ): ListenTogetherPayload = ListenTogetherPayload(
            seq = seq,
            trackId = trackId,
            sentAtMs = sentAtMs,
            type = TYPE_NEXT_TRACK,
            id = jamId,
        )

        fun partyState(
            jamId: String,
            title: String?,
            hostAccountId: String,
            hostOnlyControl: Boolean,
            maxMembers: Int,
            members: List<PartyMember>,
            queue: PartyQueue,
            trackId: String = "",
            positionMs: Long = 0L,
            isPlaying: Boolean = false,
            anchorMs: Long = 0L,
            seq: Long = 0L,
            sentAtMs: Long = 0L,
        ): ListenTogetherPayload = ListenTogetherPayload(
            seq = seq,
            trackId = trackId,
            positionMs = positionMs,
            isPlaying = isPlaying,
            anchorMs = anchorMs,
            sentAtMs = sentAtMs,
            type = TYPE_PARTY_STATE,
            id = jamId,
            title = title,
            hostAccountId = hostAccountId,
            hostOnlyControl = hostOnlyControl,
            maxMembers = maxMembers,
            members = members,
            queue = queue,
        )

        fun formatJamCode(jamId: String, hostAccountId: String): String {
            val cleanJam = jamId.trim()
            val cleanHost = hostAccountId.trim()
            return if (cleanHost.isBlank()) cleanJam else "$cleanJam:$cleanHost"
        }

        fun parseJamCode(raw: String): Pair<String, String>? {
            val trimmed = raw.trim()
            if (trimmed.isEmpty()) return null
            val parts = trimmed.split(':', '+', '|', ' ', '\n', limit = 2)
                .map { it.trim() }
                .filter { it.isNotEmpty() }
            if (parts.size != 2) return null
            val jamId = parts[0]
            val accountId = AccountId.fromStringOrNull(parts[1])?.hexString ?: return null
            if (jamId.isEmpty()) return null
            return jamId to accountId
        }

        fun end(jamId: String?, seq: Long = 0L, sentAtMs: Long = 0L): ListenTogetherPayload =
            ListenTogetherPayload(
                seq = seq,
                sentAtMs = sentAtMs,
                type = TYPE_END,
                id = jamId,
            )

        fun parseJamInvite(body: String?): JamInviteMessage? {
            if (body == null || !body.startsWith(PREFIX_JAM1)) return null
            return try {
                val json = jsonFormat.parseToJsonElement(body.removePrefix(PREFIX_JAM1)).jsonObject
                val jamId = json.str("jamId").orEmpty()
                val title = json.str("title").orEmpty()
                val hostAccountId = json.str("hostAccountId").orEmpty()
                val hostName = json.str("hostName").orEmpty()
                val maxMembers = (json.intVal("maxMembers") ?: 5).coerceIn(2, 10)
                if (jamId.isBlank() || title.isBlank()) null
                else JamInviteMessage(
                    jamId = jamId,
                    title = title,
                    hostAccountId = hostAccountId,
                    hostName = hostName,
                    maxMembers = maxMembers,
                )
            } catch (_: Exception) {
                null
            }
        }

        fun parseSongShare(body: String?): SongShareMessage? {
            if (body == null || !body.startsWith(PREFIX_SONG1)) return null
            return try {
                val json = jsonFormat.parseToJsonElement(body.removePrefix(PREFIX_SONG1)).jsonObject
                val mediaId = json.str("mediaId").orEmpty()
                val title = json.str("title").orEmpty()
                val artist = json.str("artist").orEmpty()
                val durationMs = (json.longVal("durationMs") ?: 0L).coerceAtLeast(0L)
                val thumbUrl = json.str("thumbUrl")?.takeIf { it.isNotBlank() }
                if (title.isBlank() && mediaId.isBlank()) {
                    null
                } else {
                    SongShareMessage(
                        mediaId = mediaId,
                        title = title,
                        artist = artist,
                        durationMs = durationMs,
                        thumbUrl = thumbUrl,
                    )
                }
            } catch (_: Exception) {
                null
            }
        }

        fun isHiddenControlMessage(body: String?): Boolean {
            if (body == null) return false
            return body.startsWith(PREFIX_LT1) ||
                body.startsWith(org.thoughtcrime.securesms.pollinate.MessageEditProtocol.PREFIX_EDIT1)
        }

        fun formatFriendlyMessagePreview(body: String?): String? {
            if (body == null) return null
            if (isHiddenControlMessage(body)) return ""
            if (body.startsWith(PREFIX_JAM1)) {
                val invite = parseJamInvite(body)
                return if (invite != null && invite.title.isNotBlank()) "Jam invite" else "Jam invite"
            }
            if (body.startsWith(PREFIX_SONG1)) {
                val song = parseSongShare(body)
                return if (song != null && song.title.isNotBlank()) "Song: ${song.title}" else "Song"
            }
            return null
        }

        fun ping(id: String, t1: Long): ListenTogetherPayload = ListenTogetherPayload(
            type = TYPE_PING,
            id = id,
            t1 = t1,
        )

        fun pong(id: String, t1: Long, t2: Long, t3: Long): ListenTogetherPayload = ListenTogetherPayload(
            type = TYPE_PONG,
            id = id,
            t1 = t1,
            t2 = t2,
            t3 = t3,
        )

        fun testEnd(seq: Long, sentAtMs: Long, sentCounts: Map<String, Int>): ListenTogetherPayload =
            ListenTogetherPayload(
                seq = seq,
                sentAtMs = sentAtMs,
                type = TYPE_TEST_END,
                sentCounts = sentCounts,
            )

        fun testReport(seq: Long, sentAtMs: Long, report: TestReport): ListenTogetherPayload =
            ListenTogetherPayload(
                seq = seq,
                sentAtMs = sentAtMs,
                type = TYPE_TEST_REPORT,
                report = report,
            )

        fun fromJson(jsonStr: String): ListenTogetherPayload? {
            return try {
                val json = jsonFormat.parseToJsonElement(jsonStr).jsonObject
                val type = json.str("type").orEmpty()
                when (type) {
                    TYPE_PING -> ListenTogetherPayload(
                        v = json.intVal("v") ?: 1,
                        type = TYPE_PING,
                        id = json.str("id") ?: return null,
                        t1 = json.longVal("t1") ?: return null,
                    )
                    TYPE_PONG -> ListenTogetherPayload(
                        v = json.intVal("v") ?: 1,
                        type = TYPE_PONG,
                        id = json.str("id") ?: return null,
                        t1 = json.longVal("t1") ?: return null,
                        t2 = json.longVal("t2") ?: return null,
                        t3 = json.longVal("t3") ?: return null,
                    )
                    TYPE_JOIN -> ListenTogetherPayload(
                        v = json.intVal("v") ?: 1,
                        seq = json.longVal("seq") ?: 0L,
                        trackId = json.str("trackId").orEmpty(),
                        positionMs = json.longVal("positionMs") ?: 0L,
                        isPlaying = json.boolVal("isPlaying") ?: false,
                        anchorMs = json.longVal("anchorMs") ?: 0L,
                        sentAtMs = json.longVal("sentAtMs") ?: 0L,
                        type = TYPE_JOIN,
                        id = json.str("id")?.takeIf { it.isNotBlank() },
                        title = json.str("title")?.takeIf { it.isNotBlank() },
                        senderName = json.str("senderName")?.takeIf { it.isNotBlank() },
                    )
                    TYPE_LEAVE -> ListenTogetherPayload(
                        v = json.intVal("v") ?: 1,
                        seq = json.longVal("seq") ?: 0L,
                        sentAtMs = json.longVal("sentAtMs") ?: 0L,
                        type = TYPE_LEAVE,
                        id = json.str("id")?.takeIf { it.isNotBlank() },
                        targetMemberId = json.str("targetMemberId")?.takeIf { it.isNotBlank() },
                    )
                    TYPE_KICK -> ListenTogetherPayload(
                        v = json.intVal("v") ?: 1,
                        seq = json.longVal("seq") ?: 0L,
                        sentAtMs = json.longVal("sentAtMs") ?: 0L,
                        type = TYPE_KICK,
                        id = json.str("id")?.takeIf { it.isNotBlank() },
                        targetMemberId = json.str("targetMemberId")?.takeIf { it.isNotBlank() },
                    )
                    TYPE_CONTROL_POLICY -> ListenTogetherPayload(
                        v = json.intVal("v") ?: 1,
                        seq = json.longVal("seq") ?: 0L,
                        sentAtMs = json.longVal("sentAtMs") ?: 0L,
                        type = TYPE_CONTROL_POLICY,
                        id = json.str("id")?.takeIf { it.isNotBlank() },
                        hostOnlyControl = json.boolVal("hostOnlyControl"),
                        maxMembers = json.intVal("maxMembers"),
                    )
                    TYPE_QUEUE_UPDATE -> ListenTogetherPayload(
                        v = json.intVal("v") ?: 1,
                        seq = json.longVal("seq") ?: 0L,
                        sentAtMs = json.longVal("sentAtMs") ?: 0L,
                        type = TYPE_QUEUE_UPDATE,
                        id = json.str("id")?.takeIf { it.isNotBlank() },
                        queue = json.objVal("queue")?.let {
                            runCatching { jsonFormat.decodeFromJsonElement(PartyQueue.serializer(), it) }.getOrNull()
                        },
                    )
                    TYPE_PARTY_STATE -> ListenTogetherPayload(
                        v = json.intVal("v") ?: 1,
                        seq = json.longVal("seq") ?: 0L,
                        trackId = json.str("trackId").orEmpty(),
                        positionMs = json.longVal("positionMs") ?: 0L,
                        isPlaying = json.boolVal("isPlaying") ?: false,
                        anchorMs = json.longVal("anchorMs") ?: 0L,
                        sentAtMs = json.longVal("sentAtMs") ?: 0L,
                        type = TYPE_PARTY_STATE,
                        id = json.str("id")?.takeIf { it.isNotBlank() },
                        title = json.str("title")?.takeIf { it.isNotBlank() },
                        hostAccountId = json.str("hostAccountId")?.takeIf { it.isNotBlank() },
                        hostOnlyControl = json.boolVal("hostOnlyControl"),
                        maxMembers = json.intVal("maxMembers"),
                        members = json.arrVal("members")?.mapNotNull { el ->
                            runCatching { jsonFormat.decodeFromJsonElement(PartyMember.serializer(), el) }.getOrNull()
                        },
                        queue = json.objVal("queue")?.let {
                            runCatching { jsonFormat.decodeFromJsonElement(PartyQueue.serializer(), it) }.getOrNull()
                        },
                    )
                    TYPE_END -> ListenTogetherPayload(
                        v = json.intVal("v") ?: 1,
                        seq = json.longVal("seq") ?: 0L,
                        sentAtMs = json.longVal("sentAtMs") ?: 0L,
                        type = TYPE_END,
                        id = json.str("id")?.takeIf { it.isNotBlank() },
                    )
                    TYPE_NEXT_TRACK -> ListenTogetherPayload(
                        v = json.intVal("v") ?: 1,
                        seq = json.longVal("seq") ?: 0L,
                        trackId = json.str("trackId") ?: return null,
                        sentAtMs = json.longVal("sentAtMs") ?: 0L,
                        type = TYPE_NEXT_TRACK,
                        id = json.str("id")?.takeIf { it.isNotBlank() },
                    )
                    TYPE_TEST_END -> {
                        val counts = mutableMapOf<String, Int>()
                        json.objVal("sentCounts")?.forEach { (k, v) ->
                            counts[k] = v.jsonPrimitive.intOrNull ?: 0
                        }
                        ListenTogetherPayload(
                            v = json.intVal("v") ?: 1,
                            seq = json.longVal("seq") ?: 0L,
                            sentAtMs = json.longVal("sentAtMs") ?: 0L,
                            type = TYPE_TEST_END,
                            sentCounts = counts,
                        )
                    }
                    TYPE_TEST_REPORT -> {
                        val rObj = json.objVal("report")
                        val recvCounts = mutableMapOf<String, Int>()
                        rObj?.objVal("recvCounts")?.forEach { (k, v) ->
                            recvCounts[k] = v.jsonPrimitive.intOrNull ?: 0
                        }
                        val report = TestReport(
                            recvCounts = recvCounts,
                            staleIgnored = rObj?.intVal("staleIgnored") ?: 0,
                            screenOnRecv = rObj?.intVal("screenOnRecv") ?: 0,
                            screenOffRecv = rObj?.intVal("screenOffRecv") ?: 0,
                            latenciesMs = rObj?.arrVal("latenciesMs").toLongList(),
                            heartbeatDriftsMs = rObj?.arrVal("heartbeatDriftsMs").toLongList(),
                            hardSeeksAfterPlay = rObj?.intVal("hardSeeksAfterPlay") ?: 0,
                            resumedAfter45sPause = rObj?.boolVal("resumedAfter45sPause") ?: false,
                            notifMode = rObj?.str("notifMode"),
                            jamServiceRunning = rObj?.boolVal("jamServiceRunning"),
                            batteryOptIgnored = rObj?.boolVal("batteryOptIgnored"),
                        )
                        ListenTogetherPayload(
                            v = json.intVal("v") ?: 1,
                            seq = json.longVal("seq") ?: 0L,
                            sentAtMs = json.longVal("sentAtMs") ?: 0L,
                            type = TYPE_TEST_REPORT,
                            report = report,
                        )
                    }
                    else -> ListenTogetherPayload(
                        v = json.intVal("v") ?: 1,
                        seq = json.longVal("seq") ?: 0L,
                        trackId = json.str("trackId") ?: return null,
                        positionMs = json.longVal("positionMs") ?: return null,
                        isPlaying = json.boolVal("isPlaying") ?: return null,
                        anchorMs = json.longVal("anchorMs") ?: return null,
                        sentAtMs = json.longVal("sentAtMs") ?: return null,
                        startAtMs = json.longVal("startAtMs"),
                        type = if (type.isNotEmpty()) type else if (json.boolVal("isPlaying") == true) "PLAY" else "PAUSE",
                    )
                }
            } catch (e: Exception) {
                null
            }
        }
    }
}
