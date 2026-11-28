package org.thoughtcrime.securesms.listentogether

import com.music.bitchord.data.listentogether.PartyMember
import com.music.bitchord.data.listentogether.PartyQueue
import com.music.bitchord.data.listentogether.PartyTrack
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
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

    @Test
    fun jamInviteAndSongShareWireParsingAndFriendlyPreviews() {
        val jam = ListenTogetherPayload.JamInviteMessage(jamId = "JAM842", title = "Late Night Mix")
        val jamWire = jam.toWireMessage()
        assertEquals(true, jamWire.startsWith(ListenTogetherPayload.PREFIX_JAM1))
        val parsedJam = ListenTogetherPayload.parseJamInvite(jamWire)
        assertEquals(jam, parsedJam)
        assertEquals("Jam invite", ListenTogetherPayload.formatFriendlyMessagePreview(jamWire))
        assertNull(ListenTogetherPayload.parseJamInvite("plain text"))
        assertNull(ListenTogetherPayload.parseJamInvite("${ListenTogetherPayload.PREFIX_JAM1}{bad"))

        val song = ListenTogetherPayload.SongShareMessage(
            mediaId = "dQw4w9WgXcQ",
            title = "After Hours",
            artist = "The Weeknd",
            durationMs = 361_000L,
            thumbUrl = "https://example.com/art.jpg",
        )
        val songWire = song.toWireMessage()
        assertEquals(true, songWire.startsWith(ListenTogetherPayload.PREFIX_SONG1))
        val parsedSong = ListenTogetherPayload.parseSongShare(songWire)
        assertEquals(song, parsedSong)
        assertEquals("Song: After Hours", ListenTogetherPayload.formatFriendlyMessagePreview(songWire))
        assertNull(ListenTogetherPayload.parseSongShare("plain text"))

        val join = ListenTogetherPayload.join(
            jamId = "JAM842",
            title = "Late Night Mix",
            seq = 1_700_000_000_001L,
            trackId = "dQw4w9WgXcQ",
            positionMs = 12_345L,
            isPlaying = true,
            anchorMs = 1_700_000_000_000L,
            sentAtMs = 1_700_000_000_001L,
        )
        assertEquals(join, ListenTogetherPayload.fromJson(join.toJson()))
        assertEquals("", ListenTogetherPayload.formatFriendlyMessagePreview(ListenTogetherPayload.PREFIX_LT1 + join.toJson()))
        assertEquals(true, ListenTogetherPayload.isHiddenControlMessage(ListenTogetherPayload.PREFIX_LT1 + join.toJson()))
        assertEquals(true, ListenTogetherPayload.isHiddenControlMessage("\u2063EDIT1:{\"target\":\"sms:1\",\"body\":\"hi\"}"))
        assertEquals(false, ListenTogetherPayload.isHiddenControlMessage(jamWire))
        assertEquals(false, ListenTogetherPayload.isHiddenControlMessage(songWire))
        assertEquals("Jam invite", ListenTogetherPayload.formatFriendlyMessagePreview("${ListenTogetherPayload.PREFIX_JAM1}{malformed"))
        assertEquals("Song", ListenTogetherPayload.formatFriendlyMessagePreview("${ListenTogetherPayload.PREFIX_SONG1}{malformed"))
    }

    @Test
    fun partyRolesQueuePolicyKickLeaveAndCodeRoundTrip() {
        val hostId = "05" + "a".repeat(64)
        val guestId = "05" + "b".repeat(64)
        val formatted = ListenTogetherPayload.formatJamCode("JAM901", hostId)
        assertEquals("JAM901:$hostId", formatted)
        assertEquals("JAM901" to hostId, ListenTogetherPayload.parseJamCode(formatted))
        assertNull(ListenTogetherPayload.parseJamCode("not-a-valid-code"))

        val members = listOf(
            PartyMember(memberId = hostId, userId = hostId, displayName = "Host", isHost = true, connected = true),
            PartyMember(memberId = guestId, userId = guestId, displayName = "Guest", isHost = false, connected = true),
        )
        val queue = PartyQueue(
            seq = 10L,
            index = 0,
            items = listOf(PartyTrack(videoId = "trk1", title = "Song One", artist = "Artist One", durationMs = 200_000L)),
        )

        val partyState = ListenTogetherPayload.partyState(
            jamId = "JAM901",
            title = "Evening Mix",
            hostAccountId = hostId,
            hostOnlyControl = true,
            maxMembers = 6,
            members = members,
            queue = queue,
            trackId = "trk1",
            positionMs = 45_000L,
            isPlaying = true,
            anchorMs = 1_700_000_000_000L,
            seq = 11L,
            sentAtMs = 1_700_000_000_001L,
        )
        assertEquals(partyState, ListenTogetherPayload.fromJson(partyState.toJson()))

        val policy = ListenTogetherPayload.controlPolicy(jamId = "JAM901", hostOnlyControl = true, maxMembers = 6, seq = 12L, sentAtMs = 13L)
        assertEquals(policy, ListenTogetherPayload.fromJson(policy.toJson()))

        val queueUpdate = ListenTogetherPayload.queueUpdate(jamId = "JAM901", queue = queue, seq = 14L, sentAtMs = 15L)
        assertEquals(queueUpdate, ListenTogetherPayload.fromJson(queueUpdate.toJson()))

        val kick = ListenTogetherPayload.kick(jamId = "JAM901", targetMemberId = guestId, seq = 16L, sentAtMs = 17L)
        assertEquals(kick, ListenTogetherPayload.fromJson(kick.toJson()))

        val leave = ListenTogetherPayload.leave(jamId = "JAM901", memberId = guestId, seq = 18L, sentAtMs = 19L)
        assertEquals(leave, ListenTogetherPayload.fromJson(leave.toJson()))
    }
}
