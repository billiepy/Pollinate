package app.pollinate.data.listentogether

import android.content.Context
import android.content.Intent
import androidx.compose.runtime.Immutable
import app.pollinate.data.model.Song
import app.pollinate.playback.PlaybackService
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Invite received over Session (`\u2063JAM1:`) shown in the Listen Together Join sheet.
 */
@Immutable
data class ReceivedJamInvite(
    val jamId: String,
    val title: String,
    val hostAccountId: String,
    val hostName: String,
    val conversationId: String,
    val conversationName: String,
    val timestampMs: Long = 0L,
)

/**
 * Current Session-backed Listen Together jam state observed by Pollinate's UI.
 */
@Immutable
data class SessionJamState(
    val active: Boolean = false,
    val jamId: String? = null,
    val title: String? = null,
    val peerAddress: String? = null,
    val peerName: String? = null,
    val currentTrackId: String? = null,
    val inviteCode: String? = null,
    val hostAccountId: String? = null,
    val myAccountId: String? = null,
    val isHost: Boolean = false,
    val hostOnlyControl: Boolean = false,
    val maxMembers: Int = 5,
    val members: List<PartyMember> = emptyList(),
    val queue: PartyQueue = PartyQueue(),
    val rttMs: Long? = null,
    val hostLeft: Boolean = false,
    val waitingForNextTrack: Boolean = false,
    val announcedNextTrackId: String? = null,
) {
    val controlsLocked: Boolean
        get() = active && hostOnlyControl && !isHost

    val you: PartyMember?
        get() = members.firstOrNull { it.memberId == myAccountId }
            ?: members.firstOrNull { it.isHost == isHost }

    val hostName: String?
        get() = members.firstOrNull { it.isHost }?.displayName?.takeIf { it.isNotBlank() }
            ?: peerName?.takeIf { it.isNotBlank() }

    fun toLegacyPartyState(isPlaying: Boolean, positionMs: Long, anchorMs: Long): ListenTogether.State {
        if (!active) return ListenTogether.State()
        val activeTrack = queue.items.getOrNull(queue.index)
            ?: currentTrackId?.let { PartyTrack(videoId = it) }
        return ListenTogether.State(
            code = inviteCode ?: jamId,
            you = you,
            members = members,
            maxMembers = maxMembers,
            hostOnlyControl = hostOnlyControl,
            playback = PartyPlayback(
                seq = queue.seq,
                track = activeTrack,
                queueSeq = queue.seq,
                queueLength = queue.items.size,
                queueIndex = queue.index,
                isPlaying = isPlaying,
                positionMs = positionMs,
                anchorMs = anchorMs,
                effectivePositionMs = positionMs,
                startedBy = hostAccountId,
                startedByName = hostName,
            ),
            queue = queue,
            connection = ListenTogether.Connection.LIVE,
            clockSynced = true,
            roundTripMs = rttMs ?: 0L,
        )
    }
}

/**
 * Snapshot of Pollinate's active song and play state for chat cards & jam invites.
 */
@Immutable
data class SessionPlaybackSnapshot(
    val mediaId: String? = null,
    val title: String? = null,
    val artist: String? = null,
    val durationMs: Long = 0L,
    val thumbUrl: String? = null,
    val isPlaying: Boolean = false,
)

/**
 * Bridge connecting Pollinate's single [PlaybackService] ExoPlayer to Session's
 * [ListenTogetherManager] without creating a second ExoPlayer or circular module deps.
 */
object SessionJamBridge {

    interface PlayerController {
        val isReady: Boolean
        val isPlaying: Boolean
        val playWhenReady: Boolean
        val currentPositionMs: Long
        val durationMs: Long
            get() = 0L
        val playbackSpeed: Float
        val currentMediaId: String?
        fun nextTrackInQueueId(): String? = null
        fun play()
        fun pause()
        fun seekTo(positionMs: Long)
        fun setPlaybackSpeed(speed: Float)
        fun loadTrack(
            mediaId: String,
            title: String?,
            artist: String?,
            durationMs: Long?,
            thumbUrl: String?,
            autoPlay: Boolean,
        )
        fun currentQueueSnapshot(): Pair<List<PartyTrack>, Int> = emptyList<PartyTrack>() to -1
    }

    interface JamBackend {
        fun attachPlayer(controller: PlayerController?)
        fun detachPlayer(controller: PlayerController?)
        fun onPlayerReady()
        fun onTrackLoading()
        fun onPlaybackStateChanged(isPlaying: Boolean)
        fun onUserPlay(positionMs: Long)
        fun onUserPause(positionMs: Long)
        fun onUserSeek(positionMs: Long)
        fun onUserTrack(mediaId: String, positionMs: Long)
        fun onHostTrackEnded(nextMediaId: String) {}
        fun onGuestTrackEnded() {}
        fun onLocalQueueChanged(items: List<PartyTrack>, index: Int) {}
        fun joinJam(conversationId: String, jamId: String, title: String, peerName: String)
        suspend fun createParty(conversationIds: List<String>, title: String, maxMembers: Int): Result<String> =
            Result.failure(IllegalStateException("Unavailable"))
        suspend fun joinByCode(code: String): Result<String> =
            Result.failure(IllegalStateException("Unavailable"))
        suspend fun acceptInvite(invite: ReceivedJamInvite): Result<String> =
            Result.failure(IllegalStateException("Unavailable"))
        fun setHostOnlyControl(enabled: Boolean) {}
        fun setMaxMembers(maxMembers: Int) {}
        fun kickMember(memberId: String) {}
        fun refreshInvites() {}
        fun endJam()
        fun playSongCard(
            mediaId: String?,
            title: String,
            artist: String,
            durationMs: Long,
            thumbUrl: String?,
        )
    }

    private val _state = MutableStateFlow(SessionJamState())
    val state: StateFlow<SessionJamState> = _state.asStateFlow()

    private val _receivedInvites = MutableStateFlow<List<ReceivedJamInvite>>(emptyList())
    val receivedInvites: StateFlow<List<ReceivedJamInvite>> = _receivedInvites.asStateFlow()

    private val _activity = MutableStateFlow<List<PartyActivity>>(emptyList())
    val activity: StateFlow<List<PartyActivity>> = _activity.asStateFlow()

    private val _playbackSnapshot = MutableStateFlow(SessionPlaybackSnapshot())
    val playbackSnapshot: StateFlow<SessionPlaybackSnapshot> = _playbackSnapshot.asStateFlow()

    val isJamActive: Boolean
        get() = _state.value.active

    val controlsLocked: Boolean
        get() = _state.value.controlsLocked

    @Volatile
    var backend: JamBackend? = null

    @Volatile
    var appContext: Context? = null

    @Volatile
    var onPrefetchNextTrack: ((String) -> Unit)? = null

    @Volatile
    private var attachedController: PlayerController? = null

    @Volatile
    private var pendingAction: ((PlayerController) -> Unit)? = null

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()

    fun updateState(newState: SessionJamState) {
        _state.value = newState
    }

    fun updateReceivedInvites(invites: List<ReceivedJamInvite>) {
        _receivedInvites.value = invites
    }

    fun appendActivity(entry: PartyActivity) {
        _activity.value = (listOf(entry) + _activity.value).take(100)
    }

    fun clearActivity() {
        _activity.value = emptyList()
    }

    fun setError(message: String?) {
        _error.value = message
    }

    fun updatePlaybackSnapshot(song: Song?, durationMs: Long, isPlaying: Boolean) {
        _playbackSnapshot.value = SessionPlaybackSnapshot(
            mediaId = song?.videoId,
            title = song?.title,
            artist = song?.artist,
            durationMs = durationMs.coerceAtLeast(0L),
            thumbUrl = song?.thumbnailUrl,
            isPlaying = isPlaying,
        )
    }

    fun ensurePlaybackServiceStarted() {
        val ctx = appContext ?: return
        runCatching {
            ctx.startService(Intent(ctx, PlaybackService::class.java))
        }
    }

    fun currentController(): PlayerController? = attachedController

    fun runWithPlayerOrQueue(action: (PlayerController) -> Unit) {
        val controller = attachedController
        if (controller != null) {
            action(controller)
        } else {
            pendingAction = action
            ensurePlaybackServiceStarted()
        }
    }

    fun attachPlayer(controller: PlayerController?) {
        attachedController = controller
        backend?.attachPlayer(controller)
        if (controller != null) {
            val queued = pendingAction
            pendingAction = null
            queued?.invoke(controller)
        }
    }

    fun detachPlayer(controller: PlayerController?) {
        if (attachedController === controller) {
            attachedController = null
        }
        backend?.detachPlayer(controller)
    }

    fun onPlayerReady() {
        backend?.onPlayerReady()
    }

    fun onTrackLoading() {
        backend?.onTrackLoading()
    }

    fun onPlaybackStateChanged(isPlaying: Boolean) {
        backend?.onPlaybackStateChanged(isPlaying)
    }

    fun onUserPlay(positionMs: Long) {
        backend?.onUserPlay(positionMs)
    }

    fun onUserPause(positionMs: Long) {
        backend?.onUserPause(positionMs)
    }

    fun onUserSeek(positionMs: Long) {
        backend?.onUserSeek(positionMs)
    }

    fun onUserTrack(mediaId: String, positionMs: Long) {
        backend?.onUserTrack(mediaId, positionMs)
    }

    fun onHostTrackEnded(nextMediaId: String) {
        backend?.onHostTrackEnded(nextMediaId)
    }

    fun onGuestTrackEnded() {
        backend?.onGuestTrackEnded()
    }

    fun notifyPrefetchNextTrack(mediaId: String) {
        onPrefetchNextTrack?.invoke(mediaId)
    }

    fun onLocalQueueChanged(items: List<PartyTrack>, index: Int) {
        backend?.onLocalQueueChanged(items, index)
    }

    fun joinJam(conversationId: String, jamId: String, title: String, peerName: String) {
        ensurePlaybackServiceStarted()
        backend?.joinJam(conversationId, jamId, title, peerName)
    }

    suspend fun createParty(
        conversationIds: List<String>,
        title: String,
        maxMembers: Int,
    ): Result<String> {
        ensurePlaybackServiceStarted()
        val b = backend ?: return Result.failure(IllegalStateException("Session jam backend unavailable"))
        return b.createParty(conversationIds, title, maxMembers)
    }

    suspend fun joinByCode(code: String): Result<String> {
        ensurePlaybackServiceStarted()
        val b = backend ?: return Result.failure(IllegalStateException("Session jam backend unavailable"))
        return b.joinByCode(code)
    }

    suspend fun acceptInvite(invite: ReceivedJamInvite): Result<String> {
        ensurePlaybackServiceStarted()
        val b = backend ?: return Result.failure(IllegalStateException("Session jam backend unavailable"))
        return b.acceptInvite(invite)
    }

    fun setHostOnlyControl(enabled: Boolean) {
        backend?.setHostOnlyControl(enabled)
    }

    fun setMaxMembers(maxMembers: Int) {
        backend?.setMaxMembers(maxMembers)
    }

    fun kickMember(memberId: String) {
        backend?.kickMember(memberId)
    }

    fun refreshInvites() {
        backend?.refreshInvites()
    }

    fun endJam() {
        backend?.endJam()
    }

    fun playSongCard(
        mediaId: String?,
        title: String,
        artist: String,
        durationMs: Long,
        thumbUrl: String?,
    ) {
        val b = backend
        if (b != null) {
            b.playSongCard(mediaId, title, artist, durationMs, thumbUrl)
        } else if (!mediaId.isNullOrBlank()) {
            runWithPlayerOrQueue { controller ->
                if (controller.currentMediaId == mediaId && controller.isPlaying) {
                    controller.pause()
                } else {
                    controller.loadTrack(mediaId, title, artist, durationMs, thumbUrl, autoPlay = true)
                }
            }
        }
    }
}
