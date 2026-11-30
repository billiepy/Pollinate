package com.music.bitchord

import android.app.Application
import android.content.Context
import androidx.annotation.OptIn
import androidx.appcompat.app.AppCompatDelegate
import androidx.media3.common.util.UnstableApi
import coil3.ImageLoader
import coil3.SingletonImageLoader
import coil3.disk.DiskCache
import coil3.disk.directory
import coil3.network.okhttp.OkHttpNetworkFetcherFactory
import coil3.request.allowHardware
import coil3.request.crossfade
import coil3.svg.SvgDecoder
import com.music.bitchord.auth.AuthStore
import com.music.bitchord.data.DebugLog
import com.music.bitchord.data.YouTubeThumbnailFallback
import com.music.bitchord.data.canvas.CanvasCache
import com.music.bitchord.data.canvas.SpotifyToken
import com.music.bitchord.data.innertube.AndroidStreamHooks
import com.music.bitchord.data.innertube.Innertube
import com.music.bitchord.data.listentogether.ListenTogether
import com.music.bitchord.data.lyrics.LyricsTranslation
import com.music.bitchord.data.scrobbling.LastFM
import com.music.bitchord.data.scrobbling.ScrobbleRetry
import com.music.bitchord.data.settings.AppSettings
import com.music.bitchord.data.settings.SearchHistory
import com.music.bitchord.data.smb.SmbCoverFetcher
import com.music.bitchord.data.sources.SourceRegistry
import com.music.bitchord.data.spotify.SpotifyLibrary
import com.music.bitchord.data.stats.ArtistFacts
import com.music.bitchord.data.stats.ListeningStats
import com.music.bitchord.data.webdav.WebDavCoilAuth
import com.music.bitchord.download.Downloads
import com.music.bitchord.download.PlaylistSync
import com.music.bitchord.playback.AudioCache
import com.music.bitchord.playback.BoundedContextPersistence
import com.music.bitchord.playback.LastPlayed
import com.music.bitchord.playback.OriginalVersion
import com.music.bitchord.ui.player.AndroidPlayerHost
import com.music.bitchord.ui.player.PlayerPlatform
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import kotlin.concurrent.thread

/**
 * Plain initializer replacing PollinateApplication when Pollinate is embedded
 * inside Session's ApplicationContext.
 */
object PollinateInit {

    @Volatile
    lateinit var authStore: AuthStore
        private set

    private val coilHttpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .addInterceptor { chain ->
                chain.proceed(
                    chain.request().newBuilder()
                        .header(
                            "User-Agent",
                            "Pollinate/${BuildConfig.VERSION_NAME} (Android; +https://github.com/billiepy/Pollinate)",
                        )
                        .build(),
                )
            }
            .build()
    }

    private fun emulatedGpu(): Boolean =
        listOf("/vendor/lib64", "/vendor/lib", "/system/lib64", "/system/lib")
            .any { java.io.File("$it/egl/libEGL_emulation.so").exists() }

    /**
     * Merges Pollinate's Coil artwork fetchers, SVG decoder, and artwork disk cache
     * onto the host Application's shared ImageLoader.
     */
    fun configureCoil(builder: ImageLoader.Builder, context: Context): ImageLoader.Builder =
        builder
            .components {
                add(WebDavCoilAuth())
                add(YouTubeThumbnailFallback())
                add(SmbCoverFetcher.Factory())
                add(SvgDecoder.Factory())
                add(OkHttpNetworkFetcherFactory(callFactory = { coilHttpClient }))
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(context.cacheDir.resolve("image_cache"))
                    .maxSizeBytes(100L * 1024 * 1024)
                    .build()
            }
            .crossfade(200)
            .allowHardware(!emulatedGpu())

    @OptIn(UnstableApi::class)
    fun onCreate(app: Application) {
        if (!BuildConfig.DEBUG) System.setProperty("slf4j.internal.verbosity", "ERROR")

        AndroidStreamHooks.installEarly()
        PlayerPlatform.install(AndroidPlayerHost(app))
        com.music.bitchord.ui.AppUi.install(com.music.bitchord.ui.AndroidAppUiHost)

        if (BuildConfig.DEBUG) {
            DebugLog.sink = DebugLog.Sink { level, tag, message, error ->
                when (level) {
                    'D' -> android.util.Log.d(tag, message, error)
                    'I' -> android.util.Log.i(tag, message, error)
                    'W' -> android.util.Log.w(tag, message, error)
                    else -> android.util.Log.e(tag, message, error)
                }
            }
        } else {
            androidx.media3.common.util.Log.setLogLevel(androidx.media3.common.util.Log.LOG_LEVEL_OFF)
        }

        SpotifyLibrary.auth = SpotifyLibrary.Auth {
            SpotifyToken.accessToken()?.let { SpotifyLibrary.Tokens(it, SpotifyToken.clientToken()) }
        }

        Innertube.appLanguage = { AppCompatDelegate.getApplicationLocales().get(0)?.toLanguageTag() }
        migrateScriptOnlyAppLocale()
        LyricsTranslation.cacheDir = app.cacheDir

        authStore = AuthStore(app)
        val backgroundInit = thread(name = "pollinate-startup-init") {
            SourceRegistry.init(app)
            AndroidStreamHooks.initInnerTubeX(app)
            CanvasCache.init(app)
        }

        val restoredSession = authStore.activeSession
        if (restoredSession != null && authStore.activeAccountId == null) {
            authStore.select(restoredSession.accountId, restoredSession.activeProfileId)
        }
        authStore.cookie = restoredSession?.cookie
        Innertube.cookie = restoredSession?.cookie
        if (restoredSession != null) {
            restoredSession.profiles.firstOrNull { it.profileId == restoredSession.activeProfileId }
                ?.let { Innertube.selectChannel(it.pageId, it.dataSyncId, it.authUser) }
            CoroutineScope(Dispatchers.IO).launch { Innertube.ensureSessionScope() }
        }

        AppSettings.init(app, authStore)
        // Session owns onboarding & identity; skip Pollinate's standalone welcome flow.
        AppSettings.setOnboardingComplete()
        ScrobbleRetry.install(app)

        com.music.bitchord.playback.smart.AutomixModels.install(app)
        com.music.bitchord.data.sources.addon.AddonAuth.init(app)
        com.music.bitchord.playback.audio.LosslessOutput.init(app)
        ListenTogether.init(app)
        SearchHistory.init(app)
        LastPlayed.init(app)
        BoundedContextPersistence.init(app)
        com.music.bitchord.playback.PartyPersonalQueueStash.init(app)
        OriginalVersion.init(app)
        val recordInit = thread(name = "startup-records") {
            Downloads.init(app)
        }
        ListeningStats.init(app)
        ArtistFacts.init(app)
        AudioCache.init(app)
        SpotifyToken.init(app)

        if (AppSettings.consumeVersionUpdate(BuildConfig.VERSION_CODE)) {
            SingletonImageLoader.get(app).let { loader ->
                loader.memoryCache?.clear()
                loader.diskCache?.clear()
            }
        }

        initLastfm()
        recordInit.join()
        PlaylistSync.init(app)
        com.music.bitchord.data.backup.DriveBackup.init(app)
        com.music.bitchord.data.presence.AndroidPresence.install(app)
        backgroundInit.join()
        CoroutineScope(Dispatchers.IO).launch {
            Downloads.reclaimOrphanedPackages(app)
            Downloads.reclaimOrphanedArtwork(app)
        }
        ScrobbleRetry.flushAsync()
    }

    private fun initLastfm() {
        val sessionKey = AppSettings.lastfmSessionKey.value
        if (sessionKey.isBlank()) return
        val endpoint = AppSettings.lastfmEndpoint.value.ifBlank { LastFM.DEFAULT_API_ENDPOINT }
        val apiKey = AppSettings.lastfmApiKey.value.trim()
        val secret = AppSettings.lastfmSecret.value.trim()
        if (apiKey.isBlank() || secret.isBlank()) return
        LastFM.configure(
            endpoint = endpoint,
            apiKey = apiKey,
            secret = secret,
            sessionKey = sessionKey,
        )
    }

    private fun migrateScriptOnlyAppLocale() {
        val current = AppCompatDelegate.getApplicationLocales().get(0)?.toLanguageTag()
        val replacement = when (current) {
            "zh-Hant" -> "zh-TW"
            "zh-Hans" -> "zh-CN"
            else -> return
        }
        AppCompatDelegate.setApplicationLocales(
            androidx.core.os.LocaleListCompat.forLanguageTags(replacement),
        )
    }
}
