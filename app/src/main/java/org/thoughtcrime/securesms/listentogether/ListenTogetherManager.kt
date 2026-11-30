package org.thoughtcrime.securesms.listentogether

import android.content.Context
import android.os.PowerManager
import android.os.SystemClock
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ProcessLifecycleOwner
import app.pollinate.data.listentogether.PartyActivity
import app.pollinate.data.listentogether.PartyMember
import app.pollinate.data.listentogether.PartyQueue
import app.pollinate.data.listentogether.PartyTrack
import app.pollinate.data.listentogether.ReceivedJamInvite
import app.pollinate.data.listentogether.SessionJamBridge
import app.pollinate.data.listentogether.SessionJamState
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
import network.loki.messenger.BuildConfig
import org.session.libsession.messaging.messages.applyExpiryMode
import org.session.libsession.messaging.messages.signal.OutgoingTextMessage
import org.session.libsession.messaging.messages.visible.VisibleMessage
import org.session.libsession.messaging.sending_receiving.MessageSender
import org.session.libsession.network.SnodeClock
import org.session.libsession.utilities.Address
import org.session.libsession.utilities.recipients.displayName
import org.session.libsignal.utilities.AccountId
import org.thoughtcrime.securesms.auth.LoginStateRepository
import org.thoughtcrime.securesms.database.MmsSmsDatabase
import org.thoughtcrime.securesms.database.RecipientRepository
import org.thoughtcrime.securesms.database.SmsDatabase
import org.thoughtcrime.securesms.database.Storage
import org.thoughtcrime.securesms.database.ThreadDatabase
import org.thoughtcrime.securesms.database.getOrCreateThreadIdFor
import org.thoughtcrime.securesms.database.getThreads
import org.thoughtcrime.securesms.database.model.MessageId
import org.thoughtcrime.securesms.notifications.NotificationPreferences
import org.thoughtcrime.securesms.pro.ProStatusManager
import org.thoughtcrime.securesms.repository.ConversationRepository
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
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
    var conversationRepository: ConversationRepository? = null
    var recipientRepository: RecipientRepository? = null
    var threadDatabase: ThreadDatabase? = null
    var smsDatabase: SmsDatabase? = null
    var mmsSmsDatabase: MmsSmsDatabase? = null
    var storage: Storage? = null
    var proStatusManager: ProStatusManager? = null
    var appContext: Context? = null

    var activeRecipientAddress: Address.Conversable? = null
    private val partyAddresses = linkedMapOf<String, Address.Conversable>()
    var currentTrackId: String? = null
    private var activeJamId: String? = null
    private var activeJamTitle: String? = null
    private var activePeerName: String? = null
    private var isHostParty: Boolean = false
    private var hostAccountId: String? = null
    private var hostOnlyControl: Boolean = false
    private var maxMembers: Int = 5
    private var partyMembers: List<PartyMember> = emptyList()
    private var partyQueue: PartyQueue = PartyQueue()
    @Volatile private var hostLeft: Boolean = false
    @Volatile private var waitingForNextTrack: Boolean = false
    @Volatile private var announcedNextTrackId: String? = null
    private val kickedJamIds = HashSet<String>()
    private val receivedInvitesMap = LinkedHashMap<String, ReceivedJamInvite>()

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
        override val durationMs: Long get() = controller.durationMs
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
            val hasTarget = partyAddresses.isNotEmpty() || activeRecipientAddress != null
            val ctx = appContext
            if (!hasTarget || ctx == null) {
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
            announcedNextTrackId = null
            waitingForNextTrack = false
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
        isHost = { isHostParty },
        getNextTrackId = {
            val curId = currentTrackId ?: playerController?.currentMediaId
            val queueItems = partyQueue.items
            val nextInPartyQueue = if (queueItems.isNotEmpty()) {
                val curIdx = queueItems.indexOfFirst { it.videoId == curId }
                if (curIdx >= 0) queueItems.getOrNull(curIdx + 1)?.videoId
                else queueItems.getOrNull(partyQueue.index + 1)?.videoId ?: queueItems.firstOrNull()?.videoId
            } else null
            nextInPartyQueue ?: playerController?.nextTrackInQueueId()
        },
        onNextTrackAnnounced = { trackId ->
            announcedNextTrackId = trackId
            publishJamState()
            SessionJamBridge.notifyPrefetchNextTrack(trackId)
        },
        onWaitingForNextTrack = { waiting ->
            waitingForNextTrack = waiting
            publishJamState()
        },
        onHostTrackEnded = { nextId ->
            currentTrackId = nextId
            announcedNextTrackId = null
            publishJamState()
            SessionJamBridge.runWithPlayerOrQueue { controller ->
                controller.loadTrack(
                    mediaId = nextId,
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
        val targets = synchronized(partyAddresses) {
            if (partyAddresses.isNotEmpty()) partyAddresses.values.toList()
            else listOfNotNull(activeRecipientAddress)
        }
        if (targets.isEmpty()) error("No active recipient")
        val sender = messageSender ?: error("MessageSender unavailable")
        val payloadJson = PREFIX + payload.toJson()
        for (address in targets) {
            val visibleMessage = VisibleMessage(text = payloadJson).apply {
                specifiedTtl = 30_000L // 30 second TTL
            }
            runCatching {
                sender.sendNonDurably(visibleMessage, address, isSyncMessage = false)
            }.onFailure {
                addLog("Failed sending LT1 to ${address.address}: ${it.message}")
            }
        }
    }

    private suspend fun sendPayloadToAddress(address: Address.Conversable, payload: ListenTogetherPayload) {
        val sender = messageSender ?: return
        val visibleMessage = VisibleMessage(text = PREFIX + payload.toJson()).apply {
            specifiedTtl = 30_000L
        }
        runCatching {
            sender.sendNonDurably(visibleMessage, address, isSyncMessage = false)
        }
    }

    private fun selfAccountId(): String? = loginStateRepository?.getLocalNumber()

    private fun selfDisplayName(): String {
        val ctx = appContext
        ensureDependenciesIfPossible(ctx)
        return runCatching {
            recipientRepository?.getSelf()?.displayName()
        }.getOrNull()?.takeIf { it.isNotBlank() } ?: "You"
    }

    private fun ensureDependenciesIfPossible(ctx: Context?) {
        if (ctx != null) ensureDependencies(ctx)
    }

    private fun publishJamState() {
        val myId = selfAccountId()
        val effectiveHostId = hostAccountId ?: if (isHostParty) myId else activeRecipientAddress?.address
        val jamId = activeJamId
        val inviteCode = if (!jamId.isNullOrBlank() && !effectiveHostId.isNullOrBlank()) {
            ListenTogetherPayload.formatJamCode(jamId, effectiveHostId)
        } else {
            jamId
        }
        val rtt = synchronized(logLock) { currentRttMs }
        SessionJamBridge.updateState(
            SessionJamState(
                active = _jamActive.value,
                jamId = jamId,
                title = activeJamTitle,
                peerAddress = activeRecipientAddress?.address,
                peerName = activePeerName,
                currentTrackId = currentTrackId ?: playerController?.currentMediaId,
                inviteCode = inviteCode,
                hostAccountId = effectiveHostId,
                myAccountId = myId,
                isHost = isHostParty,
                hostOnlyControl = hostOnlyControl,
                maxMembers = maxMembers,
                members = partyMembers,
                queue = partyQueue,
                rttMs = rtt,
                hostLeft = hostLeft,
                waitingForNextTrack = waitingForNextTrack,
                announcedNextTrackId = announcedNextTrackId,
            )
        )
    }

    private fun broadcastPartyStateAsync() {
        if (!_jamActive.value || !isHostParty) return
        val jamId = activeJamId ?: return
        val hostId = hostAccountId ?: selfAccountId().orEmpty()
        val now = getNow()
        val controller = playerController ?: SessionJamBridge.currentController()
        val pos = controller?.currentPositionMs?.coerceAtLeast(0L) ?: 0L
        val playing = controller?.isPlaying == true || controller?.playWhenReady == true
        val track = currentTrackId ?: controller?.currentMediaId.orEmpty()
        val payload = ListenTogetherPayload.partyState(
            jamId = jamId,
            title = activeJamTitle,
            hostAccountId = hostId,
            hostOnlyControl = hostOnlyControl,
            maxMembers = maxMembers,
            members = partyMembers,
            queue = partyQueue,
            trackId = track,
            positionMs = pos,
            isPlaying = playing,
            anchorMs = now,
            seq = now,
            sentAtMs = now,
        )
        scope.launch(Dispatchers.IO) {
            runCatching { sendPayloadOverSession(payload) }
        }
    }

    override suspend fun createParty(
        conversationIds: List<String>,
        title: String,
        maxMembers: Int,
    ): Result<String> {
        val ctx = appContext
        ensureDependenciesIfPossible(ctx)
        val selfId = selfAccountId()
            ?: return Result.failure(IllegalStateException("Not logged in to Session"))
        val myName = selfDisplayName()
        val cleanTitle = title.trim().ifBlank { "$myName's Jam" }
        val cleanMax = maxMembers.coerceIn(2, 10)
        val targets = conversationIds.distinct().mapNotNull { id ->
            runCatching { Address.fromSerialized(id) as? Address.Conversable }.getOrNull()
        }
        if (targets.isEmpty()) {
            return Result.failure(IllegalArgumentException("Select at least one chat to invite"))
        }

        val jamId = UUID.randomUUID().toString().replace("-", "").take(8).uppercase(Locale.US)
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
        val (snapItems, snapIndex) = controller?.currentQueueSnapshot() ?: (emptyList<PartyTrack>() to -1)
        val now = getNow()

        engine.resetSyncState()
        synchronized(partyAddresses) {
            partyAddresses.clear()
            targets.forEach { partyAddresses[it.address] = it }
        }
        activeRecipientAddress = targets.first()
        activeJamId = jamId
        activeJamTitle = cleanTitle
        isHostParty = true
        hostAccountId = selfId
        hostOnlyControl = false
        this.maxMembers = cleanMax
        partyMembers = listOf(
            PartyMember(
                memberId = selfId,
                userId = selfId,
                displayName = myName,
                isHost = true,
                connected = true,
                joinedAtMs = now,
                lastSeenMs = now,
            )
        )
        partyQueue = PartyQueue(seq = now, index = snapIndex, items = snapItems)
        activePeerName = targets.firstOrNull()?.let { addr ->
            runCatching { recipientRepository?.getRecipientSync(addr)?.displayName() }.getOrNull()
        }?.takeIf { it.isNotBlank() } ?: myName

        SessionJamBridge.clearActivity()
        SessionJamBridge.appendActivity(PartyActivity(action = "created", by = myName, atMs = now, detail = cleanTitle))
        synchronized(jamLock) {
            hasRecentEvent = true
            _jamActive.value = true
            ensureAliveLoopStartedLocked()
            scheduleJamExpiryLocked()
        }
        SessionJamBridge.setError(null)
        publishJamState()
        startPeerStatusTicker()
        refreshPeerStatus()

        withContext(Dispatchers.IO) {
            val inviteWire = ListenTogetherPayload.JamInviteMessage(
                jamId = jamId,
                title = cleanTitle,
                hostAccountId = selfId,
                hostName = myName,
                maxMembers = cleanMax,
            ).toWireMessage()
            val threadDb = threadDatabase
            val smsDb = smsDatabase
            val recRepo = recipientRepository
            val sender = messageSender
            if (threadDb != null && smsDb != null && recRepo != null && sender != null) {
                for (target in targets) {
                    runCatching {
                        val threadRecipient = recRepo.getRecipientSync(target)
                        val sentNow = getNow()
                        val msg = VisibleMessage().apply {
                            sentTimestamp = sentNow
                            text = inviteWire
                            proStatusManager?.addProFeatures(this)
                            applyExpiryMode(threadRecipient)
                        }
                        val threadId = threadDb.getOrCreateThreadIdFor(target)
                        val insertedId = smsDb.insertMessageOutbox(
                            threadId,
                            OutgoingTextMessage(msg, target, threadRecipient.expiryMode.expiryMillis, 0L),
                            false,
                            sentNow,
                        )
                        msg.id = MessageId(insertedId, false)
                        sender.send(msg, target)
                        storage?.updateConversationLastSeenIfNeeded(target, sentNow)
                    }
                }
            }
        }
        return Result.success(ListenTogetherPayload.formatJamCode(jamId, selfId))
    }

    override suspend fun joinByCode(code: String): Result<String> {
        val parsed = ListenTogetherPayload.parseJamCode(code)
            ?: return Result.failure(IllegalArgumentException("Enter a valid jam code (<jamId>:<AccountId>)"))
        val (jamId, hostId) = parsed
        if (jamId in kickedJamIds) {
            return Result.failure(IllegalStateException("You were removed from this jam"))
        }
        val selfId = selfAccountId()
        if (hostId.equals(selfId, ignoreCase = true)) {
            return Result.failure(IllegalArgumentException("That is your own Account ID"))
        }
        val address = runCatching { Address.Standard(AccountId(hostId)) }.getOrNull()
            ?: return Result.failure(IllegalArgumentException("Invalid host Account ID"))
        val peerName = withContext(Dispatchers.IO) {
            runCatching { recipientRepository?.getRecipientSync(address)?.displayName() }.getOrNull()
        }?.takeIf { it.isNotBlank() } ?: hostId.take(10)
        joinJam(conversationId = address.address, jamId = jamId, title = "Listen Together", peerName = peerName)
        return Result.success(ListenTogetherPayload.formatJamCode(jamId, hostId))
    }

    override suspend fun acceptInvite(invite: ReceivedJamInvite): Result<String> {
        if (invite.jamId in kickedJamIds) {
            return Result.failure(IllegalStateException("You were removed from this jam"))
        }
        val targetConv = invite.conversationId.ifBlank { invite.hostAccountId }
        val peerName = invite.hostName.ifBlank { invite.conversationName }.ifBlank { "Host" }
        hostAccountId = invite.hostAccountId.takeIf { it.isNotBlank() }
        joinJam(
            conversationId = targetConv,
            jamId = invite.jamId,
            title = invite.title,
            peerName = peerName,
        )
        return Result.success(ListenTogetherPayload.formatJamCode(invite.jamId, invite.hostAccountId))
    }

    override fun joinJam(conversationId: String, jamId: String, title: String, peerName: String) {
        if (jamId in kickedJamIds) {
            SessionJamBridge.setError("You were removed from this jam")
            return
        }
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

        val myId = selfAccountId() ?: "self"
        val myName = selfDisplayName()
        val now = getNow()

        synchronized(partyAddresses) {
            partyAddresses[address.address] = address
        }
        activeRecipientAddress = address
        activeJamId = jamId
        activeJamTitle = title
        activePeerName = peerName
        isHostParty = hostAccountId == myId
        if (!isHostParty && hostAccountId == null && address is Address.Standard) {
            hostAccountId = address.accountId.hexString
        }
        val resolvedHost = hostAccountId ?: address.address
        partyMembers = buildList {
            if (!isHostParty) {
                add(PartyMember(memberId = resolvedHost, userId = resolvedHost, displayName = peerName, isHost = true, connected = true, joinedAtMs = now, lastSeenMs = now))
            }
            add(PartyMember(memberId = myId, userId = myId, displayName = myName, isHost = isHostParty, connected = true, joinedAtMs = now, lastSeenMs = now))
        }
        val (snapItems, snapIndex) = controller?.currentQueueSnapshot() ?: (emptyList<PartyTrack>() to -1)
        partyQueue = PartyQueue(seq = 0L, index = snapIndex, items = snapItems)

        synchronized(jamLock) {
            hasRecentEvent = true
            _jamActive.value = true
            ensureAliveLoopStartedLocked()
            scheduleJamExpiryLocked()
        }
        SessionJamBridge.setError(null)
        SessionJamBridge.appendActivity(PartyActivity(action = "joined", by = myName, atMs = now))
        publishJamState()
        startPeerStatusTicker()
        refreshPeerStatus()

        val trackId = currentTrackId.orEmpty()
        val pos = controller?.currentPositionMs?.coerceAtLeast(0L) ?: 0L
        val playing = controller?.isPlaying == true || controller?.playWhenReady == true
        scope.launch(Dispatchers.IO) {
            runCatching {
                sendPayloadToAddress(
                    address,
                    ListenTogetherPayload.join(
                        jamId = jamId,
                        title = title,
                        seq = now,
                        trackId = trackId,
                        positionMs = pos,
                        isPlaying = playing,
                        anchorMs = now,
                        sentAtMs = now,
                        senderName = myName,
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

    override fun setHostOnlyControl(enabled: Boolean) {
        if (!_jamActive.value || !isHostParty) return
        hostOnlyControl = enabled
        val now = getNow()
        SessionJamBridge.appendActivity(
            PartyActivity(
                action = if (enabled) "host_only_on" else "host_only_off",
                by = selfDisplayName(),
                atMs = now,
            )
        )
        publishJamState()
        val jamId = activeJamId
        scope.launch(Dispatchers.IO) {
            sendPayloadOverSession(
                ListenTogetherPayload.controlPolicy(
                    jamId = jamId,
                    hostOnlyControl = enabled,
                    maxMembers = maxMembers,
                    seq = now,
                    sentAtMs = now,
                )
            )
        }
    }

    override fun setMaxMembers(maxMembers: Int) {
        if (!_jamActive.value || !isHostParty) return
        val clamped = maxMembers.coerceIn(maxOf(2, partyMembers.size), 10)
        if (clamped == this.maxMembers) return
        this.maxMembers = clamped
        publishJamState()
        val now = getNow()
        val jamId = activeJamId
        scope.launch(Dispatchers.IO) {
            sendPayloadOverSession(
                ListenTogetherPayload.controlPolicy(
                    jamId = jamId,
                    hostOnlyControl = hostOnlyControl,
                    maxMembers = clamped,
                    seq = now,
                    sentAtMs = now,
                )
            )
        }
    }

    override fun kickMember(memberId: String) {
        if (!_jamActive.value || !isHostParty) return
        val myId = selfAccountId()
        if (memberId == myId) return
        val removed = partyMembers.firstOrNull { it.memberId == memberId } ?: return
        partyMembers = partyMembers.filterNot { it.memberId == memberId }
        val targetAddr = synchronized(partyAddresses) { partyAddresses.remove(memberId) }
        val now = getNow()
        SessionJamBridge.appendActivity(PartyActivity(action = "kicked", by = removed.displayName, atMs = now))
        publishJamState()
        val jamId = activeJamId
        scope.launch(Dispatchers.IO) {
            val kickPayload = ListenTogetherPayload.kick(
                jamId = jamId,
                targetMemberId = memberId,
                seq = now,
                sentAtMs = now,
            )
            if (targetAddr != null) {
                sendPayloadToAddress(targetAddr, kickPayload)
            } else {
                runCatching { Address.fromSerialized(memberId) as? Address.Conversable }.getOrNull()?.let { addr ->
                    sendPayloadToAddress(addr, kickPayload)
                }
            }
            broadcastPartyStateAsync()
        }
    }

    override fun onLocalQueueChanged(items: List<PartyTrack>, index: Int) {
        if (!_jamActive.value) return
        if (hostOnlyControl && !isHostParty) return
        val now = getNow()
        val nextSeq = maxOf(now, partyQueue.seq + 1L)
        partyQueue = PartyQueue(seq = nextSeq, index = index, items = items)
        items.getOrNull(index)?.videoId?.let { currentTrackId = it }
        publishJamState()
        recordJamActivity()
        val jamId = activeJamId
        scope.launch(Dispatchers.IO) {
            sendPayloadOverSession(
                ListenTogetherPayload.queueUpdate(
                    jamId = jamId,
                    queue = partyQueue,
                    seq = nextSeq,
                    sentAtMs = now,
                )
            )
        }
    }

    override fun endJam() {
        val jamId = activeJamId
        val myId = selfAccountId().orEmpty()
        val now = getNow()
        val targets = synchronized(partyAddresses) {
            if (partyAddresses.isNotEmpty()) partyAddresses.values.toList()
            else listOfNotNull(activeRecipientAddress)
        }
        val wasHost = isHostParty
        if (targets.isNotEmpty() && messageSender != null) {
            scope.launch(Dispatchers.IO) {
                val payload = if (wasHost) {
                    ListenTogetherPayload.end(jamId = jamId, seq = now, sentAtMs = now)
                } else {
                    ListenTogetherPayload.leave(jamId = jamId, memberId = myId, seq = now, sentAtMs = now)
                }
                for (addr in targets) {
                    sendPayloadToAddress(addr, payload)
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
        synchronized(partyAddresses) {
            partyAddresses.clear()
        }
        activeJamId = null
        activeJamTitle = null
        activePeerName = null
        activeRecipientAddress = null
        isHostParty = false
        hostAccountId = null
        hostOnlyControl = false
        maxMembers = 5
        partyMembers = emptyList()
        partyQueue = PartyQueue()
        hostLeft = false
        waitingForNextTrack = false
        announcedNextTrackId = null
        SessionJamBridge.clearActivity()
        publishJamState()
    }

    fun onJamInviteReceived(
        context: Context,
        threadAddress: Address.Conversable,
        sender: String,
        sentTimestampMs: Long,
        body: String,
    ) {
        init(context)
        val invite = ListenTogetherPayload.parseJamInvite(body) ?: return
        val hostId = invite.hostAccountId.ifBlank { sender }
        val hostName = invite.hostName.ifBlank {
            runCatching { recipientRepository?.getRecipientSync(threadAddress)?.displayName() }.getOrNull().orEmpty()
        }.ifBlank { sender.take(10) }
        val convName = runCatching { recipientRepository?.getRecipientSync(threadAddress)?.displayName() }.getOrNull().orEmpty()
            .ifBlank { hostName }
        synchronized(receivedInvitesMap) {
            receivedInvitesMap[invite.jamId] = ReceivedJamInvite(
                jamId = invite.jamId,
                title = invite.title,
                hostAccountId = hostId,
                hostName = hostName,
                conversationId = threadAddress.address,
                conversationName = convName,
                timestampMs = sentTimestampMs,
            )
            publishReceivedInvitesLocked()
        }
    }

    override fun refreshInvites() {
        val ctx = appContext ?: return
        ensureDependencies(ctx)
        val convRepo = conversationRepository ?: return
        val mmsSmsDb = mmsSmsDatabase ?: return
        val selfId = selfAccountId()
        scope.launch(Dispatchers.IO) {
            val found = LinkedHashMap<String, ReceivedJamInvite>()
            runCatching {
                val threads = convRepo.getConversationList()
                for (thread in threads.take(30)) {
                    val addr = thread.recipient.address as? Address.Conversable ?: continue
                    val convName = thread.recipient.displayName()
                    mmsSmsDb.getConversation(thread.threadId, false).use { cursor ->
                        val reader = mmsSmsDb.readerFor(cursor)
                        var record = reader.next
                        var count = 0
                        while (record != null && count < 40) {
                            count++
                            val body = record.body
                            if (!record.isDeleted && !record.isOutgoing && body.startsWith(ListenTogetherPayload.PREFIX_JAM1)) {
                                ListenTogetherPayload.parseJamInvite(body)?.let { invite ->
                                    val senderId = record.individualRecipient.address.address
                                    val resolvedHost = invite.hostAccountId.ifBlank { senderId }
                                    if (!resolvedHost.equals(selfId, ignoreCase = true) && invite.jamId !in kickedJamIds) {
                                        found[invite.jamId] = ReceivedJamInvite(
                                            jamId = invite.jamId,
                                            title = invite.title,
                                            hostAccountId = resolvedHost,
                                            hostName = invite.hostName.ifBlank { record.individualRecipient.displayName() },
                                            conversationId = addr.address,
                                            conversationName = convName,
                                            timestampMs = record.dateSent,
                                        )
                                    }
                                }
                            }
                            record = reader.next
                        }
                    }
                }
            }
            synchronized(receivedInvitesMap) {
                found.forEach { (k, v) -> receivedInvitesMap.putIfAbsent(k, v) }
                publishReceivedInvitesLocked()
            }
        }
    }

    private fun publishReceivedInvitesLocked() {
        val sorted = receivedInvitesMap.values.sortedByDescending { it.timestampMs }
        SessionJamBridge.updateReceivedInvites(sorted)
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
        if (snodeClock == null || messageSender == null || loginStateRepository == null ||
            conversationRepository == null || recipientRepository == null ||
            threadDatabase == null || smsDatabase == null || mmsSmsDatabase == null
        ) {
            try {
                val entryPoint = EntryPoints.get(context.applicationContext, ListenTogetherEntryPoint::class.java)
                snodeClock = entryPoint.snodeClock()
                messageSender = entryPoint.messageSender()
                loginStateRepository = entryPoint.loginStateRepository()
                conversationRepository = entryPoint.conversationRepository()
                recipientRepository = entryPoint.recipientRepository()
                threadDatabase = entryPoint.threadDatabase()
                smsDatabase = entryPoint.smsDatabase()
                mmsSmsDatabase = entryPoint.mmsSmsDatabase()
                storage = entryPoint.storage()
                proStatusManager = entryPoint.proStatusManager()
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
        engine.startPingLoop()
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
        if (!BuildConfig.DEBUG) return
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
        if (!BuildConfig.DEBUG) return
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
        if (_jamActive.value) {
            publishJamState()
        }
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
        if (hostOnlyControl && !isHostParty) return
        recordJamActivity()
        engine.onUserPlay(positionMs)
    }

    override fun onUserPause(positionMs: Long) {
        if (!_jamActive.value) return
        if (hostOnlyControl && !isHostParty) return
        recordJamActivity()
        engine.onUserPause(positionMs)
    }

    override fun onUserSeek(positionMs: Long) {
        if (!_jamActive.value) return
        if (hostOnlyControl && !isHostParty) return
        recordJamActivity()
        engine.onUserSeek(positionMs)
    }

    override fun onUserTrack(mediaId: String, positionMs: Long) {
        currentTrackId = mediaId
        announcedNextTrackId = null
        waitingForNextTrack = false
        if (!_jamActive.value) return
        if (hostOnlyControl && !isHostParty) return
        publishJamState()
        recordJamActivity()
        engine.onUserTrack(positionMs)
    }

    override fun onHostTrackEnded(nextMediaId: String) {
        if (!_jamActive.value || !isHostParty) return
        currentTrackId = nextMediaId
        announcedNextTrackId = null
        publishJamState()
        recordJamActivity()
        engine.sendTrackWithStartAt(nextMediaId, ListenTogetherSyncEngine.TRACK_TRANSITION_DELAY_MS)
    }

    override fun onGuestTrackEnded() {
        if (!_jamActive.value || isHostParty) return
        engine.onGuestTrackEnded()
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

        if (payload.type == ListenTogetherPayload.TYPE_KICK) {
            markPeerHeard()
            val myId = selfAccountId()
            val matchesJam = payload.id == null || activeJamId == null || payload.id == activeJamId
            if (matchesJam && _jamActive.value && (payload.targetMemberId == null || payload.targetMemberId == myId)) {
                payload.id?.let { kickedJamIds.add(it) }
                clearJamLocalState()
                SessionJamBridge.setError("You were removed from the party")
            }
            return
        }

        if (payload.type == ListenTogetherPayload.TYPE_LEAVE) {
            markPeerHeard()
            val matchesJam = payload.id == null || activeJamId == null || payload.id == activeJamId
            if (matchesJam && _jamActive.value) {
                val leavingId = payload.targetMemberId ?: sender
                val leaverName = partyMembers.firstOrNull { it.memberId == leavingId }?.displayName ?: sender.take(10)
                val leavingIsHost = !isHostParty &&
                    !hostAccountId.isNullOrBlank() &&
                    leavingId.equals(hostAccountId, ignoreCase = true)
                partyMembers = partyMembers.filterNot { it.memberId == leavingId }
                synchronized(partyAddresses) { partyAddresses.remove(leavingId) }
                SessionJamBridge.appendActivity(PartyActivity(action = "left", by = leaverName, atMs = now))
                if (leavingIsHost) {
                    hostLeft = true
                    waitingForNextTrack = false
                    engine.resetSyncState()
                }
                publishJamState()
                if (isHostParty) {
                    broadcastPartyStateAsync()
                }
            }
            return
        }

        if (payload.type == ListenTogetherPayload.TYPE_CONTROL_POLICY) {
            markPeerHeard()
            val matchesJam = payload.id == null || activeJamId == null || payload.id == activeJamId
            if (matchesJam && _jamActive.value) {
                val fromHost = hostAccountId.isNullOrBlank() || sender.equals(hostAccountId, ignoreCase = true)
                if (fromHost) {
                    payload.hostOnlyControl?.let { enabled ->
                        hostOnlyControl = enabled
                        SessionJamBridge.appendActivity(
                            PartyActivity(
                                action = if (enabled) "host_only_on" else "host_only_off",
                                by = activePeerName ?: sender.take(10),
                                atMs = now,
                            )
                        )
                    }
                    payload.maxMembers?.let { maxMembers = it.coerceIn(2, 10) }
                    publishJamState()
                }
            }
            return
        }

        if (payload.type == ListenTogetherPayload.TYPE_QUEUE_UPDATE) {
            markPeerHeard()
            val matchesJam = payload.id == null || activeJamId == null || payload.id == activeJamId
            val incomingQueue = payload.queue
            if (matchesJam && _jamActive.value && incomingQueue != null) {
                val senderIsHost = !hostAccountId.isNullOrBlank() && sender.equals(hostAccountId, ignoreCase = true)
                if (hostOnlyControl && !senderIsHost && !isHostParty) {
                    return
                }
                if (hostOnlyControl && isHostParty && !senderIsHost) {
                    // Reject unauthorized listener edit and send back authoritative party state
                    broadcastPartyStateAsync()
                    return
                }
                if (incomingQueue.seq > partyQueue.seq) {
                    partyQueue = incomingQueue
                    incomingQueue.items.getOrNull(incomingQueue.index)?.videoId?.let { currentTrackId = it }
                    SessionJamBridge.appendActivity(
                        PartyActivity(
                            action = "queue",
                            by = partyMembers.firstOrNull { it.memberId == sender }?.displayName ?: activePeerName ?: sender.take(10),
                            atMs = now,
                        )
                    )
                    publishJamState()
                    if (isHostParty) {
                        scope.launch(Dispatchers.IO) {
                            sendPayloadOverSession(payload)
                        }
                    }
                }
            }
            return
        }

        if (payload.type == ListenTogetherPayload.TYPE_PARTY_STATE) {
            markPeerHeard()
            val matchesJam = payload.id == null || activeJamId == null || payload.id == activeJamId
            if (matchesJam && _jamActive.value) {
                val myId = selfAccountId()
                if (!payload.hostAccountId.isNullOrBlank()) {
                    hostAccountId = payload.hostAccountId
                    isHostParty = (payload.hostAccountId == myId)
                }
                payload.hostOnlyControl?.let { hostOnlyControl = it }
                payload.maxMembers?.let { maxMembers = it.coerceIn(2, 10) }
                payload.members?.let { incomingMembers ->
                    if (myId != null && incomingMembers.none { it.memberId == myId } && !isHostParty && incomingMembers.isNotEmpty()) {
                        // We are not on the authoritative member roster (e.g. rejected/full)
                        if (incomingMembers.size >= maxMembers) {
                            clearJamLocalState()
                            SessionJamBridge.setError("Party is full")
                            return
                        }
                    }
                    partyMembers = incomingMembers
                }
                payload.queue?.let { incomingQ ->
                    if (incomingQ.seq > partyQueue.seq) {
                        partyQueue = incomingQ
                    }
                }
                if (!payload.title.isNullOrBlank()) {
                    activeJamTitle = payload.title
                }
                publishJamState()
                if (payload.trackId.isNotBlank() && payload.trackId != "unknown") {
                    val isScreenOn = (context.getSystemService(Context.POWER_SERVICE) as? PowerManager)?.isInteractive ?: true
                    engine.onEventReceived(
                        sender = sender,
                        payload = payload.copy(type = if (payload.isPlaying) "PLAY" else "TRACK"),
                        timeStr = timeStr,
                        metaSuffix = metaSuffix,
                        isScreenOn = isScreenOn,
                    )
                }
            }
            return
        }

        if (payload.type == ListenTogetherPayload.TYPE_END) {
            markPeerHeard()
            val matchesJam = payload.id == null || activeJamId == null || payload.id == activeJamId
            if (matchesJam && _jamActive.value) {
                val senderIsHost = hostAccountId.isNullOrBlank() || sender.equals(hostAccountId, ignoreCase = true)
                if (isHostParty) {
                    addLog("[$timeStr] Recv: END (jam=${payload.id})$metaSuffix")
                    clearJamLocalState()
                } else if (senderIsHost) {
                    addLog("[$timeStr] Recv: END from host (jam=${payload.id})$metaSuffix")
                    hostLeft = true
                    waitingForNextTrack = false
                    engine.resetSyncState()
                    publishJamState()
                }
            }
            return
        }

        if (payload.type == ListenTogetherPayload.TYPE_JOIN) {
            markPeerHeard()
            val resolvedPeerName = payload.senderName?.takeIf { it.isNotBlank() }
                ?: runCatching { recipientRepository?.getRecipientSync(threadAddress)?.displayName() }.getOrNull()?.takeIf { it.isNotBlank() }
                ?: activePeerName
                ?: sender.take(12)

            val incomingJamId = payload.id ?: activeJamId ?: "jam"
            if (incomingJamId in kickedJamIds) return
            val senderAddr = runCatching { Address.Standard(AccountId(sender)) }.getOrNull() ?: threadAddress

            if (_jamActive.value && isHostParty && activeJamId == incomingJamId) {
                val alreadyMember = partyMembers.any { it.memberId == sender }
                if (!alreadyMember && partyMembers.size >= maxMembers) {
                    scope.launch(Dispatchers.IO) {
                        sendPayloadToAddress(
                            senderAddr,
                            ListenTogetherPayload.kick(jamId = incomingJamId, targetMemberId = sender, seq = now, sentAtMs = now),
                        )
                    }
                    return
                }
                synchronized(partyAddresses) {
                    partyAddresses[sender] = senderAddr
                    partyAddresses[threadAddress.address] = threadAddress
                }
                if (!alreadyMember) {
                    partyMembers = partyMembers + PartyMember(
                        memberId = sender,
                        userId = sender,
                        displayName = resolvedPeerName,
                        isHost = false,
                        connected = true,
                        joinedAtMs = now,
                        lastSeenMs = now,
                    )
                }
                SessionJamBridge.appendActivity(PartyActivity(action = "joined", by = resolvedPeerName, atMs = now))
                recordJamActivity()
                publishJamState()
                broadcastPartyStateAsync()
                addLog("[$timeStr] Recv: JOIN into host jam=$incomingJamId from=$resolvedPeerName$metaSuffix")
                return
            }

            if (activeJamId != null && activeJamId != incomingJamId) {
                engine.resetSyncState()
            }
            val myId = selfAccountId() ?: "self"
            val myName = selfDisplayName()
            synchronized(partyAddresses) {
                partyAddresses[sender] = senderAddr
                partyAddresses[threadAddress.address] = threadAddress
            }
            activeRecipientAddress = threadAddress
            activeJamId = incomingJamId
            activeJamTitle = payload.title ?: activeJamTitle ?: "Listen Together"
            activePeerName = resolvedPeerName
            if (!isHostParty) {
                isHostParty = hostAccountId == myId
            }
            if (partyMembers.isEmpty()) {
                partyMembers = listOf(
                    PartyMember(memberId = sender, userId = sender, displayName = resolvedPeerName, isHost = false, connected = true, joinedAtMs = now, lastSeenMs = now),
                    PartyMember(memberId = myId, userId = myId, displayName = myName, isHost = isHostParty, connected = true, joinedAtMs = now, lastSeenMs = now),
                )
            }
            SessionJamBridge.appendActivity(PartyActivity(action = "joined", by = resolvedPeerName, atMs = now))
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
                return
            }
            val senderIsHost = !hostAccountId.isNullOrBlank() && sender.equals(hostAccountId, ignoreCase = true)
            if (hostOnlyControl && isHostParty && !senderIsHost) {
                broadcastPartyStateAsync()
                return
            }
            if (hostOnlyControl && !isHostParty && !senderIsHost) {
                return
            }
            recordJamActivity()
        }

        if (activeRecipientAddress == null) {
            activeRecipientAddress = threadAddress
        }
        synchronized(partyAddresses) {
            if (partyAddresses.isEmpty()) {
                partyAddresses[threadAddress.address] = threadAddress
            }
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
