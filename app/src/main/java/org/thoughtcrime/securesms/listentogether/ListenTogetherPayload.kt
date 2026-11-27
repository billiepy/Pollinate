package org.thoughtcrime.securesms.listentogether

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put

data class ListenTogetherPayload(
    val v: Int = 1,
    val seq: Long = 0L,
    val trackId: String = "",
    val positionMs: Long = 0L,
    val isPlaying: Boolean = false,
    val anchorMs: Long = 0L,
    val sentAtMs: Long = 0L,
    val type: String = "SYNC",
    val id: String? = null,
    val t1: Long? = null,
    val t2: Long? = null,
    val t3: Long? = null,
    val sentCounts: Map<String, Int>? = null,
    val report: TestReport? = null,
    val title: String? = null,
) {
    data class JamInviteMessage(
        val jamId: String,
        val title: String,
    ) {
        fun toWireMessage(): String {
            val json = buildJsonObject {
                put("jamId", jamId)
                put("title", title)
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
                TYPE_JOIN -> {
                    id?.let { put("id", it) }
                    if (!title.isNullOrBlank()) put("title", title)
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
        )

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
                if (jamId.isBlank() || title.isBlank()) null else JamInviteMessage(jamId = jamId, title = title)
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

        fun formatFriendlyMessagePreview(body: String?): String? {
            if (body == null) return null
            if (body.startsWith(PREFIX_LT1)) return ""
            parseJamInvite(body)?.let { return "Jam invite" }
            parseSongShare(body)?.let { song ->
                return if (song.title.isNotBlank()) "Song: ${song.title}" else "Song"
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
                    )
                    TYPE_END -> ListenTogetherPayload(
                        v = json.intVal("v") ?: 1,
                        seq = json.longVal("seq") ?: 0L,
                        sentAtMs = json.longVal("sentAtMs") ?: 0L,
                        type = TYPE_END,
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
                        type = if (type.isNotEmpty()) type else if (json.boolVal("isPlaying") == true) "PLAY" else "PAUSE",
                    )
                }
            } catch (e: Exception) {
                null
            }
        }
    }
}
