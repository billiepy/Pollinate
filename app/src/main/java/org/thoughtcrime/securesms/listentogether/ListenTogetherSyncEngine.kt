package org.thoughtcrime.securesms.listentogether

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID
import java.util.concurrent.atomic.AtomicLong
import kotlin.math.abs

class ListenTogetherSyncEngine(
    private val scope: CoroutineScope,
    private val ioDispatcher: CoroutineDispatcher,
    private val mainDispatcher: CoroutineDispatcher,
    private val clockNowMs: () -> Long,
    private val elapsedRealtimeMs: () -> Long,
    private val resyncClock: suspend () -> Boolean,
    private val getSenderId: () -> String,
    private val getTrackId: () -> String?,
    private val canSend: () -> Boolean,
    private val sendTransport: suspend (ListenTogetherPayload) -> Unit,
    private val onLog: (String) -> Unit,
    private val onPingStatsChanged: (rttMs: Long?) -> Unit = {},
    private val onPeerHeard: () -> Unit = {},
    private val onTestEnd: (controllerSentCounts: Map<String, Int>, diagnostics: SyncDiagnosticsSnapshot) -> Unit = { _, _ -> },
    private val onControllerTestEnd: ((controllerSentCounts: Map<String, Int>, diagnostics: SyncDiagnosticsSnapshot) -> Unit)? = null,
    private val onTestReportReceived: (ListenTogetherPayload.TestReport) -> Unit = {},
    private val getReceiverDeviceInfo: () -> Triple<String?, Boolean?, Boolean?> = { Triple(null, null, null) },
    private val onRemoteTrackChanged: (trackId: String) -> Unit = {},
    private val isHost: () -> Boolean = { true },
    private val getNextTrackId: () -> String? = { null },
    private val onNextTrackAnnounced: (trackId: String) -> Unit = {},
    private val onWaitingForNextTrack: (Boolean) -> Unit = {},
    private val onHostTrackEnded: (nextTrackId: String) -> Unit = {},
) {
    interface PlayerAdapter {
        val isReady: Boolean
        val isPlaying: Boolean
        val playWhenReady: Boolean
        val currentPositionMs: Long
        val durationMs: Long
            get() = 0L
        val playbackSpeed: Float
        fun play()
        fun pause()
        fun seekTo(positionMs: Long)
        fun setPlaybackSpeed(speed: Float)
    }

    private data class PendingEvent(
        val type: String,
        val positionMs: Long,
        val isPlaying: Boolean,
        val anchorMs: Long,
        val tapElapsedMs: Long,
    )

    data class SyncState(
        val sentAtMs: Long,
        val seq: Long,
        val senderId: String,
    )

    private data class LocalSendSnapshot(
        val type: String,
        val positionMs: Long,
        val isPlaying: Boolean,
        val anchorMs: Long,
    )

    private data class PendingRemoteEvent(
        val payload: ListenTogetherPayload,
        val sender: String,
        val latencyMs: Long,
        val timeStr: String,
        val metaSuffix: String,
    )

    data class SyncDiagnosticsSnapshot(
        val sentCounts: Map<String, Int>,
        val recvCounts: Map<String, Int>,
        val staleIgnored: Int,
        val screenOnRecv: Int,
        val screenOffRecv: Int,
        val latenciesMs: List<Long>,
        val rttSamplesMs: List<Long>,
        val heartbeatDriftsMs: List<Long>,
        val hardSeeksAfterPlay: Int,
        val resumedAfter45sPause: Boolean,
    )

    companion object {
        const val COALESCE_QUIET_MS = 300L
        const val MIN_SEND_INTERVAL_MS = 500L
        const val MAX_SEND_RETRIES = 3
        const val RETRY_DELAY_MS = 1_000L
        const val HEARTBEAT_INTERVAL_MS = 10_000L
        const val PING_INTERVAL_MS = 15_000L
        const val NEXT_TRACK_ANNOUNCE_LEAD_MS = 10_000L
        const val TRACK_TRANSITION_DELAY_MS = 2_000L
        const val TRACK_END_POLL_INTERVAL_MS = 250L
        private const val LONG_PAUSE_THRESHOLD_MS = 30_000L
    }

    private var player: PlayerAdapter? = null
    private var isPlayerReady: Boolean = false
    var isHeartbeatOwner: Boolean = false
        private set

    private val sendSeq = AtomicLong(0L)
    private fun nextSeq(clockNow: Long = clockNowMs()): Long =
        sendSeq.updateAndGet { prev -> maxOf(prev + 1L, clockNow) }
    private val pingSeq = AtomicLong(0L)
    private val sendLock = Any()
    private var pendingEvent: PendingEvent? = null
    private var pendingSendJob: Job? = null
    private var activeSendJob: Job? = null
    private var lastSendElapsedMs: Long = -MIN_SEND_INTERVAL_MS
    private var lastSentLocalState: LocalSendSnapshot? = null

    private val stateLock = Any()
    private var latestState: SyncState? = null
    private val lastSeqBySender = mutableMapOf<String, Long>()
    private val lastSentAtBySender = mutableMapOf<String, Long>()
    private var unappliedRemoteEvent: PendingRemoteEvent? = null
    private var driftMonitorJob: Job? = null
    private var heartbeatJob: Job? = null
    private var scheduledStartJob: Job? = null
    private var trackEndMonitorJob: Job? = null
    private var announcedTrackForCurrentId: String? = null
    private var waitingForNextTrack: Boolean = false

    private val pingLock = Any()
    private val pingSeqNum = AtomicLong(0L)
    private val rttHistoryMs = mutableListOf<Long>()
    private val processedPongIds = ArrayDeque<String>()
    private val processedPongIdSet = HashSet<String>()
    private var pingJob: Job? = null
    @Volatile private var lastPingRttMs: Long? = null

    private val diagLock = Any()
    private val sentCounts = mutableMapOf<String, Int>()
    private val recvCounts = mutableMapOf<String, Int>()
    private var staleIgnoredCount = 0
    private var screenOnRecvCount = 0
    private var screenOffRecvCount = 0
    private val latencySamplesMs = mutableListOf<Long>()
    private val heartbeatDriftsMs = mutableListOf<Long>()
    private var hardSeeksAfterPlayCount = 0
    private var lastPauseElapsedMs: Long? = null
    private var resumedAfter45sPauseFlag = false
    private var awaitingNewTestReset = false
    private var lastTestEndKey: String? = null
    private var lastTestReportKey: String? = null

    fun lastRttMs(): Long? = lastPingRttMs

    fun resetDiagnostics() {
        synchronized(diagLock) {
            resetDiagnosticsLocked()
            awaitingNewTestReset = false
        }
        synchronized(pingLock) {
            rttHistoryMs.clear()
            pingSeqNum.set(0L)
        }
    }

    private fun resetDiagnosticsLocked() {
        sentCounts.clear()
        recvCounts.clear()
        staleIgnoredCount = 0
        screenOnRecvCount = 0
        screenOffRecvCount = 0
        latencySamplesMs.clear()
        heartbeatDriftsMs.clear()
        hardSeeksAfterPlayCount = 0
        lastPauseElapsedMs = null
        resumedAfter45sPauseFlag = false
    }

    fun getDiagnosticsSnapshot(): SyncDiagnosticsSnapshot {
        val rtts = synchronized(pingLock) { rttHistoryMs.toList() }
        return synchronized(diagLock) {
            SyncDiagnosticsSnapshot(
                sentCounts = sentCounts.toMap(),
                recvCounts = recvCounts.toMap(),
                staleIgnored = staleIgnoredCount,
                screenOnRecv = screenOnRecvCount,
                screenOffRecv = screenOffRecvCount,
                latenciesMs = latencySamplesMs.toList(),
                rttSamplesMs = rtts,
                heartbeatDriftsMs = heartbeatDriftsMs.toList(),
                hardSeeksAfterPlay = hardSeeksAfterPlayCount,
                resumedAfter45sPause = resumedAfter45sPauseFlag,
            )
        }
    }

    fun startPingLoop() {
        pingJob?.cancel()
        pingJob = scope.launch(mainDispatcher) {
            while (isActive) {
                sendPing()
                delay(PING_INTERVAL_MS)
            }
        }
    }

    fun stopPingLoop() {
        pingJob?.cancel()
        pingJob = null
    }

    fun sendPing() {
        scope.launch(ioDispatcher) {
            if (!canSend()) return@launch
            val id = "${getSenderId().takeLast(6)}-${pingSeq.incrementAndGet()}-${UUID.randomUUID().toString().take(8)}"
            val t1 = clockNowMs()
            val ping = ListenTogetherPayload.ping(id = id, t1 = t1)
            try {
                sendTransport(ping)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                onLog("Failed to send PING: ${e.message}")
            }
        }
    }

    private fun handlePingReceived(payload: ListenTogetherPayload) {
        val t2 = clockNowMs()
        val id = payload.id ?: return
        val t1 = payload.t1 ?: return
        scope.launch(ioDispatcher) {
            if (!canSend()) return@launch
            val t3 = clockNowMs()
            val pong = ListenTogetherPayload.pong(
                id = id,
                t1 = t1,
                t2 = t2,
                t3 = t3,
            )
            try {
                sendTransport(pong)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                onLog("Failed to send PONG: ${e.message}")
            }
        }
    }

    private fun handlePongReceived(payload: ListenTogetherPayload) {
        val t4 = clockNowMs()
        val id = payload.id ?: return
        val t1 = payload.t1 ?: return
        val t2 = payload.t2 ?: return
        val t3 = payload.t3 ?: return

        val rtt = (t4 - t1) - (t3 - t2)

        val accepted: Boolean = synchronized(pingLock) {
            if (!processedPongIdSet.add(id)) {
                return
            }
            processedPongIds.addLast(id)
            if (processedPongIds.size > 100) {
                val oldest = processedPongIds.removeFirst()
                processedPongIdSet.remove(oldest)
            }

            if (rtt >= 0L) {
                rttHistoryMs.add(rtt)
                if (rttHistoryMs.size > 1000) {
                    rttHistoryMs.removeAt(0)
                }
                lastPingRttMs = rtt
                true
            } else {
                false
            }
        }

        if (accepted) {
            val sampleNum = pingSeqNum.incrementAndGet()
            onPingStatsChanged(rtt)
            onLog("RTT #$sampleNum = $rtt ms")
        }
    }

    fun currentLatestState(): SyncState? = synchronized(stateLock) { latestState }

    private fun setWaitingForNextTrack(waiting: Boolean) {
        if (waitingForNextTrack != waiting) {
            waitingForNextTrack = waiting
            onWaitingForNextTrack(waiting)
        }
    }

    fun resetSyncState() {
        stopHeartbeat()
        cancelDriftMonitor()
        scheduledStartJob?.cancel()
        scheduledStartJob = null
        announcedTrackForCurrentId = null
        setWaitingForNextTrack(false)
        isHeartbeatOwner = false
        synchronized(sendLock) {
            pendingEvent = null
            pendingSendJob?.cancel()
            pendingSendJob = null
            activeSendJob?.cancel()
            activeSendJob = null
            lastSentLocalState = null
        }
        synchronized(stateLock) {
            latestState = null
            lastSeqBySender.clear()
            lastSentAtBySender.clear()
            unappliedRemoteEvent = null
        }
    }

    fun attachPlayer(player: PlayerAdapter?) {
        this.player = player
        this.isPlayerReady = player != null && player.isReady
        if (player != null && player.isPlaying && isHeartbeatOwner) {
            startHeartbeat()
        } else {
            stopHeartbeat()
        }
    }

    fun detachPlayer(player: PlayerAdapter?) {
        if (this.player === player) {
            cancelDriftMonitor()
            stopHeartbeat()
            scheduledStartJob?.cancel()
            scheduledStartJob = null
            this.isPlayerReady = false
            this.player = null
        }
    }

    fun onTrackLoading() {
        isPlayerReady = false
    }

    fun onPlayerReady() {
        isPlayerReady = true
        val pending = synchronized(stateLock) {
            val item = unappliedRemoteEvent
            unappliedRemoteEvent = null
            item
        } ?: return

        val p = player ?: return
        applyRemoteEvent(
            player = p,
            payload = pending.payload,
            latencyMs = pending.latencyMs,
            timeStr = pending.timeStr,
            metaSuffix = pending.metaSuffix,
            forceStep2 = true,
        )
    }

    private fun currentPlayerIsPlaying(): Boolean {
        val p = player ?: return false
        return p.isPlaying || p.playWhenReady
    }

    fun onUserPlay(positionMs: Long) {
        isHeartbeatOwner = true
        startHeartbeat()
        sendEvent("PLAY", positionMs, isPlaying = true)
    }

    fun onUserPause(positionMs: Long) {
        isHeartbeatOwner = true
        stopHeartbeat()
        cancelDriftMonitor()
        player?.setPlaybackSpeed(1.0f)
        sendEvent("PAUSE", positionMs, isPlaying = false)
    }

    fun onUserSeek(positionMs: Long) {
        isHeartbeatOwner = true
        val isPlaying = currentPlayerIsPlaying()
        if (isPlaying) {
            startHeartbeat()
        } else {
            stopHeartbeat()
        }
        sendEvent("SEEK", positionMs, isPlaying = isPlaying)
    }

    fun onUserTrack(positionMs: Long) {
        isHeartbeatOwner = true
        val isPlaying = currentPlayerIsPlaying()
        if (isPlaying) {
            startHeartbeat()
        } else {
            stopHeartbeat()
        }
        sendEvent("TRACK", positionMs, isPlaying = isPlaying)
    }

    fun onPlaybackStateChanged(isPlaying: Boolean) {
        if (isPlaying && isHeartbeatOwner) {
            startHeartbeat()
        } else {
            stopHeartbeat()
        }
    }

    private fun startHeartbeat() {
        if (!isHeartbeatOwner) return
        heartbeatJob?.cancel()
        heartbeatJob = scope.launch(mainDispatcher) {
            while (isActive) {
                delay(HEARTBEAT_INTERVAL_MS)
                if (!isHeartbeatOwner) break
                if (scheduledStartJob?.isActive == true) continue
                val p = player ?: break
                if (!p.isPlaying) break
                if (p.durationMs > 0L && p.currentPositionMs >= p.durationMs) continue
                sendEvent("HEARTBEAT", p.currentPositionMs, isPlaying = true)
            }
        }
        if (isHost()) {
            startTrackEndMonitor()
        }
    }

    private fun stopHeartbeat() {
        heartbeatJob?.cancel()
        heartbeatJob = null
        stopTrackEndMonitor()
    }

    private fun startTrackEndMonitor() {
        trackEndMonitorJob?.cancel()
        trackEndMonitorJob = scope.launch(mainDispatcher) {
            while (isActive && isHeartbeatOwner && isHost()) {
                val p = player ?: break
                if (!p.isPlaying) break
                val dur = p.durationMs
                val curTrack = getTrackId()
                if (dur > 0L) {
                    val remaining = dur - p.currentPositionMs
                    if (remaining <= NEXT_TRACK_ANNOUNCE_LEAD_MS && announcedTrackForCurrentId != curTrack) {
                        val nextId = getNextTrackId()
                        if (!nextId.isNullOrBlank()) {
                            announcedTrackForCurrentId = curTrack
                            val seq = nextSeq()
                            val now = clockNowMs()
                            scope.launch(ioDispatcher) {
                                if (!canSend()) return@launch
                                runCatching {
                                    sendTransport(
                                        ListenTogetherPayload.nextTrack(
                                            jamId = null,
                                            trackId = nextId,
                                            seq = seq,
                                            sentAtMs = now,
                                        )
                                    )
                                }
                            }
                        }
                    }
                    if (remaining <= 0L) {
                        val nextId = getNextTrackId()
                        if (!nextId.isNullOrBlank()) {
                            heartbeatJob?.cancel()
                            heartbeatJob = null
                            onHostTrackEnded(nextId)
                            sendTrackWithStartAt(nextId, TRACK_TRANSITION_DELAY_MS)
                        }
                        break
                    }
                }
                delay(TRACK_END_POLL_INTERVAL_MS)
            }
        }
    }

    private fun stopTrackEndMonitor() {
        trackEndMonitorJob?.cancel()
        trackEndMonitorJob = null
    }

    fun onGuestTrackEnded() {
        if (isHost()) return
        cancelDriftMonitor()
        scheduledStartJob?.cancel()
        scheduledStartJob = null
        player?.pause()
        setWaitingForNextTrack(true)
    }

    fun sendTrackWithStartAt(mediaId: String, startDelayMs: Long = TRACK_TRANSITION_DELAY_MS) {
        val now = clockNowMs()
        val startAt = now + startDelayMs
        val seq = nextSeq(now)
        val localId = getSenderId()
        isHeartbeatOwner = true
        announcedTrackForCurrentId = null
        setWaitingForNextTrack(false)
        cancelDriftMonitor()
        scheduledStartJob?.cancel()
        stopHeartbeat()
        synchronized(stateLock) {
            latestState = SyncState(sentAtMs = now, seq = seq, senderId = localId)
            unappliedRemoteEvent = null
        }
        player?.let { p ->
            p.pause()
            p.seekTo(0L)
            p.setPlaybackSpeed(1.0f)
        }
        if (canSend()) {
            val payload = ListenTogetherPayload(
                v = 1,
                seq = seq,
                trackId = mediaId,
                positionMs = 0L,
                isPlaying = true,
                anchorMs = startAt,
                sentAtMs = now,
                startAtMs = startAt,
                type = "TRACK",
            )
            scope.launch(ioDispatcher) {
                runCatching {
                    sendTransport(payload)
                    synchronized(diagLock) {
                        sentCounts["TRACK"] = (sentCounts["TRACK"] ?: 0) + 1
                    }
                    onLog("Sent TRACK | seq=$seq | track=$mediaId | startAtMs=$startAt")
                }
            }
        }
        scheduledStartJob = scope.launch(mainDispatcher) {
            val waitMs = startAt - clockNowMs()
            if (waitMs > 0L) delay(waitMs)
            val p = player ?: return@launch
            p.seekTo(0L)
            p.play()
            startHeartbeat()
        }
    }

    private fun isStrictlyNewer(candidate: SyncState, current: SyncState?): Boolean {
        if (current == null) return true
        if (candidate.sentAtMs != current.sentAtMs) return candidate.sentAtMs > current.sentAtMs
        if (candidate.seq != current.seq) return candidate.seq > current.seq
        return candidate.senderId > current.senderId
    }

    fun sendEvent(type: String, positionMs: Long, isPlaying: Boolean) {
        val elapsedNow = elapsedRealtimeMs()
        val clockNow = clockNowMs()

        if (type == "HEARTBEAT") {
            if (!isHeartbeatOwner) return
            synchronized(sendLock) {
                if (pendingEvent != null) return
                if (elapsedNow - lastSendElapsedMs < MIN_SEND_INTERVAL_MS) return
                lastSendElapsedMs = elapsedNow
            }
            dispatchPayload(type, positionMs, isPlaying, clockNow)
            return
        }

        val localId = getSenderId()
        synchronized(stateLock) {
            latestState = SyncState(sentAtMs = clockNow, seq = sendSeq.get(), senderId = localId)
            unappliedRemoteEvent = null
        }

        synchronized(sendLock) {
            activeSendJob?.cancel()
            pendingEvent = PendingEvent(
                type = type,
                positionMs = positionMs,
                isPlaying = isPlaying,
                anchorMs = clockNow,
                tapElapsedMs = elapsedNow,
            )
            pendingSendJob?.cancel()
            pendingSendJob = scope.launch(mainDispatcher) {
                while (isActive) {
                    val waitMs: Long
                    val toSend: PendingEvent?
                    synchronized(sendLock) {
                        val nowElapsed = elapsedRealtimeMs()
                        val candidate = pendingEvent
                        if (candidate == null) {
                            toSend = null
                            waitMs = -1L
                        } else {
                            val targetElapsed = maxOf(
                                candidate.tapElapsedMs + COALESCE_QUIET_MS,
                                lastSendElapsedMs + MIN_SEND_INTERVAL_MS,
                            )
                            val remaining = targetElapsed - nowElapsed
                            if (remaining <= 0L) {
                                pendingEvent = null
                                lastSendElapsedMs = nowElapsed
                                toSend = candidate
                                waitMs = 0L
                            } else {
                                toSend = null
                                waitMs = remaining
                            }
                        }
                    }
                    if (waitMs < 0L) break
                    if (toSend != null) {
                        dispatchPayload(toSend.type, toSend.positionMs, toSend.isPlaying, toSend.anchorMs)
                        break
                    }
                    delay(waitMs)
                }
            }
        }
    }

    private fun dispatchPayload(
        type: String,
        positionMs: Long,
        isPlaying: Boolean,
        anchorMs: Long,
    ) {
        if (!canSend()) return

        val sentAt = clockNowMs()
        val seq = nextSeq(sentAt)
        val localId = getSenderId()
        synchronized(stateLock) {
            latestState = SyncState(sentAtMs = sentAt, seq = seq, senderId = localId)
        }
        val snapshot = LocalSendSnapshot(
            type = type,
            positionMs = positionMs,
            isPlaying = isPlaying,
            anchorMs = anchorMs,
        )
        synchronized(sendLock) {
            lastSentLocalState = snapshot
            activeSendJob?.cancel()
            activeSendJob = scope.launch(ioDispatcher) {
                val payload = ListenTogetherPayload(
                    v = 1,
                    seq = seq,
                    trackId = getTrackId() ?: "unknown",
                    positionMs = positionMs,
                    isPlaying = isPlaying,
                    anchorMs = anchorMs,
                    sentAtMs = sentAt,
                    type = type,
                )

                try {
                    sendTransport(payload)
                    synchronized(diagLock) {
                        sentCounts[type] = (sentCounts[type] ?: 0) + 1
                    }
                    onLog("Sent $type | seq=$seq | pos=${positionMs}ms | isPlaying=$isPlaying | sentAt=$sentAt")
                    return@launch
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    onLog("Failed to send $type (seq=$seq): ${e.message}")
                }

                for (retry in 1..MAX_SEND_RETRIES) {
                    delay(RETRY_DELAY_MS)
                    if (!isActive) return@launch

                    resyncClock()

                    val supersededByRemote = synchronized(stateLock) {
                        val cur = latestState
                        cur != null && cur.senderId != localId
                    }
                    if (supersededByRemote) return@launch

                    val latestSnap = synchronized(sendLock) { lastSentLocalState } ?: return@launch
                    val freshNow = clockNowMs()
                    val (freshPos, freshPlaying) = withContext(mainDispatcher) {
                        val p = player
                        if (p != null) {
                            (p.currentPositionMs.coerceAtLeast(0L)) to (p.isPlaying || p.playWhenReady)
                        } else {
                            latestSnap.positionMs to latestSnap.isPlaying
                        }
                    }

                    val retrySeq = nextSeq(freshNow)
                    synchronized(stateLock) {
                        val cur = latestState
                        if (cur != null && cur.senderId != localId) return@launch
                        latestState = SyncState(sentAtMs = freshNow, seq = retrySeq, senderId = localId)
                    }

                    val retryPayload = ListenTogetherPayload(
                        v = 1,
                        seq = retrySeq,
                        trackId = getTrackId() ?: "unknown",
                        positionMs = freshPos,
                        isPlaying = freshPlaying,
                        anchorMs = freshNow,
                        sentAtMs = freshNow,
                        type = latestSnap.type,
                    )

                    onLog("Retry $retry/$MAX_SEND_RETRIES ${latestSnap.type} | seq=$retrySeq | pos=${freshPos}ms | isPlaying=$freshPlaying | sentAt=$freshNow")
                    try {
                        sendTransport(retryPayload)
                        synchronized(diagLock) {
                            sentCounts[latestSnap.type] = (sentCounts[latestSnap.type] ?: 0) + 1
                        }
                        onLog("Sent ${latestSnap.type} (retry $retry/$MAX_SEND_RETRIES) | seq=$retrySeq | pos=${freshPos}ms | isPlaying=$freshPlaying | sentAt=$freshNow")
                        return@launch
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        onLog("Retry $retry/$MAX_SEND_RETRIES failed for ${latestSnap.type} (seq=$retrySeq): ${e.message}")
                    }
                }
            }
        }
    }

    fun sendTestEnd() {
        scope.launch(ioDispatcher) {
            if (!canSend()) return@launch
            val counts = synchronized(diagLock) { sentCounts.toMap() }
            val seq = nextSeq(clockNowMs())
            val sentAt = clockNowMs()
            val payload = ListenTogetherPayload.testEnd(seq = seq, sentAtMs = sentAt, sentCounts = counts)
            try {
                sendTransport(payload)
                onLog("Sent TEST_END | seq=$seq | counts=$counts")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                onLog("Failed to send TEST_END: ${e.message}")
            }
            val snap = getDiagnosticsSnapshot()
            withContext(mainDispatcher) {
                val cb = onControllerTestEnd ?: onTestEnd
                cb(counts, snap)
            }
        }
    }

    private fun sendTestReport(snap: SyncDiagnosticsSnapshot) {
        scope.launch(ioDispatcher) {
            if (!canSend()) return@launch
            val (notifMode, jamRunning, batteryOptIgnored) = getReceiverDeviceInfo()
            val report = ListenTogetherPayload.TestReport(
                recvCounts = snap.recvCounts,
                staleIgnored = snap.staleIgnored,
                screenOnRecv = snap.screenOnRecv,
                screenOffRecv = snap.screenOffRecv,
                latenciesMs = snap.latenciesMs,
                heartbeatDriftsMs = snap.heartbeatDriftsMs,
                hardSeeksAfterPlay = snap.hardSeeksAfterPlay,
                resumedAfter45sPause = snap.resumedAfter45sPause,
                notifMode = notifMode,
                jamServiceRunning = jamRunning,
                batteryOptIgnored = batteryOptIgnored,
            )
            val seq = nextSeq(clockNowMs())
            val sentAt = clockNowMs()
            val payload = ListenTogetherPayload.testReport(seq = seq, sentAtMs = sentAt, report = report)
            try {
                sendTransport(payload)
                onLog("Sent TEST_REPORT | seq=$seq | recvCounts=${report.recvCounts}")
                return@launch
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                onLog("Failed to send TEST_REPORT: ${e.message}")
            }
            for (retry in 1..MAX_SEND_RETRIES) {
                delay(RETRY_DELAY_MS)
                if (!isActive) return@launch
                resyncClock()
                val retrySeq = nextSeq(clockNowMs())
                val retryPayload = ListenTogetherPayload.testReport(
                    seq = retrySeq,
                    sentAtMs = clockNowMs(),
                    report = report,
                )
                try {
                    sendTransport(retryPayload)
                    onLog("Sent TEST_REPORT (retry $retry/$MAX_SEND_RETRIES) | seq=$retrySeq | recvCounts=${report.recvCounts}")
                    return@launch
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    onLog("Retry $retry/$MAX_SEND_RETRIES failed for TEST_REPORT: ${e.message}")
                }
            }
        }
    }

    fun onEventReceived(
        sender: String,
        payload: ListenTogetherPayload,
        timeStr: String = "",
        metaSuffix: String = "",
        isScreenOn: Boolean = true,
    ) {
        onPeerHeard()
        when (payload.type) {
            ListenTogetherPayload.TYPE_PING -> {
                handlePingReceived(payload)
                return
            }
            ListenTogetherPayload.TYPE_PONG -> {
                handlePongReceived(payload)
                return
            }
            ListenTogetherPayload.TYPE_NEXT_TRACK -> {
                if (!isHost() && payload.trackId.isNotBlank()) {
                    scope.launch(mainDispatcher) {
                        onNextTrackAnnounced(payload.trackId)
                    }
                }
                return
            }
            ListenTogetherPayload.TYPE_TEST_END -> {
                val endKey = "$sender:${payload.seq}:${payload.sentAtMs}"
                val isNew = synchronized(diagLock) {
                    if (lastTestEndKey == endKey) false else {
                        lastTestEndKey = endKey
                        awaitingNewTestReset = true
                        true
                    }
                }
                if (isNew) {
                    val controllerCounts = payload.sentCounts ?: emptyMap()
                    val snap = getDiagnosticsSnapshot()
                    onLog("${timePrefix(timeStr)}Recv: TEST_END | seq=${payload.seq} | sentCounts=$controllerCounts$metaSuffix")
                    sendTestReport(snap)
                    scope.launch(mainDispatcher) {
                        onTestEnd(controllerCounts, snap)
                    }
                }
                return
            }
            ListenTogetherPayload.TYPE_TEST_REPORT -> {
                val reportKey = "$sender:${payload.seq}:${payload.sentAtMs}"
                val isNew = synchronized(diagLock) {
                    if (lastTestReportKey == reportKey) false else {
                        lastTestReportKey = reportKey
                        true
                    }
                }
                val report = payload.report
                if (isNew && report != null) {
                    onLog("${timePrefix(timeStr)}Recv: TEST_REPORT | seq=${payload.seq} | recvCounts=${report.recvCounts}$metaSuffix")
                    scope.launch(mainDispatcher) {
                        onTestReportReceived(report)
                    }
                }
                return
            }
        }

        val now = clockNowMs()
        val latencyMs = now - payload.sentAtMs
        synchronized(diagLock) {
            if (awaitingNewTestReset) {
                resetDiagnosticsLocked()
                awaitingNewTestReset = false
            }
            if (isScreenOn) screenOnRecvCount++ else screenOffRecvCount++
        }
        val incomingState = SyncState(
            sentAtMs = payload.sentAtMs,
            seq = payload.seq,
            senderId = sender,
        )

        var staleAction: String? = null
        synchronized(stateLock) {
            if (!isStrictlyNewer(incomingState, latestState)) {
                staleAction = "ignored (older than local/remote state)"
            } else {
                val lastSeq = lastSeqBySender[sender] ?: 0L
                val lastSentAt = lastSentAtBySender[sender] ?: 0L
                val staleBySender = if (payload.seq > 0L) {
                    payload.seq <= lastSeq
                } else {
                    payload.sentAtMs <= lastSentAt
                }
                if (staleBySender) {
                    staleAction = "ignored (older/dup)"
                } else {
                    latestState = incomingState
                    if (payload.seq > 0L) {
                        lastSeqBySender[sender] = payload.seq
                    }
                    if (payload.sentAtMs > lastSentAt) {
                        lastSentAtBySender[sender] = payload.sentAtMs
                    }
                }
            }
        }

        if (staleAction != null) {
            synchronized(diagLock) { staleIgnoredCount++ }
            onLog("${timePrefix(timeStr)}Recv: ${payload.type} (STALE/DUP) | seq=${payload.seq} | Latency: ${latencyMs}ms | Drift: N/A | Action: $staleAction$metaSuffix")
            return
        }

        scope.launch(mainDispatcher) {
            handleAcceptedRemoteEvent(payload, sender, latencyMs, timeStr, metaSuffix)
        }
    }

    private fun handleAcceptedRemoteEvent(
        payload: ListenTogetherPayload,
        sender: String,
        latencyMs: Long,
        timeStr: String,
        metaSuffix: String,
    ) {
        val incomingState = SyncState(payload.sentAtMs, payload.seq, sender)
        val superseded = synchronized(stateLock) {
            val current = latestState
            current != null && current != incomingState && !isStrictlyNewer(incomingState, current)
        }
        if (superseded) {
            synchronized(diagLock) { staleIgnoredCount++ }
            onLog("${timePrefix(timeStr)}Recv: ${payload.type} (STALE/DUP) | seq=${payload.seq} | Latency: ${latencyMs}ms | Drift: N/A | Action: ignored (older than local/remote state)$metaSuffix")
            return
        }

        synchronized(diagLock) {
            recvCounts[payload.type] = (recvCounts[payload.type] ?: 0) + 1
            latencySamplesMs.add(latencyMs)
        }

        // Cancel any superseded pending local send/retry so an older local tap cannot fire after accepting a newer remote event
        synchronized(sendLock) {
            pendingEvent = null
            pendingSendJob?.cancel()
            pendingSendJob = null
            activeSendJob?.cancel()
            activeSendJob = null
        }

        val localTrackId = getTrackId()
        val trackChanged = payload.trackId.isNotBlank() &&
            payload.trackId != "unknown" &&
            payload.trackId != localTrackId
        if (trackChanged) {
            isPlayerReady = false
            synchronized(stateLock) {
                unappliedRemoteEvent = PendingRemoteEvent(
                    payload = payload,
                    sender = sender,
                    latencyMs = latencyMs,
                    timeStr = timeStr,
                    metaSuffix = metaSuffix,
                )
            }
            onRemoteTrackChanged(payload.trackId)
            onLog("${timePrefix(timeStr)}Recv: ${payload.type} | seq=${payload.seq} | track=${payload.trackId} -> loading track (saved)$metaSuffix")
            return
        }

        val p = player
        if (p == null || !isPlayerReady) {
            synchronized(stateLock) {
                unappliedRemoteEvent = PendingRemoteEvent(
                    payload = payload,
                    sender = sender,
                    latencyMs = latencyMs,
                    timeStr = timeStr,
                    metaSuffix = metaSuffix,
                )
            }
            val reason = if (p == null) "player inactive (saved)" else "player not ready (saved)"
            onLog("${timePrefix(timeStr)}Recv: ${payload.type} | seq=${payload.seq} | Latency: ${latencyMs}ms | Drift: N/A | Action: $reason$metaSuffix")
            return
        }

        synchronized(stateLock) {
            unappliedRemoteEvent = null
        }

        applyRemoteEvent(
            player = p,
            payload = payload,
            latencyMs = latencyMs,
            timeStr = timeStr,
            metaSuffix = metaSuffix,
            forceStep2 = false,
        )
    }

    private fun applyRemoteEvent(
        player: PlayerAdapter,
        payload: ListenTogetherPayload,
        latencyMs: Long,
        timeStr: String,
        metaSuffix: String,
        forceStep2: Boolean,
    ) {
        isHeartbeatOwner = false
        stopHeartbeat()
        setWaitingForNextTrack(false)
        scheduledStartJob?.cancel()
        scheduledStartJob = null

        val now = clockNowMs()
        val effectiveAnchor = payload.startAtMs ?: payload.anchorMs
        if (payload.type == "TRACK" && payload.startAtMs != null && now < payload.startAtMs) {
            val startAt = payload.startAtMs
            val targetPos = payload.positionMs.coerceAtLeast(0L)
            cancelDriftMonitor()
            player.pause()
            player.seekTo(targetPos)
            player.setPlaybackSpeed(1.0f)
            scheduledStartJob = scope.launch(mainDispatcher) {
                val waitMs = startAt - clockNowMs()
                if (waitMs > 0L) delay(waitMs)
                if (payload.isPlaying) {
                    player.seekTo(targetPos)
                    player.play()
                }
            }
            onLog("${timePrefix(timeStr)}Recv: TRACK | seq=${payload.seq} | scheduled startAtMs=$startAt (in ${startAt - now}ms)$metaSuffix")
            return
        }

        val targetPlayhead = if (payload.isPlaying) {
            (payload.positionMs + (now - effectiveAnchor)).coerceAtLeast(0L)
        } else {
            payload.positionMs.coerceAtLeast(0L)
        }

        val currentPlayhead = player.currentPositionMs
        val drift = currentPlayhead - targetPlayhead
        val absDrift = abs(drift)

        val actions = mutableListOf<String>()

        if (payload.isPlaying && !player.playWhenReady) {
            player.play()
            actions.add("play")
        } else if (!payload.isPlaying && (player.isPlaying || player.playWhenReady)) {
            player.pause()
            cancelDriftMonitor()
            player.setPlaybackSpeed(1.0f)
            actions.add("pause")
        }

        if (!forceStep2 && payload.type == "HEARTBEAT") {
            synchronized(diagLock) { heartbeatDriftsMs.add(absDrift) }
            when {
                !payload.isPlaying -> {
                    if (absDrift > 400) {
                        player.seekTo(targetPlayhead)
                        player.setPlaybackSpeed(1.0f)
                        cancelDriftMonitor()
                        actions.add("drift ${drift}ms (>400ms) -> seek to ${targetPlayhead}ms")
                    } else {
                        actions.add("drift ${drift}ms ignored (<=400ms)")
                    }
                }
                absDrift < 150 -> {
                    actions.add("drift ${drift}ms ignored (<150ms)")
                }
                absDrift in 150..400 -> {
                    if (drift > 0) {
                        player.setPlaybackSpeed(0.95f)
                        actions.add("drift ${drift}ms -> speed 0.95x")
                        startDriftMonitor(payload.anchorMs, payload.positionMs)
                    } else {
                        player.setPlaybackSpeed(1.05f)
                        actions.add("drift ${drift}ms -> speed 1.05x")
                        startDriftMonitor(payload.anchorMs, payload.positionMs)
                    }
                }
                else -> {
                    player.seekTo(targetPlayhead)
                    player.setPlaybackSpeed(1.0f)
                    cancelDriftMonitor()
                    actions.add("drift ${drift}ms (>400ms) -> seek to ${targetPlayhead}ms")
                }
            }
        } else {
            cancelDriftMonitor()
            if (player.playbackSpeed != 1.0f) {
                player.setPlaybackSpeed(1.0f)
            }
            if (absDrift > 300) {
                player.seekTo(targetPlayhead)
                if (payload.type == "PLAY") {
                    synchronized(diagLock) { hardSeeksAfterPlayCount++ }
                }
                actions.add("drift ${drift}ms (>300ms) -> seek to ${targetPlayhead}ms")
            } else {
                actions.add("drift ${drift}ms ignored (<=300ms)")
            }
        }

        synchronized(diagLock) {
            if (!payload.isPlaying) {
                if (lastPauseElapsedMs == null) {
                    lastPauseElapsedMs = elapsedRealtimeMs()
                }
            } else {
                val pausedAt = lastPauseElapsedMs
                if (pausedAt != null &&
                    elapsedRealtimeMs() - pausedAt >= LONG_PAUSE_THRESHOLD_MS &&
                    (player.isPlaying || player.playWhenReady)
                ) {
                    resumedAfter45sPauseFlag = true
                }
                lastPauseElapsedMs = null
            }
        }

        val actionTaken = actions.joinToString(", ")
        val prefixTag = if (forceStep2) "ApplyPending" else "Recv"
        onLog("${timePrefix(timeStr)}$prefixTag: ${payload.type} | seq=${payload.seq} | Latency: ${latencyMs}ms | Drift: ${drift}ms | Action: $actionTaken$metaSuffix")
    }

    private fun startDriftMonitor(targetAnchor: Long, targetBasePos: Long) {
        driftMonitorJob?.cancel()
        driftMonitorJob = scope.launch(mainDispatcher) {
            while (isActive) {
                delay(100L)
                val p = player ?: break
                if (!p.isPlaying) {
                    p.setPlaybackSpeed(1.0f)
                    break
                }
                val now = clockNowMs()
                val curTarget = (targetBasePos + (now - targetAnchor)).coerceAtLeast(0L)
                val curDrift = p.currentPositionMs - curTarget
                if (abs(curDrift) < 80) {
                    p.setPlaybackSpeed(1.0f)
                    onLog("Drift converged (${curDrift}ms < 80ms) -> restored speed to 1.0x")
                    break
                }
            }
        }
    }

    private fun cancelDriftMonitor() {
        driftMonitorJob?.cancel()
        driftMonitorJob = null
    }

    private fun timePrefix(timeStr: String): String = if (timeStr.isEmpty()) "" else "[$timeStr] "
}
