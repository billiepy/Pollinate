package org.thoughtcrime.securesms.listentogether

import org.json.JSONObject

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
) {
    fun toJson(): String {
        val json = JSONObject()
        json.put("v", v)
        json.put("type", type)
        when (type) {
            TYPE_PING -> {
                json.put("id", id)
                json.put("t1", t1)
            }
            TYPE_PONG -> {
                json.put("id", id)
                json.put("t1", t1)
                json.put("t2", t2)
                json.put("t3", t3)
            }
            TYPE_TEST_END -> {
                json.put("seq", seq)
                json.put("sentAtMs", sentAtMs)
                val countsObj = JSONObject()
                sentCounts?.forEach { (k, count) -> countsObj.put(k, count) }
                json.put("sentCounts", countsObj)
            }
            else -> {
                json.put("seq", seq)
                json.put("trackId", trackId)
                json.put("positionMs", positionMs)
                json.put("isPlaying", isPlaying)
                json.put("anchorMs", anchorMs)
                json.put("sentAtMs", sentAtMs)
            }
        }
        return json.toString()
    }

    companion object {
        const val TYPE_PING = "PING"
        const val TYPE_PONG = "PONG"
        const val TYPE_TEST_END = "TEST_END"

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

        fun fromJson(jsonStr: String): ListenTogetherPayload? {
            return try {
                val json = JSONObject(jsonStr)
                val type = json.optString("type", "")
                when (type) {
                    TYPE_PING -> ListenTogetherPayload(
                        v = json.optInt("v", 1),
                        type = TYPE_PING,
                        id = json.getString("id"),
                        t1 = json.getLong("t1"),
                    )
                    TYPE_PONG -> ListenTogetherPayload(
                        v = json.optInt("v", 1),
                        type = TYPE_PONG,
                        id = json.getString("id"),
                        t1 = json.getLong("t1"),
                        t2 = json.getLong("t2"),
                        t3 = json.getLong("t3"),
                    )
                    TYPE_TEST_END -> {
                        val counts = mutableMapOf<String, Int>()
                        val obj = json.optJSONObject("sentCounts")
                        if (obj != null) {
                            val keys = obj.keys()
                            while (keys.hasNext()) {
                                val k = keys.next()
                                counts[k] = obj.optInt(k, 0)
                            }
                        }
                        ListenTogetherPayload(
                            v = json.optInt("v", 1),
                            seq = json.optLong("seq", 0L),
                            sentAtMs = json.optLong("sentAtMs", 0L),
                            type = TYPE_TEST_END,
                            sentCounts = counts,
                        )
                    }
                    else -> ListenTogetherPayload(
                        v = json.optInt("v", 1),
                        seq = json.optLong("seq", 0L),
                        trackId = json.getString("trackId"),
                        positionMs = json.getLong("positionMs"),
                        isPlaying = json.getBoolean("isPlaying"),
                        anchorMs = json.getLong("anchorMs"),
                        sentAtMs = json.getLong("sentAtMs"),
                        type = if (type.isNotEmpty()) type else if (json.optBoolean("isPlaying", false)) "PLAY" else "PAUSE",
                    )
                }
            } catch (e: Exception) {
                null
            }
        }
    }
}
