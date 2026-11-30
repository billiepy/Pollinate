/* Copyright (C) 2013 Open Whisper Systems
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <http://www.gnu.org/licenses/>.
 */
package org.thoughtcrime.securesms

import android.app.Application
import android.content.Context
import android.content.Intent
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat
import androidx.hilt.work.HiltWorkerFactory
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ProcessLifecycleOwner
import androidx.work.Configuration
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import dagger.Lazy
import dagger.hilt.EntryPoints
import dagger.hilt.android.HiltAndroidApp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.GlobalScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import network.loki.messenger.BuildConfig
import network.loki.messenger.R
import network.loki.messenger.libsession_util.util.LogLevel
import network.loki.messenger.libsession_util.util.Logger
import org.conscrypt.Conscrypt
import org.session.libsession.messaging.MessagingModuleConfiguration
import org.session.libsession.messaging.MessagingModuleConfiguration.Companion.configure
import org.session.libsession.utilities.TextSecurePreferences
import org.session.libsignal.utilities.Log
import org.thoughtcrime.securesms.auth.LoginStateRepository
import org.thoughtcrime.securesms.crypto.AttachmentSecretProvider
import org.thoughtcrime.securesms.debugmenu.DebugActivity
import org.thoughtcrime.securesms.debugmenu.DebugLogger
import org.thoughtcrime.securesms.dependencies.DatabaseComponent
import org.thoughtcrime.securesms.dependencies.DatabaseModule.init
import org.thoughtcrime.securesms.dependencies.OnAppStartupComponents
import org.thoughtcrime.securesms.emoji.EmojiSource.Companion.refresh
import org.thoughtcrime.securesms.glide.RemoteFileLoader
import org.thoughtcrime.securesms.logging.AndroidLogger
import org.thoughtcrime.securesms.logging.PersistentLogger
import org.thoughtcrime.securesms.logging.UncaughtExceptionLogger
import org.thoughtcrime.securesms.providers.BlobUtils
import org.thoughtcrime.securesms.service.KeyCachingService
import org.webrtc.PeerConnectionFactory
import org.webrtc.PeerConnectionFactory.InitializationOptions
import java.security.Security
import javax.inject.Inject
import javax.inject.Provider
import kotlin.concurrent.Volatile

/**
 * Will be called once when the TextSecure process is created.
 *
 *
 * We're using this as an insertion point to patch up the Android PRNG disaster,
 * to initialize the job manager, and to check for GCM registration freshness.
 *
 * @author Moxie Marlinspike
 */
@HiltAndroidApp
class ApplicationContext : Application(), DefaultLifecycleObserver, Configuration.Provider, SingletonImageLoader.Factory {
    @Inject lateinit var messagingModuleConfiguration: Lazy<MessagingModuleConfiguration>
    @Inject lateinit var workerFactory: Lazy<HiltWorkerFactory>

    @Inject lateinit var startupComponents: Lazy<OnAppStartupComponents>
    @Inject lateinit var persistentLogger: Lazy<PersistentLogger>
    @Inject lateinit var debugLogger: Lazy<DebugLogger>
    @Inject lateinit var textSecurePreferences: Lazy<TextSecurePreferences>

    @Inject lateinit var imageLoaderProvider: Provider<ImageLoader>

    // Exist purely because Glide doesn't support Hilt injection
    @Inject
    lateinit var remoteFileLoader: Provider<RemoteFileLoader>

    @Inject
    lateinit var loginStateRepository: Lazy<LoginStateRepository>

    @Inject
    lateinit var attachmentSecretProvider: AttachmentSecretProvider

    @Inject
    lateinit var sessionChatRepository: Lazy<org.thoughtcrime.securesms.bitchord.SessionChatRepository>

    @Inject
    lateinit var audioPlaybackManager: Lazy<org.thoughtcrime.securesms.audio.AudioPlaybackManager>


    @Volatile
    var isAppVisible: Boolean = false

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder()
            .setWorkerFactory(workerFactory.get())
            .build()

    override fun getSystemService(name: String): Any? {
        if (MessagingModuleConfiguration.MESSAGING_MODULE_SERVICE == name) {
            return messagingModuleConfiguration.get()
        }

        return super.getSystemService(name)
    }

    @get:Deprecated(message = "Use proper DI to inject this component")
    val databaseComponent: DatabaseComponent
        get() = EntryPoints.get(
            applicationContext,
            DatabaseComponent::class.java
        )



    override fun onCreate() {
        init(this)
        configure(this)
        super<Application>.onCreate()

        initializeSecurityProvider()
        initializeLogging()
        initializeCrashHandling()
        com.music.bitchord.PollinateInit.onCreate(this)
        org.thoughtcrime.securesms.listentogether.ListenTogetherManager.init(this)
        com.music.bitchord.data.chat.ChatBackend.repository = sessionChatRepository.get()
        com.music.bitchord.data.chat.ChatBackend.settingsNavigator = object : com.music.bitchord.data.chat.SessionSettingsNavigator {
            private fun launch(ctx: android.content.Context, cls: Class<*>) {
                val intent = Intent(ctx, cls).apply {
                    if (ctx !is android.app.Activity) {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                }
                ctx.startActivity(intent)
            }

            override fun openProfilePhotoSettings(context: android.content.Context) =
                launch(context, org.thoughtcrime.securesms.preferences.SettingsActivity::class.java)

            override fun openQrScanner(context: android.content.Context) =
                launch(context, org.thoughtcrime.securesms.preferences.QRCodeActivity::class.java)

            override fun openNotifications(context: android.content.Context) =
                launch(context, org.thoughtcrime.securesms.preferences.NotificationSettingsActivity::class.java)

            override fun openPrivacy(context: android.content.Context) =
                launch(context, org.thoughtcrime.securesms.preferences.PrivacySettingsActivity::class.java)

            override fun openConversations(context: android.content.Context) =
                launch(context, org.thoughtcrime.securesms.preferences.ChatSettingsActivity::class.java)

            override fun openBlockedContacts(context: android.content.Context) =
                launch(context, org.thoughtcrime.securesms.preferences.BlockedContactsActivity::class.java)

            override fun openRecoveryPassword(context: android.content.Context) =
                launch(context, org.thoughtcrime.securesms.recoverypassword.RecoveryPasswordActivity::class.java)

            override fun openOnionPath(context: android.content.Context) =
                launch(context, org.thoughtcrime.securesms.home.PathActivity::class.java)

            override fun openHelp(context: android.content.Context) =
                launch(context, org.thoughtcrime.securesms.preferences.HelpSettingsActivity::class.java)
        }
        com.music.bitchord.data.chat.ChatBackend.mediaBridge = object : com.music.bitchord.data.chat.ChatMediaBridge {
            private val playbackScope = kotlinx.coroutines.CoroutineScope(Dispatchers.Default + SupervisorJob())
            private val messageIdAliases = java.util.concurrent.ConcurrentHashMap<org.thoughtcrime.securesms.database.model.MessageId, String>()
            private val playbackSnapshotFlow: StateFlow<com.music.bitchord.data.chat.AudioPlaybackSnapshot> by lazy {
                audioPlaybackManager.get().playbackState.map { st ->
                    when (st) {
                        is org.thoughtcrime.securesms.audio.model.AudioPlaybackState.Idle ->
                            com.music.bitchord.data.chat.AudioPlaybackSnapshot(speed = st.playbackSpeed)
                        is org.thoughtcrime.securesms.audio.model.AudioPlaybackState.Active.Playing ->
                            com.music.bitchord.data.chat.AudioPlaybackSnapshot(
                                activeMessageId = messageIdAliases[st.playable.messageId]
                                    ?: if (st.playable.messageId.mms) "mms:${st.playable.messageId.id}" else "sms:${st.playable.messageId.id}",
                                uri = st.playable.uri.toString(),
                                isPlaying = true,
                                positionMs = st.positionMs,
                                durationMs = st.durationMs.coerceAtLeast(st.playable.durationMs),
                                speed = st.playbackSpeed,
                            )
                        is org.thoughtcrime.securesms.audio.model.AudioPlaybackState.Active.Paused ->
                            com.music.bitchord.data.chat.AudioPlaybackSnapshot(
                                activeMessageId = messageIdAliases[st.playable.messageId]
                                    ?: if (st.playable.messageId.mms) "mms:${st.playable.messageId.id}" else "sms:${st.playable.messageId.id}",
                                uri = st.playable.uri.toString(),
                                isPlaying = false,
                                positionMs = st.positionMs,
                                durationMs = st.durationMs.coerceAtLeast(st.playable.durationMs),
                                speed = st.playbackSpeed,
                            )
                        is org.thoughtcrime.securesms.audio.model.AudioPlaybackState.Active.Loading ->
                            com.music.bitchord.data.chat.AudioPlaybackSnapshot(
                                activeMessageId = messageIdAliases[st.playable.messageId]
                                    ?: if (st.playable.messageId.mms) "mms:${st.playable.messageId.id}" else "sms:${st.playable.messageId.id}",
                                uri = st.playable.uri.toString(),
                                isPlaying = true,
                                positionMs = 0L,
                                durationMs = st.playable.durationMs.coerceAtLeast(0L),
                                speed = st.playbackSpeed,
                            )
                        is org.thoughtcrime.securesms.audio.model.AudioPlaybackState.Active.Error ->
                            com.music.bitchord.data.chat.AudioPlaybackSnapshot(speed = st.playbackSpeed)
                    }
                }.stateIn(
                    playbackScope,
                    SharingStarted.Eagerly,
                    com.music.bitchord.data.chat.AudioPlaybackSnapshot(),
                )
            }

            override fun createCameraCaptureUri(context: android.content.Context): android.net.Uri? {
                return runCatching {
                    val dir = org.session.libsignal.utilities.ExternalStorageUtil.getImageDir(context)
                    val file = java.io.File.createTempFile("pollinate-cam-", ".jpg", dir)
                    org.thoughtcrime.securesms.util.FileProviderUtil.getUriFor(context, file)
                }.getOrNull()
            }

            override fun createGifPickerIntent(context: android.content.Context): Intent {
                return Intent(context, org.thoughtcrime.securesms.giph.ui.GiphyActivity::class.java).apply {
                    putExtra(org.thoughtcrime.securesms.giph.ui.GiphyActivity.EXTRA_IS_MMS, false)
                }
            }

            override fun startVoiceRecording(
                scope: kotlinx.coroutines.CoroutineScope,
                context: android.content.Context,
            ): com.music.bitchord.data.chat.VoiceRecordingSession? {
                return runCatching {
                    val startMs = System.currentTimeMillis()
                    val handle = org.thoughtcrime.securesms.audio.recordAudio(scope, context)
                    object : com.music.bitchord.data.chat.VoiceRecordingSession {
                        override suspend fun stopAndGetUri(): Triple<String, Long, Long>? {
                            val elapsed = System.currentTimeMillis() - startMs
                            if (!org.thoughtcrime.securesms.util.MediaUtil.voiceMessageMeetsMinimumDuration(elapsed)) {
                                handle.cancel()
                                return null
                            }
                            return runCatching {
                                val res = handle.stop()
                                Triple(
                                    android.net.Uri.fromFile(res.file).toString(),
                                    res.duration.inWholeMilliseconds,
                                    res.length,
                                )
                            }.getOrNull()
                        }

                        override fun cancel() {
                            handle.cancel()
                        }
                    }
                }.getOrNull()
            }

            override fun observeAudioPlayback(): StateFlow<com.music.bitchord.data.chat.AudioPlaybackSnapshot> =
                playbackSnapshotFlow

            override fun toggleVoicePlayback(
                messageId: String,
                uriString: String,
                attachmentId: Long?,
                durationMs: Long,
            ) {
                val parsedMsgId = parseAudioMessageId(messageId)
                messageIdAliases[parsedMsgId] = messageId
                val mgr = audioPlaybackManager.get()
                if (mgr.isActive(parsedMsgId)) {
                    mgr.togglePlayPause()
                } else {
                    val parsedUri = android.net.Uri.parse(uriString)
                    val playable = org.thoughtcrime.securesms.audio.model.PlayableAudio(
                        messageId = parsedMsgId,
                        uri = parsedUri,
                        thread = org.session.libsession.utilities.Address.Standard(
                            org.session.libsignal.utilities.AccountId("05" + "0".repeat(64))
                        ),
                        isVoiceNote = true,
                        durationMs = durationMs,
                        senderName = null,
                        filename = "voice.aac",
                        avatar = null,
                    )
                    mgr.play(playable)
                }
            }

            override fun seekVoicePlayback(positionMs: Long) {
                audioPlaybackManager.get().seekTo(positionMs)
            }

            override fun setVoicePlaybackSpeed(speed: Float) {
                audioPlaybackManager.get().setPlaybackSpeed(speed)
            }

            override suspend fun fetchLinkPreview(url: String): com.music.bitchord.data.chat.EmbeddedLinkPreview? {
                if (!textSecurePreferences.get().isLinkPreviewsEnabled()) return null
                return withContext(Dispatchers.Main) {
                    suspendCancellableCoroutine { cont ->
                        val repo = org.thoughtcrime.securesms.linkpreview.LinkPreviewRepository()
                        val req = repo.getLinkPreview(this@ApplicationContext, url) { lp ->
                            if (cont.isActive) {
                                val mapped = lp?.let {
                                    com.music.bitchord.data.chat.EmbeddedLinkPreview(
                                        url = it.url,
                                        title = it.title,
                                        description = "",
                                        domain = android.net.Uri.parse(it.url).host.orEmpty().removePrefix("www."),
                                        thumbnailUri = it.thumbnail?.dataUri?.toString(),
                                    )
                                }
                                cont.resumeWith(Result.success(mapped))
                            }
                        }
                        cont.invokeOnCancellation { runCatching { req.cancel() } }
                    }
                }
            }

            override suspend fun extractWaveform(uriString: String): List<Float> = withContext(Dispatchers.IO) {
                runCatching {
                    val uri = android.net.Uri.parse(uriString)
                    val stream = org.thoughtcrime.securesms.mms.PartAuthority.getAttachmentStream(this@ApplicationContext, uri)
                        ?: return@runCatching emptyList()
                    stream.use { input ->
                        val bytes = input.readBytes()
                        if (bytes.isEmpty()) return@runCatching emptyList()
                        val bars = 28
                        val chunkSize = (bytes.size / bars).coerceAtLeast(1)
                        List(bars) { idx ->
                            val start = idx * chunkSize
                            val end = (start + chunkSize).coerceAtMost(bytes.size)
                            var sum = 0L
                            var count = 0
                            var i = start
                            while (i < end) {
                                sum += kotlin.math.abs(bytes[i].toInt())
                                count++
                                i += (chunkSize / 32).coerceAtLeast(1)
                            }
                            val avg = if (count > 0) sum.toFloat() / (count * 128f) else 0.3f
                            avg.coerceIn(0.18f, 1.0f)
                        }
                    }
                }.getOrDefault(emptyList())
            }

            private fun parseAudioMessageId(raw: String): org.thoughtcrime.securesms.database.model.MessageId {
                val parts = raw.split(':', limit = 2)
                if (parts.size == 2) {
                    val num = parts[1].toLongOrNull()
                    if (num != null) {
                        return org.thoughtcrime.securesms.database.model.MessageId(num, parts[0] == "mms")
                    }
                }
                return org.thoughtcrime.securesms.database.model.MessageId(raw.hashCode().toLong(), true)
            }
        }
        ProcessLifecycleOwner.get().lifecycle.addObserver(this)

        initializeWebRtc()
        initializeBlobProvider()
        refresh(this)

        // add our shortcut debug menu if we are not in a release build
        if (BuildConfig.BUILD_TYPE != "release" && BuildConfig.BUILD_TYPE != "prod") {
            // add the config settings shortcut
            val intent = Intent(this, DebugActivity::class.java)
            intent.setAction(Intent.ACTION_VIEW)

            val shortcut = ShortcutInfoCompat.Builder(this, "shortcut_debug_menu")
                .setShortLabel("Debug Menu")
                .setLongLabel("Debug Menu")
                .setIcon(IconCompat.createWithResource(this, R.drawable.ic_settings))
                .setIntent(intent)
                .build()

            ShortcutManagerCompat.pushDynamicShortcut(this, shortcut)
        }


        // Once we have done initialisation, access the lazy dependencies so we make sure
        // they are initialised.
        workerFactory.get()

        // Defer the app started callback until next frame
        GlobalScope.launch {
            withContext(Dispatchers.Main) {
                startupComponents.get()
                    .onPostAppStarted()
            }
        }
    }

    override fun onStart(owner: LifecycleOwner) {
        isAppVisible = true
        Log.i(TAG, "App is now visible.")
        KeyCachingService.onAppForegrounded(this)
    }

    override fun onStop(owner: LifecycleOwner) {
        isAppVisible = false
        Log.i(TAG, "App is no longer visible.")
        KeyCachingService.onAppBackgrounded(this)
    }

    override fun newImageLoader(context: PlatformContext): ImageLoader {
        return imageLoaderProvider.get()
    }

    // Loki
    private fun initializeSecurityProvider() {
        val conscryptPosition = Security.insertProviderAt(Conscrypt.newProvider(), 0)
        Log.i(TAG, "Installed Conscrypt provider: $conscryptPosition")

        if (conscryptPosition < 0) {
            Log.w(TAG, "Did not install Conscrypt provider. May already be present.")
        }
    }

    private fun initializeLogging() {
        Log.initialize(AndroidLogger(), persistentLogger.get(), debugLogger.get())
        Logger.addLogger(object : Logger {
            private val tag = "LibSession"

            override fun log(message: String, category: String, level: LogLevel) {
                when (level) {
                    Logger.LOG_LEVEL_INFO -> Log.i(tag, "$category: $message")
                    Logger.LOG_LEVEL_DEBUG -> Log.d(tag, "$category: $message")
                    Logger.LOG_LEVEL_WARN -> Log.w(tag, "$category: $message")
                    Logger.LOG_LEVEL_ERROR -> Log.e(tag, "$category: $message")
                    Logger.LOG_LEVEL_CRITICAL -> Log.wtf(tag, "$category: $message")
                    Logger.LOG_LEVEL_OFF -> {}
                    else -> Log.v(tag, "$category: $message")
                }
            }
        })
    }

    private fun initializeCrashHandling() {
        val originalHandler = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler(UncaughtExceptionLogger(originalHandler!!))
    }

    private fun initializeWebRtc() {
        try {
            PeerConnectionFactory.initialize(
                InitializationOptions.builder(this).createInitializationOptions()
            )
        } catch (e: UnsatisfiedLinkError) {
            Log.w(TAG, e)
        }
    }

    private fun initializeBlobProvider() {
        GlobalScope.launch(Dispatchers.IO) {
            BlobUtils.getInstance().onSessionStart(this@ApplicationContext)
        }
    }
     // endregion

    companion object {
        const val PREFERENCES_NAME: String = "SecureSMS-Preferences"

        private val TAG: String = ApplicationContext::class.java.simpleName

        @JvmStatic
        fun getInstance(context: Context): ApplicationContext {
            return context.applicationContext as ApplicationContext
        }
    }
}
