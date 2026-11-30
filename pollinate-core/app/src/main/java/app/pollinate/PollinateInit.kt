package app.pollinate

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
import app.pollinate.auth.AuthStore
import app.pollinate.data.DebugLog
import app.pollinate.data.YouTubeThumbnailFallback
import app.pollinate.data.canvas.CanvasCache
import app.pollinate.data.canvas.SpotifyToken
import app.pollinate.data.innertube.AndroidStreamHooks
import app.pollinate.data.innertube.Innertube
import app.pollinate.data.listentogether.ListenTogether
import app.pollinate.data.lyrics.LyricsTranslation
import app.pollinate.data.scrobbling.LastFM
import app.pollinate.data.scrobbling.ScrobbleRetry
import app.pollinate.data.settings.AppSettings
import app.pollinate.data.settings.SearchHistory
import app.pollinate.data.smb.SmbCoverFetcher
import app.pollinate.data.sources.SourceRegistry
import app.pollinate.data.spotify.SpotifyLibrary
import app.pollinate.data.stats.ArtistFacts
import app.pollinate.data.stats.ListeningStats
import app.pollinate.data.webdav.WebDavCoilAuth
import app.pollinate.download.Downloads
import app.pollinate.download.PlaylistSync
import app.pollinate.playback.AudioCache
import app.pollinate.playback.BoundedContextPersistence
import app.pollinate.playback.LastPlayed
import app.pollinate.playback.OriginalVersion
import app.pollinate.ui.player.AndroidPlayerHost
import app.pollinate.ui.player.PlayerPlatform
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
    fun onCreate(application: Application) {
        if (!BuildConfig.DEBUG) System.setProperty("slf4j.internal.verbosity", "ERROR")

        AndroidStreamHooks.installEarly()
        PlayerPlatform.install(AndroidPlayerHost(application))
        app.pollinate.ui.AppUi.install(app.pollinate.ui.AndroidAppUiHost)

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
        LyricsTranslation.cacheDir = application.cacheDir

        authStore = AuthStore(application)
        val backgroundInit = thread(name = "pollinate-startup-init") {
            SourceRegistry.init(application)
            AndroidStreamHooks.initInnerTubeX(application)
            CanvasCache.init(application)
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

        AppSettings.init(application, authStore)
        // Session owns onboarding & identity; skip Pollinate's standalone welcome flow.
        AppSettings.setOnboardingComplete()
        ScrobbleRetry.install(application)

        app.pollinate.playback.smart.AutomixModels.install(application)
        app.pollinate.data.sources.addon.AddonAuth.init(application)
        app.pollinate.playback.audio.LosslessOutput.init(application)
        ListenTogether.init(application)
        SearchHistory.init(application)
        LastPlayed.init(application)
        BoundedContextPersistence.init(application)
        app.pollinate.playback.PartyPersonalQueueStash.init(application)
        OriginalVersion.init(application)
        val recordInit = thread(name = "startup-records") {
            Downloads.init(application)
        }
        ListeningStats.init(application)
        ArtistFacts.init(application)
        AudioCache.init(application)
        SpotifyToken.init(application)

        if (AppSettings.consumeVersionUpdate(BuildConfig.VERSION_CODE)) {
            SingletonImageLoader.get(application).let { loader ->
                loader.memoryCache?.clear()
                loader.diskCache?.clear()
            }
        }

        initLastfm()
        recordInit.join()
        PlaylistSync.init(application)
        app.pollinate.data.backup.DriveBackup.init(application)
        app.pollinate.data.presence.AndroidPresence.install(application)
        backgroundInit.join()
        CoroutineScope(Dispatchers.IO).launch {
            Downloads.reclaimOrphanedPackages(application)
            Downloads.reclaimOrphanedArtwork(application)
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
