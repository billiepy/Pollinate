package org.thoughtcrime.securesms.listentogether

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class ListenTogetherPayloadTest {

    @Test
    fun pingPongJsonRoundTrip() {
        val ping = ListenTogetherPayload.ping(id = "abc-1", t1 = 1_700_000_000_123L)
        val parsedPing = ListenTogetherPayload.fromJson(ping.toJson())
        assertNotNull(parsedPing)
        assertEquals(ListenTogetherPayload.TYPE_PING, parsedPing?.type)
        assertEquals("abc-1", parsedPing?.id)
        assertEquals(1_700_000_000_123L, parsedPing?.t1)

        val pong = ListenTogetherPayload.pong(
            id = "abc-1",
            t1 = 1_700_000_000_123L,
            t2 = 1_700_000_005_400L,
            t3 = 1_700_000_005_450L,
        )
        val parsedPong = ListenTogetherPayload.fromJson(pong.toJson())
        assertNotNull(parsedPong)
        assertEquals(ListenTogetherPayload.TYPE_PONG, parsedPong?.type)
        assertEquals("abc-1", parsedPong?.id)
        assertEquals(1_700_000_000_123L, parsedPong?.t1)
        assertEquals(1_700_000_005_400L, parsedPong?.t2)
        assertEquals(1_700_000_005_450L, parsedPong?.t3)
    }

    @Test
    fun syncPayloadJsonRoundTrip() {
        val play = ListenTogetherPayload(
            v = 1,
            seq = 42L,
            trackId = "song.mp3_1234",
            positionMs = 15_000L,
            isPlaying = true,
            anchorMs = 1_700_000_000_000L,
            sentAtMs = 1_700_000_000_000L,
            type = "PLAY",
        )
        val parsed = ListenTogetherPayload.fromJson(play.toJson())
        assertEquals(play, parsed)
    }

    @Test
    fun testEndJsonRoundTrip() {
        val counts = mapOf("PLAY" to 11, "PAUSE" to 11, "SEEK" to 5, "HEARTBEAT" to 12)
        val end = ListenTogetherPayload.testEnd(seq = 99L, sentAtMs = 1_700_000_000_999L, sentCounts = counts)
        val parsed = ListenTogetherPayload.fromJson(end.toJson())
        assertEquals(end, parsed)
    }

    @Test
    fun testReportJsonRoundTrip() {
        val report = ListenTogetherPayload.TestReport(
            recvCounts = mapOf("PLAY" to 11, "PAUSE" to 10, "SEEK" to 5, "HEARTBEAT" to 3),
            staleIgnored = 1,
            screenOnRecv = 20,
            screenOffRecv = 9,
            latenciesMs = listOf(120L, 250L, 480L),
            heartbeatDriftsMs = listOf(45L, 90L),
            hardSeeksAfterPlay = 2,
            resumedAfter45sPause = true,
            notifMode = "Slow",
            jamServiceRunning = true,
            batteryOptIgnored = false,
        )
        val payload = ListenTogetherPayload.testReport(seq = 100L, sentAtMs = 1_700_000_010_000L, report = report)
        val parsed = ListenTogetherPayload.fromJson(payload.toJson())
        assertEquals(payload, parsed)
    }
}
