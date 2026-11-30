package org.thoughtcrime.securesms.listentogether

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.random.Random

@OptIn(ExperimentalCoroutinesApi::class)
class ListenTogetherSyncTest {

    private class FakePlayer(
        private val nowElapsed: () -> Long,
        override val durationMs: Long = 300_000L,
        readyInitially: Boolean = true,
    ) : ListenTogetherSyncEngine.PlayerAdapter {
        var onIsPlayingChanged: ((Boolean) -> Unit)? = null

        override var isReady: Boolean = readyInitially
            private set
        override var playWhenReady: Boolean = false
            private set
        override val isPlaying: Boolean
            get() = isReady && playWhenReady

        private var anchorPosMs: Long = 0L
        private var anchorElapsedMs: Long = 0L

        override var playbackSpeed: Float = 1.0f
            private set

        override val currentPositionMs: Long
            get() {
                val raw = if (isPlaying) {
                    val elapsed = (nowElapsed() - anchorElapsedMs).coerceAtLeast(0L)
                    anchorPosMs + (elapsed * playbackSpeed).toLong()
                } else {
                    anchorPosMs
                }
                return raw.coerceIn(0L, durationMs)
            }

        private fun snapshot() {
            anchorPosMs = currentPositionMs
            anchorElapsedMs = nowElapsed()
        }

        override fun play() {
            if (playWhenReady) return
            snapshot()
            playWhenReady = true
            if (isReady) onIsPlayingChanged?.invoke(true)
        }

        override fun pause() {
            if (!playWhenReady) return
            snapshot()
            playWhenReady = false
            if (isReady) onIsPlayingChanged?.invoke(false)
        }

        override fun seekTo(positionMs: Long) {
            anchorPosMs = positionMs.coerceIn(0L, durationMs)
            anchorElapsedMs = nowElapsed()
        }

        override fun setPlaybackSpeed(speed: Float) {
            snapshot()
            playbackSpeed = speed
        }
    }

    private class PhoneHarness(
        val id: String,
        private val scope: TestScope,
        private val dispatcher: TestDispatcher,
        var clockOffsetMs: Long = 0L,
        var failWithClockOutOfSyncCount: Int = 0,
        private val transport: FakeTransport,
        val isHost: Boolean = true,
        durationMs: Long = 300_000L,
        var currentTrackId: String = "track_test_123",
        var nextTrackId: String? = null,
    ) {
        val logs = mutableListOf<String>()
        val sentPayloads = mutableListOf<ListenTogetherPayload>()
        val announcedNextTracks = mutableListOf<String>()
        var waitingForNextTrack: Boolean = false
        var resyncCalls = 0
        var onResync: (() -> Unit)? = null

        val player = FakePlayer(nowElapsed = { scope.testScheduler.currentTime }, durationMs = durationMs)

        val engine = ListenTogetherSyncEngine(
            scope = scope,
            ioDispatcher = dispatcher,
            mainDispatcher = dispatcher,
            clockNowMs = { 1_700_000_000_000L + scope.testScheduler.currentTime + clockOffsetMs },
            elapsedRealtimeMs = { scope.testScheduler.currentTime },
            resyncClock = {
                resyncCalls++
                onResync?.invoke()
                true
            },
            getSenderId = { id },
            getTrackId = { currentTrackId },
            canSend = { true },
            sendTransport = { payload ->
                if (failWithClockOutOfSyncCount > 0) {
                    failWithClockOutOfSyncCount--
                    throw RuntimeException("Clock out of sync")
                }
                sentPayloads.add(payload)
                transport.deliver(id, payload)
            },
            onLog = { line -> logs.add(line) },
            onRemoteTrackChanged = { trackId ->
                currentTrackId = trackId
                player.seekTo(0L)
                onRemoteTrackReady?.invoke()
            },
            isHost = { isHost },
            getNextTrackId = { nextTrackId },
            onNextTrackAnnounced = { trackId -> announcedNextTracks.add(trackId) },
            onWaitingForNextTrack = { waiting -> waitingForNextTrack = waiting },
            onHostTrackEnded = { nextId ->
                currentTrackId = nextId
                player.seekTo(0L)
            },
        )
        var onRemoteTrackReady: (() -> Unit)? = null

        init {
            player.onIsPlayingChanged = { playing -> engine.onPlaybackStateChanged(playing) }
            engine.attachPlayer(player)
        }

        fun tapPlay() {
            player.play()
            engine.onUserPlay(player.currentPositionMs)
        }

        fun tapPause() {
            player.pause()
            engine.onUserPause(player.currentPositionMs)
        }

        fun tapSeek(targetMs: Long) {
            player.seekTo(targetMs)
            engine.onUserSeek(targetMs)
        }

        fun shutdown() {
            engine.detachPlayer(player)
        }
    }

    private class FakeTransport(
        private val scope: TestScope,
        private val random: Random,
        private val forceNoDrop: Boolean = false,
        private val forceDelay35sOnPredicate: ((String, ListenTogetherPayload) -> Boolean)? = null,
    ) {
        var peerA: PhoneHarness? = null
        var peerB: PhoneHarness? = null
        private var injected35sDelay = forceDelay35sOnPredicate != null
        var droppedCount = 0
        var deliveredCount = 0

        fun deliver(senderId: String, payload: ListenTogetherPayload) {
            val target = if (senderId == "A") peerB else peerA
            if (target == null) return

            if (!forceNoDrop && random.nextDouble() < 0.03) {
                droppedCount++
                return
            }

            val delayMs = when {
                forceDelay35sOnPredicate?.invoke(senderId, payload) == true -> 35_000L
                !injected35sDelay && random.nextDouble() < 0.08 -> {
                    injected35sDelay = true
                    35_000L
                }
                else -> 300L + random.nextInt(2701) // 300..3000ms, causes natural reordering
            }

            scope.launch {
                kotlinx.coroutines.delay(delayMs)
                deliveredCount++
                target.engine.onEventReceived(sender = senderId, payload = payload)
            }
        }
    }

    private fun runSeeded(
        seeds: List<Long>,
        scenarioName: String,
        block: (seed: Long) -> Unit,
    ) {
        for (seed in seeds) {
            try {
                block(seed)
            } catch (t: Throwable) {
                println("FAIL [$scenarioName] seed=$seed -> ${t.message}")
                throw AssertionError("FAIL [$scenarioName] seed=$seed: ${t.message}", t)
            }
        }
        println("PASS [$scenarioName] (${seeds.size} seeds)")
    }

    @Test
    fun scenario1_50RapidPlayPauseTapsFromA() {
        val seeds = (1L..25L).toList()
        runSeeded(seeds, "Scenario 1: 50 rapid play/pause taps from A") { seed ->
            val dispatcher = StandardTestDispatcher()
            val scope = TestScope(dispatcher)
            scope.runTest {
                val rng = Random(seed)
                val transport = FakeTransport(scope, rng)
                val phoneA = PhoneHarness("A", scope, dispatcher, transport = transport)
                val phoneB = PhoneHarness("B", scope, dispatcher, transport = transport)
                transport.peerA = phoneA
                transport.peerB = phoneB

                // 50 rapid play/pause taps (10-60ms apart)
                var playNext = true
                repeat(50) {
                    if (playNext) phoneA.tapPlay() else phoneA.tapPause()
                    playNext = !playNext
                    advanceTimeBy(10L + rng.nextInt(51))
                    runCurrent()
                }
                // End on a PLAY so even if 3% drop hits the coalesced action, heartbeat recovers,
                // OR wait: let's test ending on Play (taps 1..49 alternated, tap 50 is Pause -> wait 300ms;
                // let's assert coalescing kept sent non-heartbeat messages tiny!)
                val nonHeartbeatSent = phoneA.sentPayloads.count { it.type != "HEARTBEAT" }
                assertTrue(
                    "Expected coalescing to reduce 50 taps to <= 2 sent messages, got $nonHeartbeatSent",
                    nonHeartbeatSent <= 2
                )

                // Advance past coalescing + 35s delayed delivery + heartbeat recovery
                advanceTimeBy(50_000L)
                runCurrent()

                // Both phones' latestState must agree if A ended playing (heartbeat ensures convergence)
                // If A ended paused and that single PAUSE wasn't dropped, B must also be paused.
                if (phoneA.player.isPlaying) {
                    assertTrue("B should be playing when A ended playing", phoneB.player.isPlaying)
                } else if (transport.droppedCount == 0) {
                    assertFalse("B should be paused when A ended paused without drop", phoneB.player.isPlaying)
                }

                // Verify seq is strictly increasing on A
                val seqs = phoneA.sentPayloads.map { it.seq }
                assertEquals(seqs, seqs.sorted().distinct())

                phoneA.shutdown()
                phoneB.shutdown()
            }
        }
    }

    @Test
    fun scenario2_scrubSeekFromAWhilePlaying_bKeepsPlayingAndLandsWithin500ms() {
        val seeds = (101L..125L).toList()
        runSeeded(seeds, "Scenario 2: Scrub SEEK from A while playing") { seed ->
            val dispatcher = StandardTestDispatcher()
            val scope = TestScope(dispatcher)
            scope.runTest {
                val rng = Random(seed)
                val transport = FakeTransport(scope, rng)
                val phoneA = PhoneHarness("A", scope, dispatcher, transport = transport)
                val phoneB = PhoneHarness("B", scope, dispatcher, transport = transport)
                transport.peerA = phoneA
                transport.peerB = phoneB

                // Start playing and let both converge
                phoneA.tapPlay()
                advanceTimeBy(15_000L)
                runCurrent()

                // Scrub (rapid seeks while playing, ending at 120_000ms)
                phoneA.tapSeek(45_000L)
                advanceTimeBy(80L)
                runCurrent()
                phoneA.tapSeek(90_000L)
                advanceTimeBy(80L)
                runCurrent()
                phoneA.tapSeek(120_000L)

                // Wait enough time for coalescing, any 35s delay, and heartbeats to settle
                advanceTimeBy(50_000L)
                runCurrent()

                assertTrue("A should still be playing after scrub", phoneA.player.isPlaying)
                assertTrue("B should keep playing after scrub", phoneB.player.isPlaying)
                val diff = abs(phoneA.player.currentPositionMs - phoneB.player.currentPositionMs)
                assertTrue("Expected B within 500ms of A, diff=${diff}ms", diff <= 500L)

                phoneA.shutdown()
                phoneB.shutdown()
            }
        }
    }

    @Test
    fun scenario3_aSeeksThenOlderHeartbeatArrivesLate_bIgnoresIt() {
        val seeds = (201L..225L).toList()
        runSeeded(seeds, "Scenario 3: Older heartbeat arrives late after SEEK") { seed ->
            val dispatcher = StandardTestDispatcher()
            val scope = TestScope(dispatcher)
            scope.runTest {
                val rng = Random(seed)
                var delayedOldHeartbeatSeq: Long? = null
                val transport = FakeTransport(
                    scope = scope,
                    random = rng,
                    forceNoDrop = true,
                    forceDelay35sOnPredicate = { sender, payload ->
                        if (sender == "A" && payload.type == "HEARTBEAT" && delayedOldHeartbeatSeq == null) {
                            delayedOldHeartbeatSeq = payload.seq
                            true
                        } else {
                            false
                        }
                    },
                )
                val phoneA = PhoneHarness("A", scope, dispatcher, transport = transport)
                val phoneB = PhoneHarness("B", scope, dispatcher, transport = transport)
                transport.peerA = phoneA
                transport.peerB = phoneB

                phoneA.tapPlay()
                // Advance 11s so A sends its first HEARTBEAT (which transport delays by 35s!)
                advanceTimeBy(11_000L)
                runCurrent()

                // A now seeks far forward to 200_000ms
                phoneA.tapSeek(200_000L)
                advanceTimeBy(5_000L)
                runCurrent()

                // B should have applied SEEK and be around ~205_000ms
                assertTrue("B should be past 200_000ms after seek", phoneB.player.currentPositionMs >= 200_000L)

                // Advance past 35s so the old HEARTBEAT (from pos ~10_000ms) arrives AFTER the SEEK
                advanceTimeBy(35_000L)
                runCurrent()

                val oldSeq = delayedOldHeartbeatSeq ?: error("Expected a heartbeat to be delayed")
                val ignoredOldHb = phoneB.logs.any {
                    it.contains("Recv: HEARTBEAT (STALE/DUP) | seq=$oldSeq") &&
                        it.contains("ignored (older than local/remote state)")
                }
                assertTrue("B must log ignoring old heartbeat seq=$oldSeq", ignoredOldHb)
                assertTrue(
                    "B position must not jump back to old heartbeat (pos=${phoneB.player.currentPositionMs})",
                    phoneB.player.currentPositionMs >= 200_000L
                )

                phoneA.shutdown()
                phoneB.shutdown()
            }
        }
    }

    @Test
    fun scenario4_aPausesAndWaits60s_bNeverResumesFromHeartbeat() {
        val seeds = (301L..325L).toList()
        runSeeded(seeds, "Scenario 4: A pauses and waits 60s") { seed ->
            val dispatcher = StandardTestDispatcher()
            val scope = TestScope(dispatcher)
            scope.runTest {
                val rng = Random(seed)
                val transport = FakeTransport(
                    scope = scope,
                    random = rng,
                    forceNoDrop = true,
                    forceDelay35sOnPredicate = { sender, payload ->
                        sender == "A" && payload.type == "HEARTBEAT"
                    },
                )
                val phoneA = PhoneHarness("A", scope, dispatcher, transport = transport)
                val phoneB = PhoneHarness("B", scope, dispatcher, transport = transport)
                transport.peerA = phoneA
                transport.peerB = phoneB

                phoneA.tapPlay()
                advanceTimeBy(12_000L) // A sends PLAY and a HEARTBEAT (which gets delayed 35s)
                runCurrent()
                assertTrue(phoneB.player.isPlaying)

                // A pauses
                phoneA.tapPause()
                // Wait 60s; the delayed HEARTBEAT will arrive at ~47s (during the 60s window!)
                advanceTimeBy(60_000L)
                runCurrent()

                assertFalse("A must remain paused", phoneA.player.isPlaying)
                assertFalse("B must pause and never resume from delayed heartbeat", phoneB.player.isPlaying)
                assertFalse("B must not be heartbeat owner", phoneB.engine.isHeartbeatOwner)
                assertTrue("B must send zero heartbeats", phoneB.sentPayloads.none { it.type == "HEARTBEAT" })

                phoneA.shutdown()
                phoneB.shutdown()
            }
        }
    }

    @Test
    fun scenario5_bothPhonesActWithin200ms_bothEndInSameState() {
        val seeds = (401L..430L).toList()
        runSeeded(seeds, "Scenario 5: Both phones act within 200ms") { seed ->
            val dispatcher = StandardTestDispatcher()
            val scope = TestScope(dispatcher)
            scope.runTest {
                val rng = Random(seed)
                // Use no drop here so the two competing final messages aren't silently lost by 3% drop,
                // while keeping 300-3000ms random delay, reordering, and 35s outlier delay!
                val transport = FakeTransport(scope, rng, forceNoDrop = true)
                val phoneA = PhoneHarness("A", scope, dispatcher, transport = transport)
                val phoneB = PhoneHarness("B", scope, dispatcher, transport = transport)
                transport.peerA = phoneA
                transport.peerB = phoneB

                // Start playing together
                phoneA.tapPlay()
                advanceTimeBy(5_000L)
                runCurrent()

                // Now both phones act within 200ms of each other (e.g. A seeks/plays, B pauses or seeks)
                val gapMs = rng.nextInt(201).toLong()
                if (rng.nextBoolean()) {
                    phoneA.tapSeek(80_000L)
                } else {
                    phoneA.tapPause()
                }
                advanceTimeBy(gapMs)
                runCurrent()
                if (rng.nextBoolean()) {
                    phoneB.tapSeek(150_000L)
                } else {
                    phoneB.tapPause()
                }

                // Wait for all coalescing, 35s delayed packets, and convergence
                advanceTimeBy(55_000L)
                runCurrent()

                assertEquals(
                    "Both phones must agree on playing/paused state",
                    phoneA.player.isPlaying,
                    phoneB.player.isPlaying
                )
                val posDiff = abs(phoneA.player.currentPositionMs - phoneB.player.currentPositionMs)
                assertTrue(
                    "Both phones must converge to same position (diff=${posDiff}ms, A=${phoneA.player.currentPositionMs}, B=${phoneB.player.currentPositionMs})",
                    posDiff <= 500L
                )

                // Sub-case: A is rate-limited (taps at +0ms -> sends +300ms, taps PLAY at +250ms -> rate-limited to +800ms),
                // while B taps PAUSE at +100ms (sends +400ms, arrives at A at +700ms while A still has pending PLAY).
                // Both phones MUST end in the same state!
                phoneA.tapPause()
                advanceTimeBy(5_000L)
                runCurrent()
                phoneA.tapSeek(20_000L) // t=0 -> sends at t=300ms
                advanceTimeBy(150L)
                runCurrent()
                phoneB.tapPause() // t=150ms (within 150ms of A) -> sends at t=450ms
                advanceTimeBy(180L)
                runCurrent()
                phoneA.tapPlay() // t=330ms (within 180ms of B) -> rate-limited to t=800ms!
                advanceTimeBy(55_000L)
                runCurrent()

                assertEquals(
                    "Rate-limited concurrent act: both phones must end in same playing/paused state",
                    phoneA.player.isPlaying,
                    phoneB.player.isPlaying
                )

                phoneA.shutdown()
                phoneB.shutdown()
            }
        }
    }

    @Test
    fun scenario6_sendFailureClockOutOfSync_retrySendsLatestState() {
        val seeds = (501L..510L).toList()
        runSeeded(seeds, "Scenario 6: Clock out of sync retry sends latest state") { seed ->
            val dispatcher = StandardTestDispatcher()
            val scope = TestScope(dispatcher)
            scope.runTest {
                val rng = Random(seed)
                val transport = FakeTransport(scope, rng, forceNoDrop = true)
                val phoneA = PhoneHarness(
                    id = "A",
                    scope = scope,
                    dispatcher = dispatcher,
                    clockOffsetMs = 15_000L, // Initially 15s out of sync
                    transport = transport,
                )
                val phoneB = PhoneHarness("B", scope, dispatcher, transport = transport)
                transport.peerA = phoneA
                transport.peerB = phoneB

                // Resync fixes clock offset back to 0ms
                phoneA.onResync = { phoneA.clockOffsetMs = 0L }

                // Case 6a: Initial PLAY fails twice with "Clock out of sync"; retry resyncs and sends fresh sentAt + current pos
                phoneA.failWithClockOutOfSyncCount = 2
                phoneA.tapPlay()

                // 300ms coalesce + 1s retry1 (fails) + 1s retry2 (succeeds)
                advanceTimeBy(3_000L)
                runCurrent()

                assertTrue("resyncClock should be called on retry", phoneA.resyncCalls >= 2)
                assertEquals("One successful send after 2 failures", 1, phoneA.sentPayloads.size)
                val retriedPayload = phoneA.sentPayloads.single()
                val expectedSyncedSentAt = 1_700_000_000_000L + 2_300L
                assertEquals(
                    "Retry must use fresh resynced sentAt",
                    expectedSyncedSentAt,
                    retriedPayload.sentAtMs
                )
                assertTrue(
                    "Retry must refresh anchorMs alongside resynced sentAt",
                    retriedPayload.anchorMs == retriedPayload.sentAtMs
                )

                // Case 6b: Initial SEEK fails; while waiting 1s for retry, user taps PAUSE -> only PAUSE (latest state) is sent!
                phoneA.sentPayloads.clear()
                phoneA.failWithClockOutOfSyncCount = 1
                phoneA.tapSeek(50_000L)
                advanceTimeBy(550L) // SEEK was dispatched at +500ms (rate limit from previous) and failed at 550ms
                runCurrent()

                // User taps PAUSE 200ms after failed SEEK (before 1s retry fires!)
                advanceTimeBy(200L)
                runCurrent()
                phoneA.tapPause()

                advanceTimeBy(10_000L)
                runCurrent()

                assertEquals("Only the latest PAUSE state should be sent, not stale SEEK retry", 1, phoneA.sentPayloads.size)
                assertEquals("PAUSE", phoneA.sentPayloads.single().type)
                assertFalse("B must end paused with A", phoneB.player.isPlaying)

                phoneA.shutdown()
                phoneB.shutdown()
            }
        }
    }

    @Test
    fun scenario7_pingPongDiagnosticsAndPlainSnodeClockAndTestEndSummary() {
        val dispatcher = StandardTestDispatcher()
        val scope = TestScope(dispatcher)
        scope.runTest {
            val rng = Random(701L)
            val transport = FakeTransport(
                scope = scope,
                random = rng,
                forceNoDrop = true,
                forceDelay35sOnPredicate = { _, _ -> false },
            )
            // Phone A and Phone B use plain SnodeClock (no offset compensation applied).
            val phoneA = PhoneHarness("A", scope, dispatcher, clockOffsetMs = 0L, transport = transport)
            val phoneB = PhoneHarness("B", scope, dispatcher, clockOffsetMs = 0L, transport = transport)
            transport.peerA = phoneA
            transport.peerB = phoneB

            // Open Listen Together on A -> sends PING immediately, and again every 15s
            phoneA.engine.startPingLoop()
            advanceTimeBy(1_000L)
            runCurrent()
            // Wait until second ping fires at 15s and pong returns
            advanceTimeBy(16_000L)
            runCurrent()

            assertEquals(2, phoneA.sentPayloads.count { it.type == ListenTogetherPayload.TYPE_PING })
            assertTrue(
                "A should log RTT #n = X ms",
                phoneA.logs.any { it.startsWith("RTT #1 = ") && it.endsWith(" ms") }
            )

            // Stop ping loop -> no more PINGs over the next 20s
            phoneA.engine.stopPingLoop()
            advanceTimeBy(20_000L)
            runCurrent()
            assertEquals(2, phoneA.sentPayloads.count { it.type == ListenTogetherPayload.TYPE_PING })

            // Verify RTT & event latency use plain clockNowMs and TEST_END reports summary stats
            val fixedScope = TestScope(dispatcher)
            val stats = mutableListOf<Long?>()
            val fixedLogs = mutableListOf<String>()
            var receivedSummaryCounts: Map<String, Int>? = null
            var receivedSnap: ListenTogetherSyncEngine.SyncDiagnosticsSnapshot? = null
            val fixedPlayer = FakePlayer(nowElapsed = { fixedScope.testScheduler.currentTime })
            val fixedEngine = ListenTogetherSyncEngine(
                scope = fixedScope,
                ioDispatcher = dispatcher,
                mainDispatcher = dispatcher,
                clockNowMs = { 1_700_000_000_000L + fixedScope.testScheduler.currentTime },
                elapsedRealtimeMs = { fixedScope.testScheduler.currentTime },
                resyncClock = { true },
                getSenderId = { "A" },
                getTrackId = { "track" },
                canSend = { true },
                sendTransport = { },
                onLog = { fixedLogs.add(it) },
                onPingStatsChanged = { rtt -> stats.add(rtt) },
                onTestEnd = { sent, snap ->
                    receivedSummaryCounts = sent
                    receivedSnap = snap
                },
            )
            fixedEngine.attachPlayer(fixedPlayer)

            val now = 1_700_000_000_000L + fixedScope.testScheduler.currentTime
            fixedEngine.onEventReceived("B", ListenTogetherPayload.pong("p1", now - 550L, now - 300L, now - 250L))
            fixedEngine.onEventReceived("B", ListenTogetherPayload.pong("p2", now - 150L, now - 100L, now - 50L))
            assertEquals(100L, fixedEngine.lastRttMs())
            assertEquals(listOf(500L, 100L), stats)
            assertTrue(fixedLogs.contains("RTT #1 = 500 ms"))
            assertTrue(fixedLogs.contains("RTT #2 = 100 ms"))

            // Peer B sends PLAY 250ms ago -> plain clockNowMs latency = 250ms
            val peerSentAt = now - 250L
            fixedEngine.onEventReceived(
                sender = "B",
                payload = ListenTogetherPayload(
                    v = 1,
                    seq = 1L,
                    trackId = "track",
                    positionMs = 10_000L,
                    isPlaying = true,
                    anchorMs = peerSentAt,
                    sentAtMs = peerSentAt,
                    type = "PLAY",
                ),
            )
            fixedScope.testScheduler.runCurrent()

            assertTrue(fixedPlayer.isPlaying)
            assertEquals(10_250L, fixedPlayer.currentPositionMs)
            assertTrue(
                "Expected log with plain Latency: 250ms, logs=$fixedLogs",
                fixedLogs.any { it.contains("Recv: PLAY") && it.contains("Latency: 250ms") }
            )

            fixedEngine.onEventReceived(
                sender = "B",
                payload = ListenTogetherPayload.testEnd(
                    seq = 2L,
                    sentAtMs = now + 100L,
                    sentCounts = mapOf("PLAY" to 1),
                ),
            )
            fixedScope.testScheduler.runCurrent()
            assertEquals(mapOf("PLAY" to 1), receivedSummaryCounts)
            assertEquals(1, receivedSnap?.recvCounts?.get("PLAY"))
            assertEquals(1, receivedSnap?.hardSeeksAfterPlay)

            phoneA.shutdown()
            phoneB.shutdown()
        }
    }

    @Test
    fun scenario8_testEndTriggersTestReportAndPeerHeard() {
        val dispatcher = StandardTestDispatcher()
        val scope = TestScope(dispatcher)
        scope.runTest {
            val rng = Random(801L)
            val transport = FakeTransport(
                scope = scope,
                random = rng,
                forceNoDrop = true,
                forceDelay35sOnPredicate = { _, _ -> false },
            )
            var controllerReport: ListenTogetherPayload.TestReport? = null
            var controllerEnded = false
            var receiverEnded = false
            var peerAHeardCount = 0
            var peerBHeardCount = 0

            val playerA = FakePlayer(nowElapsed = { scope.testScheduler.currentTime })
            val playerB = FakePlayer(nowElapsed = { scope.testScheduler.currentTime })
            lateinit var engineA: ListenTogetherSyncEngine
            lateinit var engineB: ListenTogetherSyncEngine

            engineA = ListenTogetherSyncEngine(
                scope = scope,
                ioDispatcher = dispatcher,
                mainDispatcher = dispatcher,
                clockNowMs = { 1_700_000_000_000L + scope.testScheduler.currentTime },
                elapsedRealtimeMs = { scope.testScheduler.currentTime },
                resyncClock = { true },
                getSenderId = { "A" },
                getTrackId = { "track_8" },
                canSend = { true },
                sendTransport = { payload ->
                    scope.launch {
                        kotlinx.coroutines.delay(150L)
                        engineB.onEventReceived("A", payload)
                    }
                },
                onLog = { },
                onPeerHeard = { peerAHeardCount++ },
                onControllerTestEnd = { _, _ -> controllerEnded = true },
                onTestReportReceived = { report -> controllerReport = report },
            )
            engineB = ListenTogetherSyncEngine(
                scope = scope,
                ioDispatcher = dispatcher,
                mainDispatcher = dispatcher,
                clockNowMs = { 1_700_000_000_000L + scope.testScheduler.currentTime },
                elapsedRealtimeMs = { scope.testScheduler.currentTime },
                resyncClock = { true },
                getSenderId = { "B" },
                getTrackId = { "track_8" },
                canSend = { true },
                sendTransport = { payload ->
                    scope.launch {
                        kotlinx.coroutines.delay(150L)
                        engineA.onEventReceived("B", payload)
                    }
                },
                onLog = { },
                onPeerHeard = { peerBHeardCount++ },
                onTestEnd = { _, _ -> receiverEnded = true },
                getReceiverDeviceInfo = { Triple("Slow", true, true) },
            )

            engineA.attachPlayer(playerA)
            engineB.attachPlayer(playerB)

            playerA.play()
            engineA.onUserPlay(0L)
            advanceTimeBy(1_000L)
            runCurrent()

            engineA.sendTestEnd()
            advanceTimeBy(2_000L)
            runCurrent()

            assertTrue("Controller should get onControllerTestEnd", controllerEnded)
            assertTrue("Receiver should get onTestEnd", receiverEnded)
            assertNotNull("Controller must receive TEST_REPORT from receiver", controllerReport)
            assertEquals(1, controllerReport?.recvCounts?.get("PLAY"))
            assertEquals(1, controllerReport?.latenciesMs?.size)
            assertEquals("Slow", controllerReport?.notifMode)
            assertEquals(true, controllerReport?.jamServiceRunning)
            assertEquals(true, controllerReport?.batteryOptIgnored)
            assertTrue("Controller peerHeard should increment on TEST_REPORT", peerAHeardCount >= 1)
            assertTrue("Receiver peerHeard should increment on PLAY and TEST_END", peerBHeardCount >= 2)

            engineA.detachPlayer(playerA)
            engineB.detachPlayer(playerB)
        }
    }

    @Test
    fun `track end on both sides announces next track and starts at startAtMs`() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val transport = FakeTransport(
            this,
            Random(1),
            forceNoDrop = true,
            forceDelay35sOnPredicate = { _, _ -> false },
        )
        val host = PhoneHarness("A", this, dispatcher, transport = transport, isHost = true, durationMs = 30_000L, currentTrackId = "track_1", nextTrackId = "track_2")
        val guest = PhoneHarness("B", this, dispatcher, transport = transport, isHost = false, durationMs = 30_000L, currentTrackId = "track_1")
        guest.onRemoteTrackReady = { guest.engine.onPlayerReady() }
        transport.peerA = host
        transport.peerB = guest

        host.tapPlay()
        advanceTimeBy(4_000L)
        runCurrent()
        assertTrue("Guest should be playing track_1", guest.player.isPlaying)

        // Advance to 21s (9s remaining -> inside 10s announcement window)
        advanceTimeBy(17_000L)
        runCurrent()
        assertEquals(listOf("track_2"), guest.announcedNextTracks)

        // Advance to 30s -> host hits track end, sends TRACK with startAtMs = now + 2000
        advanceTimeBy(9_500L)
        runCurrent()
        assertEquals("track_2", host.currentTrackId)
        val trackPayloads = host.sentPayloads.filter { it.type == "TRACK" }
        assertTrue("Host should send TRACK at end of track", trackPayloads.isNotEmpty())
        assertNotNull("TRACK must carry startAtMs", trackPayloads.last().startAtMs)

        // Before startAtMs (+1000ms), both phones are prepared and paused
        advanceTimeBy(1_000L)
        runCurrent()
        assertFalse("Host should wait until startAtMs", host.player.isPlaying)
        assertEquals("track_2", guest.currentTrackId)
        assertFalse("Guest should wait until startAtMs", guest.player.isPlaying)

        // Past startAtMs (+1200ms more -> 2200ms after transition)
        advanceTimeBy(1_200L)
        runCurrent()
        assertTrue("Host should start playing at startAtMs", host.player.isPlaying)
        assertTrue("Guest should start playing at startAtMs", guest.player.isPlaying)
        assertFalse(guest.waitingForNextTrack)

        host.engine.detachPlayer(host.player)
        guest.engine.detachPlayer(guest.player)
    }

    @Test
    fun `late TRACK catches up to elapsed playhead after startAtMs`() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val transport = FakeTransport(
            this,
            Random(2),
            forceNoDrop = true,
            forceDelay35sOnPredicate = { _, _ -> false },
        )
        val host = PhoneHarness("A", this, dispatcher, transport = transport, isHost = true, durationMs = 20_000L, currentTrackId = "track_1", nextTrackId = "track_2")
        val guest = PhoneHarness("B", this, dispatcher, transport = transport, isHost = false, durationMs = 20_000L, currentTrackId = "track_1")
        guest.onRemoteTrackReady = { guest.engine.onPlayerReady() }
        transport.peerA = host
        transport.peerB = guest

        // Guest finishes track_1 before TRACK arrives
        guest.player.seekTo(20_000L)
        guest.engine.onGuestTrackEnded()
        assertTrue(guest.waitingForNextTrack)
        assertFalse(guest.player.isPlaying)

        // Host sends TRACK with startAtMs = now + 2000, but we deliver it 3500ms later (1500ms late)
        host.engine.sendTrackWithStartAt("track_2", startDelayMs = 2_000L)
        runCurrent()
        val trackPayload = host.sentPayloads.last { it.type == "TRACK" }

        advanceTimeBy(3_500L)
        runCurrent()
        // Deliver the late TRACK directly to guest
        guest.engine.onEventReceived("A", trackPayload)
        runCurrent()

        assertFalse("Waiting state must clear on late TRACK", guest.waitingForNextTrack)
        assertEquals("track_2", guest.currentTrackId)
        assertTrue("Guest must play immediately on late TRACK", guest.player.isPlaying)
        assertTrue(
            "Guest must seek forward to catch up (~1500ms), was ${guest.player.currentPositionMs}",
            guest.player.currentPositionMs in 1_000L..2_000L,
        )

        host.engine.detachPlayer(host.player)
        guest.engine.detachPlayer(guest.player)
    }

    @Test
    fun `missing TRACK leaves guest waiting silently without auto-advancing`() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val transport = FakeTransport(this, Random(3), forceNoDrop = true)
        val guest = PhoneHarness("B", this, dispatcher, transport = transport, isHost = false, durationMs = 20_000L, currentTrackId = "track_1")

        guest.player.play()
        guest.player.seekTo(20_000L)
        guest.engine.onGuestTrackEnded()
        runCurrent()

        assertTrue("Guest must show waiting state", guest.waitingForNextTrack)
        assertFalse("Guest must wait silently (paused)", guest.player.isPlaying)
        assertEquals("Guest must never auto-advance on its own", "track_1", guest.currentTrackId)

        // Only when jam ends (resetSyncState) does waiting state clear
        guest.engine.resetSyncState()
        assertFalse(guest.waitingForNextTrack)
        guest.engine.detachPlayer(guest.player)
    }
}
