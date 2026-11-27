package com.music.bitchord.data.listentogether

import android.content.Context
import android.content.Intent
import androidx.compose.runtime.Immutable
import com.music.bitchord.data.model.Song
import com.music.bitchord.playback.PlaybackService
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Current Session-backed Listen Together jam state observed by BitChord's UI.
 */
@Immutable
data class SessionJamState(
    val active: Boolean = false,
    val jamId: String? = null,
    val title: String? = null,
    val peerAddress: String? = null,
    val peerName: String? = null,
    val currentTrackId: String? = null,
)

/**
 * Snapshot of BitChord's active song and play state for chat cards & jam invites.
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
 * Bridge connecting BitChord's single [PlaybackService] ExoPlayer to Session's
 * [ListenTogetherManager] without creating a second ExoPlayer or circular module deps.
 */
object SessionJamBridge {

    interface PlayerController {
        val isReady: Boolean
        val isPlaying: Boolean
        val playWhenReady: Boolean
        val currentPositionMs: Long
        val playbackSpeed: Float
        val currentMediaId: String?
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
        fun joinJam(conversationId: String, jamId: String, title: String, peerName: String)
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

    private val _playbackSnapshot = MutableStateFlow(SessionPlaybackSnapshot())
    val playbackSnapshot: StateFlow<SessionPlaybackSnapshot> = _playbackSnapshot.asStateFlow()

    val isJamActive: Boolean
        get() = _state.value.active

    @Volatile
    var backend: JamBackend? = null

    @Volatile
    var appContext: Context? = null

    @Volatile
    private var attachedController: PlayerController? = null

    @Volatile
    private var pendingAction: ((PlayerController) -> Unit)? = null

    fun updateState(newState: SessionJamState) {
        _state.value = newState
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

    fun joinJam(conversationId: String, jamId: String, title: String, peerName: String) {
        ensurePlaybackServiceStarted()
        backend?.joinJam(conversationId, jamId, title, peerName)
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
