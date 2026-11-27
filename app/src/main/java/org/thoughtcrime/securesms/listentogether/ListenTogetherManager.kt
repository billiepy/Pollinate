package org.thoughtcrime.securesms.listentogether

import android.content.Context
import android.os.PowerManager
import android.os.SystemClock
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ProcessLifecycleOwner
import com.music.bitchord.data.listentogether.SessionJamBridge
import com.music.bitchord.data.listentogether.SessionJamState
import dagger.hilt.EntryPoints
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.session.libsession.messaging.messages.visible.VisibleMessage
import org.session.libsession.messaging.sending_receiving.MessageSender
import org.session.libsession.network.SnodeClock
import org.session.libsession.utilities.Address
import org.session.libsession.utilities.recipients.displayName
import org.thoughtcrime.securesms.auth.LoginStateRepository
import org.thoughtcrime.securesms.database.RecipientRepository
import org.thoughtcrime.securesms.notifications.NotificationPreferences
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.Executors
import kotlin.math.ceil

object ListenTogetherManager : SessionJamBridge.JamBackend {
    const val PREFIX = ListenTogetherPayload.PREFIX_LT1
    private const val LOG_TAG = "LT"
    private const val BUILD_TAG = "LT v8"
    private const val MAX_LOG_LINES = 50
    internal const val JAM_ACTIVE_IDLE_MS = 10 * 60 * 1000L
    private const val PEER_REACHABLE_TIMEOUT_MS = 20_000L
    private const val TEST_REPORT_TIMEOUT_MS = 30_000L
    private const val ALIVE_LOG_INTERVAL_MS = 10_000L
    private const val LOG_FILE_NAME = "lt_logs.txt"

    data class PeerStatus(
        val reachable: Boolean = false,
        val rttMs: Long? = null,
        val lastHeardSecondsAgo: Long? = null,
    )

    private sealed interface ReportState {
        data object Waiting : ReportState
        data object TimedOut : ReportState
        data class Received(val report: ListenTogetherPayload.TestReport) : ReportState
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val fileDispatcher = Executors.newSingleThreadExecutor().asCoroutineDispatcher()

    var snodeClock: SnodeClock? = null
    var messageSender: MessageSender? = null
    var loginStateRepository: LoginStateRepository? = null
    var recipientRepository: RecipientRepository? = null
    var appContext: Context? = null

    var activeRecipientAddress: Address.Conversable? = null
    var currentTrackId: String? = null
    private var activeJamId: String? = null
    private var activeJamTitle: String? = null
    private var activePeerName: String? = null

    private var playerController: SessionJamBridge.PlayerController? = null
    private var attachedAdapter: PlayerControllerAdapter? = null

    private val jamLock = Any()
    private var hasRecentEvent = false
    private var jamExpiryJob: Job? = null
    private var aliveJob: Job? = null
    private val _jamActive = MutableStateFlow(false)
    val jamActive: StateFlow<Boolean> = _jamActive.asStateFlow()

    private val logLock = Any()
    private val fileLock = Any()
    private val pendingFileLines = mutableListOf<String>()
    private var currentRttMs: Long? = null
    private val logBody = ArrayDeque<String>()
    private val _logs = MutableStateFlow(headerLinesLocked())
    val logs: StateFlow<List<String>> = _logs.asStateFlow()

    @Volatile private var lastHeardElapsedMs: Long? = null
    private var peerTickerJob: Job? = null
    private val _peerStatus = MutableStateFlow(PeerStatus())
    val peerStatus: StateFlow<PeerStatus> = _peerStatus.asStateFlow()

    @Volatile private var pollerRunning: Boolean = false
    @Volatile private var lastSuccessfulPollElapsedMs: Long? = null

    private var awaitReportJob: Job? = null
    private var currentTestSummaryId: Long = 0L
    private var testStartNotificationMode: String? = null
    private var pendingControllerCounts: Map<String, Int>? = null
    private var pendingControllerDiag: ListenTogetherSyncEngine.SyncDiagnosticsSnapshot? = null

    private val _summary = MutableStateFlow<String?>(null)
    val summary: StateFlow<String?> = _summary.asStateFlow()
    private val _summaryFastModeWarning = MutableStateFlow(false)
    val summaryFastModeWarning: StateFlow<Boolean> = _summaryFastModeWarning.asStateFlow()

    private fun headerLinesLocked(): List<String> {
        val rttStr = currentRttMs?.let { "$it ms" } ?: "--"
        return listOf(
            BUILD_TAG,
            "RTT: $rttStr",
        )
    }

    private fun publishLogsLocked() {
        _logs.value = headerLinesLocked() + logBody.toList()
    }

    private class PlayerControllerAdapter(
        private val controller: SessionJamBridge.PlayerController,
    ) : ListenTogetherSyncEngine.PlayerAdapter {
        override val isReady: Boolean get() = controller.isReady
        override val isPlaying: Boolean get() = controller.isPlaying
        override val playWhenReady: Boolean get() = controller.playWhenReady
        override val currentPositionMs: Long get() = controller.currentPositionMs
        override val playbackSpeed: Float get() = controller.playbackSpeed

        override fun play() = controller.play()
        override fun pause() = controller.pause()
        override fun seekTo(positionMs: Long) = controller.seekTo(positionMs)
        override fun setPlaybackSpeed(speed: Float) = controller.setPlaybackSpeed(speed)
    }

    private val engine = ListenTogetherSyncEngine(
        scope = scope,
        ioDispatcher = Dispatchers.IO,
        mainDispatcher = Dispatchers.Main,
        clockNowMs = { getNow() },
        elapsedRealtimeMs = { SystemClock.elapsedRealtime() },
        resyncClock = { snodeClock?.resyncClock() ?: false },
        getSenderId = { loginStateRepository?.getLocalNumber() ?: "local" },
        getTrackId = { currentTrackId ?: playerController?.currentMediaId },
        canSend = {
            val address = activeRecipientAddress
            val ctx = appContext
            if (address == null || ctx == null) {
                false
            } else {
                ensureDependencies(ctx)
                messageSender != null
            }
        },
        sendTransport = { payload ->
            sendPayloadOverSession(payload)
            if (payload.type != ListenTogetherPayload.TYPE_PING &&
                payload.type != ListenTogetherPayload.TYPE_PONG &&
                payload.type != ListenTogetherPayload.TYPE_TEST_END &&
                payload.type != ListenTogetherPayload.TYPE_TEST_REPORT &&
                payload.type != ListenTogetherPayload.TYPE_END
            ) {
                recordJamActivity()
            }
        },
        onLog = { line -> addLog(line) },
        onPingStatsChanged = { rttMs -> updatePingStats(rttMs) },
        onPeerHeard = { markPeerHeard() },
        onTestEnd = { controllerSentCounts, diag ->
            _summaryFastModeWarning.value = (getNotificationMode(appContext) == "Fast")
            _summary.value = buildReceiverSummary(controllerSentCounts, diag)
        },
        onControllerTestEnd = { controllerSentCounts, diag ->
            handleControllerTestEnd(controllerSentCounts, diag)
        },
        onTestReportReceived = { report ->
            handleTestReportReceived(report)
        },
        getReceiverDeviceInfo = {
            val ctx = appContext
            val notifMode = getNotificationMode(ctx)
            val jamRunning = _jamActive.value && playerController != null
            val batteryOpt = isBatteryOptimizationIgnored(ctx)
            Triple(notifMode, jamRunning, batteryOpt)
        },
        onRemoteTrackChanged = { mediaId ->
            currentTrackId = mediaId
            publishJamState()
            SessionJamBridge.runWithPlayerOrQueue { controller ->
                controller.loadTrack(
                    mediaId = mediaId,
                    title = null,
                    artist = null,
                    durationMs = null,
                    thumbUrl = null,
                    autoPlay = false,
                )
            }
        },
    )

    init {
        runCatching { android.util.Log.i(LOG_TAG, BUILD_TAG) }
    }

    fun init(context: Context) {
        val appCtx = context.applicationContext
        appContext = appCtx
        SessionJamBridge.appContext = appCtx
        SessionJamBridge.backend = this
        ensureDependencies(appCtx)
        flushPendingFileLines()
    }

    private suspend fun sendPayloadOverSession(payload: ListenTogetherPayload) {
        val address = activeRecipientAddress ?: error("No active recipient")
        val sender = messageSender ?: error("MessageSender unavailable")
        val visibleMessage = VisibleMessage(text = PREFIX + payload.toJson()).apply {
            specifiedTtl = 30_000L // 30 second TTL
        }
        sender.sendNonDurably(visibleMessage, address, isSyncMessage = false)
    }

    private fun publishJamState() {
        SessionJamBridge.updateState(
            SessionJamState(
                active = _jamActive.value,
                jamId = activeJamId,
                title = activeJamTitle,
                peerAddress = activeRecipientAddress?.address,
                peerName = activePeerName,
                currentTrackId = currentTrackId ?: playerController?.currentMediaId,
            )
        )
    }

    override fun joinJam(conversationId: String, jamId: String, title: String, peerName: String) {
        val address = runCatching { Address.fromSerialized(conversationId) as? Address.Conversable }.getOrNull()
        if (address == null) {
            addLog("Cannot join jam for non-Session conversation $conversationId")
            return
        }
        appContext?.let { ensureDependencies(it) }

        val switchingJam = activeJamId != null && activeJamId != jamId
        if (switchingJam) {
            engine.resetSyncState()
        }

        val controller = playerController ?: SessionJamBridge.currentController()
        if (controller != null) {
            playerController = controller
            currentTrackId = controller.currentMediaId
            if (attachedAdapter == null) {
                val adapter = PlayerControllerAdapter(controller)
                attachedAdapter = adapter
                engine.attachPlayer(adapter)
            }
        }

        activeRecipientAddress = address
        activeJamId = jamId
        activeJamTitle = title
        activePeerName = peerName

        synchronized(jamLock) {
            hasRecentEvent = true
            _jamActive.value = true
            ensureAliveLoopStartedLocked()
            scheduleJamExpiryLocked()
        }
        publishJamState()
        startPeerStatusTicker()
        refreshPeerStatus()

        val now = getNow()
        val trackId = currentTrackId.orEmpty()
        val pos = controller?.currentPositionMs?.coerceAtLeast(0L) ?: 0L
        val playing = controller?.isPlaying == true || controller?.playWhenReady == true
        scope.launch(Dispatchers.IO) {
            runCatching {
                sendPayloadOverSession(
                    ListenTogetherPayload.join(
                        jamId = jamId,
                        title = title,
                        seq = now,
                        trackId = trackId,
                        positionMs = pos,
                        isPlaying = playing,
                        anchorMs = now,
                        sentAtMs = now,
                    )
                )
            }.onFailure {
                addLog("Failed to send JOIN: ${it.message}")
            }
        }
        if (trackId.isNotBlank()) {
            engine.onUserTrack(pos)
        }
    }

    override fun endJam() {
        val targetAddress = activeRecipientAddress
        val jamId = activeJamId
        val now = getNow()
        if (targetAddress != null && messageSender != null) {
            scope.launch(Dispatchers.IO) {
                runCatching {
                    val visibleMessage = VisibleMessage(
                        text = PREFIX + ListenTogetherPayload.end(
                            jamId = jamId,
                            seq = now,
                            sentAtMs = now,
                        ).toJson()
                    ).apply {
                        specifiedTtl = 30_000L
                    }
                    messageSender?.sendNonDurably(visibleMessage, targetAddress, isSyncMessage = false)
                }
            }
        }
        clearJamLocalState()
    }

    private fun clearJamLocalState() {
        synchronized(jamLock) {
            hasRecentEvent = false
            _jamActive.value = false
            jamExpiryJob?.cancel()
            jamExpiryJob = null
            aliveJob?.cancel()
            aliveJob = null
        }
        stopPeerStatusTicker()
        engine.stopPingLoop()
        engine.resetSyncState()
        activeJamId = null
        activeJamTitle = null
        activePeerName = null
        activeRecipientAddress = null
        publishJamState()
    }

    override fun playSongCard(
        mediaId: String?,
        title: String,
        artist: String,
        durationMs: Long,
        thumbUrl: String?,
    ) {
        if (mediaId.isNullOrBlank()) return
        SessionJamBridge.runWithPlayerOrQueue { controller ->
            if (controller.currentMediaId == mediaId && controller.isPlaying) {
                controller.pause()
                if (_jamActive.value) {
                    onUserPause(controller.currentPositionMs.coerceAtLeast(0L))
                }
            } else {
                controller.loadTrack(
                    mediaId = mediaId,
                    title = title,
                    artist = artist,
                    durationMs = durationMs.takeIf { it > 0L },
                    thumbUrl = thumbUrl,
                    autoPlay = true,
                )
                currentTrackId = mediaId
                if (_jamActive.value) {
                    publishJamState()
                    onUserTrack(mediaId, 0L)
                }
            }
        }
    }

    fun recordJamActivity() {
        synchronized(jamLock) {
            hasRecentEvent = true
            _jamActive.value = true
            ensureAliveLoopStartedLocked()
            scheduleJamExpiryLocked()
        }
    }

    private fun ensureAliveLoopStartedLocked() {
        if (aliveJob?.isActive == true) return
        aliveJob = scope.launch {
            while (isActive) {
                delay(ALIVE_LOG_INTERVAL_MS)
                val pollerStr = if (pollerRunning) "yes" else "no"
                val lastPollStr = lastSuccessfulPollElapsedMs?.let {
                    val ago = ((SystemClock.elapsedRealtime() - it).coerceAtLeast(0L)) / 1000L
                    "$ago s ago"
                } ?: "never"
                val ctx = appContext
                val pm = ctx?.getSystemService(Context.POWER_SERVICE) as? PowerManager
                val screenStr = if (pm?.isInteractive != false) "on" else "off"
                val batteryOptStr = if (isBatteryOptimizationIgnored(ctx)) "yes" else "no"
                addLog("alive: poller running $pollerStr, last successful poll $lastPollStr, player attached ${playerController != null}, screen $screenStr, battery optimization ignored $batteryOptStr")
            }
        }
    }

    private fun scheduleJamExpiryLocked() {
        jamExpiryJob?.cancel()
        lateinit var job: Job
        job = scope.launch {
            delay(JAM_ACTIVE_IDLE_MS)
            val shouldEnd = synchronized(jamLock) {
                jamExpiryJob === job
            }
            if (shouldEnd) {
                addLog("Jam ended after 10 min without events")
                clearJamLocalState()
            }
        }
        jamExpiryJob = job
    }

    override fun attachPlayer(controller: SessionJamBridge.PlayerController?) {
        this.playerController = controller
        this.currentTrackId = controller?.currentMediaId
        val adapter = controller?.let { PlayerControllerAdapter(it) }
        this.attachedAdapter = adapter
        engine.attachPlayer(adapter)
        if (_jamActive.value) {
            publishJamState()
        }
    }

    override fun detachPlayer(controller: SessionJamBridge.PlayerController?) {
        if (this.playerController === controller) {
            engine.detachPlayer(attachedAdapter)
            this.attachedAdapter = null
            this.playerController = null
        }
    }

    override fun onTrackLoading() {
        engine.onTrackLoading()
    }

    override fun onPlayerReady() {
        currentTrackId = playerController?.currentMediaId ?: currentTrackId
        engine.onPlayerReady()
    }

    private fun ensureDependencies(context: Context) {
        if (snodeClock == null || messageSender == null || loginStateRepository == null || recipientRepository == null) {
            try {
                val entryPoint = EntryPoints.get(context.applicationContext, ListenTogetherEntryPoint::class.java)
                snodeClock = entryPoint.snodeClock()
                messageSender = entryPoint.messageSender()
                loginStateRepository = entryPoint.loginStateRepository()
                recipientRepository = entryPoint.recipientRepository()
            } catch (e: Exception) {
                android.util.Log.e(LOG_TAG, "Failed to resolve EntryPoint dependencies", e)
            }
        }
    }

    fun getNow(): Long {
        return snodeClock?.currentTimeMillis() ?: System.currentTimeMillis()
    }

    fun setPollerRunning(running: Boolean) {
        pollerRunning = running
    }

    fun recordSuccessfulPoll() {
        lastSuccessfulPollElapsedMs = runCatching { SystemClock.elapsedRealtime() }
            .getOrElse { System.currentTimeMillis() }
    }

    private fun isBatteryOptimizationIgnored(context: Context?): Boolean {
        val ctx = context ?: return false
        return runCatching {
            val pm = ctx.getSystemService(Context.POWER_SERVICE) as? PowerManager
            pm?.isIgnoringBatteryOptimizations(ctx.packageName) == true
        }.getOrDefault(false)
    }

    private fun markPeerHeard() {
        lastHeardElapsedMs = runCatching { SystemClock.elapsedRealtime() }
            .getOrElse { System.currentTimeMillis() }
        refreshPeerStatus()
    }

    private fun startPeerStatusTicker() {
        peerTickerJob?.cancel()
        peerTickerJob = scope.launch {
            while (isActive) {
                refreshPeerStatus()
                delay(1_000L)
            }
        }
    }

    private fun stopPeerStatusTicker() {
        peerTickerJob?.cancel()
        peerTickerJob = null
    }

    private fun refreshPeerStatus() {
        val lastHeard = lastHeardElapsedMs
        val rtt = synchronized(logLock) { currentRttMs }
        if (lastHeard == null) {
            _peerStatus.value = PeerStatus(reachable = false, rttMs = rtt, lastHeardSecondsAgo = null)
        } else {
            val nowElapsed = runCatching { SystemClock.elapsedRealtime() }
                .getOrElse { System.currentTimeMillis() }
            val elapsedSinceMs = (nowElapsed - lastHeard).coerceAtLeast(0L)
            _peerStatus.value = PeerStatus(
                reachable = elapsedSinceMs <= PEER_REACHABLE_TIMEOUT_MS,
                rttMs = rtt,
                lastHeardSecondsAgo = elapsedSinceMs / 1000L,
            )
        }
    }

    private fun resolveLogFile(context: Context?): File? {
        val ctx = context ?: appContext ?: return null
        val dir = ctx.getExternalFilesDir(null) ?: ctx.filesDir
        if (!dir.exists()) dir.mkdirs()
        return File(dir, LOG_FILE_NAME)
    }

    private fun flushPendingFileLines() {
        scope.launch(fileDispatcher) {
            val file = resolveLogFile(appContext) ?: return@launch
            val toWrite = synchronized(fileLock) {
                if (pendingFileLines.isEmpty()) return@launch
                pendingFileLines.toList().also { pendingFileLines.clear() }
            }
            runCatching {
                file.appendText(toWrite.joinToString(separator = "\n", postfix = "\n"))
            }
        }
    }

    suspend fun readLogFile(context: Context): String = withContext(fileDispatcher) {
        val file = resolveLogFile(context) ?: return@withContext ""
        synchronized(fileLock) {
            if (!file.exists()) return@synchronized ""
            runCatching { file.readText() }.getOrDefault("")
        }
    }

    fun addLog(line: String) {
        android.util.Log.i(LOG_TAG, line)
        synchronized(logLock) {
            val maxBody = MAX_LOG_LINES - headerLinesLocked().size
            logBody.addLast(line)
            while (logBody.size > maxBody) {
                logBody.removeFirst()
            }
            publishLogsLocked()
        }
        scope.launch(fileDispatcher) {
            val file = resolveLogFile(appContext)
            synchronized(fileLock) {
                if (file == null) {
                    pendingFileLines.add(line)
                } else {
                    if (pendingFileLines.isNotEmpty()) {
                        val batch = (pendingFileLines + line).joinToString(separator = "\n", postfix = "\n")
                        pendingFileLines.clear()
                        runCatching { file.appendText(batch) }
                    } else {
                        runCatching { file.appendText("$line\n") }
                    }
                }
            }
        }
    }

    fun updatePingStats(rttMs: Long?) {
        synchronized(logLock) {
            currentRttMs = rttMs
            publishLogsLocked()
        }
        refreshPeerStatus()
    }

    fun clearLogs() {
        synchronized(logLock) {
            logBody.clear()
            publishLogsLocked()
        }
    }

    fun isAppInForeground(): Boolean {
        return try {
            ProcessLifecycleOwner.get().lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)
        } catch (e: Exception) {
            false
        }
    }

    fun getNotificationMode(context: Context?): String {
        val ctx = context ?: appContext ?: return "Unknown"
        return try {
            val entryPoint = EntryPoints.get(ctx.applicationContext, ListenTogetherEntryPoint::class.java)
            val isPush = entryPoint.preferenceStorage()[NotificationPreferences.PUSH_ENABLED]
            if (isPush) "Fast" else "Slow"
        } catch (e: Exception) {
            "Unknown"
        }
    }

    override fun onUserPlay(positionMs: Long) {
        if (!_jamActive.value) return
        recordJamActivity()
        engine.onUserPlay(positionMs)
    }

    override fun onUserPause(positionMs: Long) {
        if (!_jamActive.value) return
        recordJamActivity()
        engine.onUserPause(positionMs)
    }

    override fun onUserSeek(positionMs: Long) {
        if (!_jamActive.value) return
        recordJamActivity()
        engine.onUserSeek(positionMs)
    }

    override fun onUserTrack(mediaId: String, positionMs: Long) {
        currentTrackId = mediaId
        if (!_jamActive.value) return
        publishJamState()
        recordJamActivity()
        engine.onUserTrack(positionMs)
    }

    override fun onPlaybackStateChanged(isPlaying: Boolean) {
        if (_jamActive.value) {
            engine.onPlaybackStateChanged(isPlaying)
        }
    }

    fun sendEvent(type: String, positionMs: Long, isPlaying: Boolean) {
        if (!_jamActive.value) return
        if (type != "HEARTBEAT") {
            recordJamActivity()
        }
        engine.sendEvent(type, positionMs, isPlaying)
    }

    fun onEventReceived(
        context: Context,
        sender: String,
        threadAddress: Address.Conversable,
        payloadJson: String,
    ) {
        init(context)
        val now = getNow()
        val isForeground = isAppInForeground()
        val notifMode = getNotificationMode(context)
        val timeStr = SimpleDateFormat("HH:mm:ss.SSS", Locale.US).format(Date(now))
        val metaSuffix = " | App: ${if (isForeground) "foreground" else "background"} | Mode: $notifMode"

        val payload = ListenTogetherPayload.fromJson(payloadJson)
        if (payload == null) {
            addLog("[$timeStr] Recv: INVALID JSON$metaSuffix")
            return
        }

        if (payload.type == ListenTogetherPayload.TYPE_END) {
            markPeerHeard()
            val matchesJam = payload.id == null || activeJamId == null || payload.id == activeJamId
            if (matchesJam && _jamActive.value) {
                addLog("[$timeStr] Recv: END (jam=${payload.id})$metaSuffix")
                clearJamLocalState()
            }
            return
        }

        if (payload.type == ListenTogetherPayload.TYPE_JOIN) {
            markPeerHeard()
            val resolvedPeerName = runCatching {
                recipientRepository?.getRecipientSync(threadAddress)?.displayName()
            }.getOrNull()?.takeIf { it.isNotBlank() } ?: activePeerName ?: sender.take(12)

            val incomingJamId = payload.id ?: activeJamId ?: "jam"
            if (activeJamId != null && activeJamId != incomingJamId) {
                engine.resetSyncState()
            }
            activeRecipientAddress = threadAddress
            activeJamId = incomingJamId
            activeJamTitle = payload.title ?: activeJamTitle ?: "Listen Together"
            activePeerName = resolvedPeerName
            recordJamActivity()
            publishJamState()
            startPeerStatusTicker()
            SessionJamBridge.ensurePlaybackServiceStarted()
            addLog("[$timeStr] Recv: JOIN (jam=$incomingJamId, track=${payload.trackId})$metaSuffix")

            if (payload.trackId.isNotBlank() && payload.trackId != "unknown") {
                val isScreenOn = (context.getSystemService(Context.POWER_SERVICE) as? PowerManager)?.isInteractive ?: true
                engine.onEventReceived(
                    sender = sender,
                    payload = payload.copy(type = if (payload.isPlaying) "PLAY" else "TRACK"),
                    timeStr = timeStr,
                    metaSuffix = metaSuffix,
                    isScreenOn = isScreenOn,
                )
            } else {
                val localTrack = currentTrackId ?: playerController?.currentMediaId
                if (!localTrack.isNullOrBlank()) {
                    val controller = playerController
                    val pos = controller?.currentPositionMs?.coerceAtLeast(0L) ?: 0L
                    val playing = controller?.isPlaying == true || controller?.playWhenReady == true
                    currentTrackId = localTrack
                    engine.sendEvent(if (playing) "PLAY" else "PAUSE", pos, playing)
                }
            }
            return
        }

        if (payload.type != ListenTogetherPayload.TYPE_PING &&
            payload.type != ListenTogetherPayload.TYPE_PONG &&
            payload.type != ListenTogetherPayload.TYPE_TEST_END &&
            payload.type != ListenTogetherPayload.TYPE_TEST_REPORT
        ) {
            if (!_jamActive.value) {
                // Ignore stale control packets if no jam is active.
                return
            }
            recordJamActivity()
        }

        if (activeRecipientAddress == null) {
            activeRecipientAddress = threadAddress
        }

        val isScreenOn = (context.getSystemService(Context.POWER_SERVICE) as? PowerManager)?.isInteractive ?: true

        engine.onEventReceived(
            sender = sender,
            payload = payload,
            timeStr = timeStr,
            metaSuffix = metaSuffix,
            isScreenOn = isScreenOn,
        )
    }

    private fun handleControllerTestEnd(
        controllerSentCounts: Map<String, Int>,
        diag: ListenTogetherSyncEngine.SyncDiagnosticsSnapshot,
    ) {
        val notifMode = testStartNotificationMode ?: getNotificationMode(appContext)
        _summaryFastModeWarning.value = (notifMode == "Fast")
        pendingControllerCounts = controllerSentCounts
        pendingControllerDiag = diag
        val summaryId = ++currentTestSummaryId
        _summary.value = buildControllerSummary(controllerSentCounts, diag, notifMode, ReportState.Waiting)

        awaitReportJob?.cancel()
        awaitReportJob = scope.launch {
            delay(TEST_REPORT_TIMEOUT_MS)
            if (currentTestSummaryId == summaryId) {
                addLog("NO REPORT FROM RECEIVER")
                _summary.value = buildControllerSummary(controllerSentCounts, diag, notifMode, ReportState.TimedOut)
            }
        }
    }

    private fun handleTestReportReceived(report: ListenTogetherPayload.TestReport) {
        awaitReportJob?.cancel()
        awaitReportJob = null
        val counts = pendingControllerCounts ?: return
        val diag = pendingControllerDiag ?: return
        val notifMode = testStartNotificationMode ?: getNotificationMode(appContext)
        _summary.value = buildControllerSummary(counts, diag, notifMode, ReportState.Received(report))
    }

    private fun buildControllerSummary(
        controllerSentCounts: Map<String, Int>,
        diag: ListenTogetherSyncEngine.SyncDiagnosticsSnapshot,
        notifModeAtStart: String,
        reportState: ReportState,
    ): String {
        val s: (String) -> Int = { t -> controllerSentCounts[t] ?: 0 }
        val extraTrack = if (s("TRACK") > 0) " | TRACK ${s("TRACK")}" else ""
        val rttStats = formatPercentiles(diag.rttSamplesMs, includeMin = false)

        return buildString {
            appendLine("Build: $BUILD_TAG")
            appendLine("Notification mode: $notifModeAtStart")
            appendLine("Jam active: ${if (jamActive.value) "yes" else "no"}")
            appendLine("Poll interval in effect: ${if (jamActive.value) 1 else 2}s")
            appendLine("Events sent: PLAY ${s("PLAY")} | PAUSE ${s("PAUSE")} | SEEK ${s("SEEK")} | HEARTBEAT ${s("HEARTBEAT")}$extraTrack")
            appendLine("PING RTT: $rttStats")
            appendLine("--- Receiver report ---")
            when (reportState) {
                ReportState.Waiting -> append("Waiting for receiver report...")
                ReportState.TimedOut -> append("NO REPORT FROM RECEIVER")
                is ReportState.Received -> {
                    val report = reportState.report
                    val r: (String) -> Int = { t -> report.recvCounts[t] ?: 0 }
                    val extraRecvTrack = if (s("TRACK") > 0 || r("TRACK") > 0) " | TRACK ${s("TRACK")}/${r("TRACK")}" else ""
                    val totalSent = controllerSentCounts.values.sum()
                    val totalRecv = report.recvCounts.values.sum()
                    val lost = (totalSent - totalRecv).coerceAtLeast(0)
                    val totalScreen = report.screenOnRecv + report.screenOffRecv
                    val onPct = if (totalScreen > 0) (report.screenOnRecv * 100) / totalScreen else 0
                    val offPct = if (totalScreen > 0) 100 - onPct else 0
                    val latStats = formatPercentiles(report.latenciesMs, includeMin = true)
                    val hbSorted = report.heartbeatDriftsMs.sorted()
                    val hbMed = medianOf(hbSorted)?.let { "${it}ms" } ?: "--"
                    val hbMax = hbSorted.lastOrNull()?.let { "${it}ms" } ?: "--"

                    report.notifMode?.let { appendLine("Notification mode: $it") }
                    report.jamServiceRunning?.let { appendLine("Jam player attached: ${if (it) "yes" else "no"}") }
                    report.batteryOptIgnored?.let { appendLine("Battery optimization ignored: ${if (it) "yes" else "no"}") }
                    appendLine("Screen on/off (recv): ${report.screenOnRecv}/$totalScreen ($onPct%) on | ${report.screenOffRecv}/$totalScreen ($offPct%) off")
                    appendLine("Events (sent/recv): PLAY ${s("PLAY")}/${r("PLAY")} | PAUSE ${s("PAUSE")}/${r("PAUSE")} | SEEK ${s("SEEK")}/${r("SEEK")} | HEARTBEAT ${s("HEARTBEAT")}/${r("HEARTBEAT")}$extraRecvTrack")
                    appendLine("Lost: $lost | Stale/ignored: ${report.staleIgnored}")
                    appendLine("Event latency: $latStats")
                    appendLine("Heartbeat drift: median=$hbMed max=$hbMax")
                    appendLine("Hard seeks after PLAY: ${report.hardSeeksAfterPlay}")
                    append("Receiver resumed after 45s pause: ${if (report.resumedAfter45sPause) "yes" else "no"}")
                }
            }
        }
    }

    private fun buildReceiverSummary(
        controllerSentCounts: Map<String, Int>,
        diag: ListenTogetherSyncEngine.SyncDiagnosticsSnapshot,
    ): String {
        val s: (String) -> Int = { t -> controllerSentCounts[t] ?: 0 }
        val r: (String) -> Int = { t -> diag.recvCounts[t] ?: 0 }
        val extraTrack = if (s("TRACK") > 0 || r("TRACK") > 0) " | TRACK ${s("TRACK")}/${r("TRACK")}" else ""
        val totalSent = controllerSentCounts.values.sum()
        val totalRecv = diag.recvCounts.values.sum()
        val lost = (totalSent - totalRecv).coerceAtLeast(0)

        val totalScreen = diag.screenOnRecv + diag.screenOffRecv
        val onPct = if (totalScreen > 0) (diag.screenOnRecv * 100) / totalScreen else 0
        val offPct = if (totalScreen > 0) 100 - onPct else 0

        val latStats = formatPercentiles(diag.latenciesMs, includeMin = true)
        val rttStats = formatPercentiles(diag.rttSamplesMs, includeMin = false)
        val hbSorted = diag.heartbeatDriftsMs.sorted()
        val hbMed = medianOf(hbSorted)?.let { "${it}ms" } ?: "--"
        val hbMax = hbSorted.lastOrNull()?.let { "${it}ms" } ?: "--"

        return buildString {
            appendLine("Build: $BUILD_TAG")
            appendLine("Notification mode: ${getNotificationMode(appContext)}")
            appendLine("Jam active: ${if (jamActive.value) "yes" else "no"}")
            appendLine("Poll interval in effect: ${if (jamActive.value) 1 else 2}s")
            appendLine("Screen on/off (recv): ${diag.screenOnRecv}/$totalScreen ($onPct%) on | ${diag.screenOffRecv}/$totalScreen ($offPct%) off")
            appendLine("Events (sent/recv): PLAY ${s("PLAY")}/${r("PLAY")} | PAUSE ${s("PAUSE")}/${r("PAUSE")} | SEEK ${s("SEEK")}/${r("SEEK")} | HEARTBEAT ${s("HEARTBEAT")}/${r("HEARTBEAT")}$extraTrack")
            appendLine("Lost: $lost | Stale/ignored: ${diag.staleIgnored}")
            appendLine("Event latency: $latStats")
            appendLine("PING RTT: $rttStats")
            appendLine("Heartbeat drift: median=$hbMed max=$hbMax")
            appendLine("Hard seeks after PLAY: ${diag.hardSeeksAfterPlay}")
            append("Receiver resumed after 45s pause: ${if (diag.resumedAfter45sPause) "yes" else "no"}")
        }
    }

    private fun medianOf(sorted: List<Long>): Long? {
        if (sorted.isEmpty()) return null
        val n = sorted.size
        return if (n % 2 == 1) sorted[n / 2] else (sorted[n / 2 - 1] + sorted[n / 2]) / 2L
    }

    private fun p90Of(sorted: List<Long>): Long? {
        if (sorted.isEmpty()) return null
        val idx = (ceil(0.90 * sorted.size).toInt() - 1).coerceIn(0, sorted.lastIndex)
        return sorted[idx]
    }

    private fun formatPercentiles(values: List<Long>, includeMin: Boolean): String {
        if (values.isEmpty()) {
            return if (includeMin) "min=-- median=-- p90=-- max=--" else "median=-- p90=-- max=--"
        }
        val sorted = values.sorted()
        val med = "${medianOf(sorted)}ms"
        val p90 = "${p90Of(sorted)}ms"
        val max = "${sorted.last()}ms"
        return if (includeMin) {
            "min=${sorted.first()}ms median=$med p90=$p90 max=$max"
        } else {
            "median=$med p90=$p90 max=$max"
        }
    }
}
