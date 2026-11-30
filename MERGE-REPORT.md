# Merge Report: Pollinate (`ui-chats`) into Session (`lt-prototype` -> `merge-spike`)

## Overview
Integrated Pollinate's `:app`, `:shared`, `:sharedUi`, `native/`, and `wearos/protocol` as library modules under `pollinate/` inside `session-android`, with `session-android`'s `:app` remaining the host application (`applicationId = "network.loki.messenger.debug"` in debug, `@HiltAndroidApp`, `ApplicationContext`, `FirebasePushService`, Session engine/network untouched).

## Conflicts & Resolutions

### 1. Build System & AGP / Gradle
- **AGP version mismatch**: `session-android` uses AGP `9.1.1` / Gradle `9.4.1` with built-in Kotlin (`android.builtInKotlin=true`); Pollinate used AGP `8.10.1` / Gradle `8.11.1` with explicit `org.jetbrains.kotlin.android` and `com.android.library` on KMP modules.
  - **Resolution**: Converted `pollinate-core/app/build.gradle.kts` to `com.android.library` (`namespace = "app.pollinate"`) without `org.jetbrains.kotlin.android` (using AGP 9.1.1's built-in Kotlin). Migrated `:pollinate-core:shared` and `:pollinate-core:sharedUi` from `com.android.library` to `com.android.kotlin.multiplatform.library` (`androidLibrary { ... }`) as required by AGP 9.0+.
- **Pollinate `BuildConfig` fields**: Library modules do not auto-generate `VERSION_NAME` / `VERSION_CODE` in `BuildConfig`.
  - **Resolution**: Added explicit `buildConfigField("int", "VERSION_CODE", "42")` and `buildConfigField("String", "VERSION_NAME", "\"1.10\"")` alongside Pollinate's `LASTFM_*`, `LISTEN_TOGETHER_SERVER`, `ADDON_AUTH_URL`, and `UPDATE_APK_PREFIX` fields.
- **Wear protocol Kotlin sources**: AGP 9.1.1 built-in Kotlin ignored `../wearos/protocol` when registered under `java.directories`.
  - **Resolution**: Changed `sourceSets.getByName("main")` to `kotlin.directories += "../wearos/protocol"`.
- **Flavors & APK splits**: Pollinate `:app` declared `dev`/`prod` flavors (`env` dimension) and `splits`, while Session uses `distribution` (`play`/`fdroid`/`website`).
  - **Resolution**: Removed `productFlavors`, `splits`, `signingConfigs`, and watch-APK bundling tasks from `:pollinate-core:app` so variant matching aligns cleanly with `:app`.

### 2. Version Catalog & Dependencies (`gradle/libs.versions.toml`)
- **Kotlin / Media3**: Both projects already used Kotlin `2.3.20` and Media3 `1.11.0`.
- **JVM Target**: Pollinate targeted `JVM_17`; Session targets `JVM_21`. Aligned `:pollinate-core:app`, `:pollinate-core:shared`, and `:pollinate-core:sharedUi` to `JavaVersion.VERSION_21` / `JvmTarget.JVM_21`.
- **Compose BOM & Material3 API drift**: Session uses `compose-bom:2026.06.01` (Material3 `1.4.0`, Compose UI `1.11.x`); Pollinate used `compose-bom:2024.12.01` + `foundation:1.10.0`.
  - **Resolution**: Unified `:pollinate-core:app` onto Session's `libs.androidx.compose.bom` (`2026.06.01`). Removed `ComposeUiFlags.isAdaptiveRefreshRateEnabled = false` from `PollinateInit` (removed in newer Compose UI) and updated `SheetState(...)` / `SheetState.Saver(...)` in `MainActivity.kt` to Material3 `1.4.0`'s `positionalThreshold` / `velocityThreshold` lambdas.
- **Coil, Coroutines, Serialization, Lifecycle, WorkManager, Conscrypt, ZXing**:
  - Aligned Coil (`coil-compose`, `coil-network-okhttp`, `coil-svg`) to `3.5.0`, `conscrypt-android` to `2.6.1`, `zxing:core` to `3.5.4`, `kotlinx-coroutines` to `1.10.2`, `kotlinx-serialization-json` to `1.11.0`, `lifecycle` to `2.11.0`, `work-runtime-ktx` to `2.11.2`, `activity-compose` to `1.13.0`, `navigation-compose` to `2.9.8`, `core-ktx` to `1.18.0`, `appcompat` to `1.7.1`.
  - Added Pollinate libraries (`ktor` `3.5.2`, `haze` `1.3.1`, `innertubex-android:v0.7.0`, `quickjs-kt-android`, `smbj`, `play-services-*`, `libadb-android`, `bcpkix-jdk18on`, `richtext-*`, `sfsymbols-android`, `security-crypto`) to `gradle/libs.versions.toml` and added `maven("https://jitpack.io")` to root `build.gradle.kts`.
- **Protobuf duplicate classes (`protobuf-java` vs `protobuf-javalite`)**:
  - `org.sessionfoundation:libsession-util-android` pulls `com.google.protobuf:protobuf-java:4.34.0`, while Pollinate's `NewPipeExtractor` depended on `com.google.protobuf:protobuf-javalite:4.35.0`, failing `:app:checkPlayDebugDuplicateClasses`.
  - **Resolution**: Changed `:pollinate-core:app` to `compileOnly(libs.protobuf.javalite)` and excluded `com.google.protobuf:protobuf-javalite` globally in `:app`'s `configurations.configureEach` (`protobuf-java` is a strict runtime superset).
- **Local ONNX Runtime AAR (`onnxruntime-android-1.28.0-automix.aar`)**:
  - AGP prohibits packaging local `.aar` files directly inside an `android-library` module.
  - **Resolution**: Kept `compileOnly(files("libs/onnxruntime-android-1.28.0-automix.aar"))` in `:pollinate-core:app` and added `implementation(files("../pollinate-core/app/libs/onnxruntime-android-1.28.0-automix.aar"))` in `:app`.
- **Packaging META-INF collisions**: Merged Pollinate's `META-INF` `excludes` and `pickFirsts` (`LICENSE.md`, `LICENSE.txt`, `NOTICE.md`, `OSGI-INF/MANIFEST.MF`, BouncyCastle `pqc/**` and `CertPathReviewerMessages*`) into `app/build.gradle.kts`.

### 3. Native CMake & NDK
- **NDK version**: AGP 9.1.1 defaults to NDK `28.2.13676358`, while the environment provides NDK `27.0.12077973`. Pinned `ndkVersion = "27.0.12077973"` in `pollinate-core/app/build.gradle.kts`.
- **Offline CMake `FetchContent`**: `CMakeLists.txt` fetches `oboe-1.11.0` and `libusb-1.0.27` via URL. Vendored the cached `oboe-src` and `libusb-src` into `pollinate-core/native/third_party_deps/` and set `FETCHCONTENT_SOURCE_DIR_OBOE` / `FETCHCONTENT_SOURCE_DIR_LIBUSB` in `CMakeLists.txt` so builds succeed offline.

### 4. Application, Manifest, and Resources
- **`Application` class**: Preserved Session's `@HiltAndroidApp` `ApplicationContext`. Replaced `PollinateApplication` with `PollinateInit.onCreate(app)` called from `ApplicationContext.onCreate()`, and merged Pollinate's Coil artwork fetchers/SVG decoder/disk cache into Session's `CoilModule` via `PollinateInit.configureCoil(...)`.
- **Manifest deduplication**:
  - Removed `<application>` attributes and all 23 `Launcher*` `<activity-alias>` entries from `pollinate-core/app/src/main/AndroidManifest.xml` so Session's `RoutingActivity` remains the sole launcher entry. Updated `AppIcon` to degrade safely when aliases are absent.
  - Removed `ACTION_SEND` from Pollinate's `MainActivity` (Session's `ShareActivity` owns external shares) while preserving `APP_MUSIC`, `MUSIC_PLAYER`, `MEDIA_PLAY_FROM_SEARCH`, and YouTube Music / local audio `VIEW` intents.
  - Removed duplicate `androidx.startup.InitializationProvider` from `:pollinate-core:app` (owned by `:app`).
  - Added `PollinateFileProvider` (`class PollinateFileProvider : FileProvider(R.xml.file_paths)`) to avoid colliding with Session's `androidx.core.content.FileProvider`.
- **Resource clashes**:
  - Prefixed the 22 colliding string keys (`app_name`, `back`, `cancel`, `clear`, `close`, `delete`, `done`, `download`, `downloading`, `enable`, `later`, `off`, `open`, `password`, `pin`, `preview`, `remove`, `retry`, `save`, `saved`, `search`, `share`) with `bc_` across Pollinate's XML and Kotlin files.
  - Removed duplicate `black` and `white` from `pollinate-core/app/src/main/res/values/colors.xml`.
  - Renamed Pollinate's `ic_launcher_foreground.xml` to `bc_ic_launcher_foreground.xml` and removed Pollinate's `ic_launcher` / `ic_launcher_round` mipmaps so Session owns the app icon.

### 5. Launcher Flow & `ChatBackend`
- **Launcher redirect**: Kept `RoutingActivity -> HomeActivity`. Unregistered users still route through Session's `LandingActivity` onboarding; registered users reaching `HomeActivity.onCreate(savedInstanceState, ready = true)` redirect straight to `app.pollinate.MainActivity` and `finish()`.
- **Pollinate onboarding disabled**: Forced `onboardingShown = false` in `MainActivity.kt` and `AppSettings.setOnboardingComplete()` in `PollinateInit.onCreate`.
- **`ChatBackend` seam**: Added `object ChatBackend { @Volatile var repository: ChatRepository = FakeChatRepository() }` in `ChatModels.kt` and routed `MainActivity`, `ShareInChatSheet`, `NewMessageSheet`, `SettingsSheet`, and `ChatSettingsSheets` through `ChatBackend.repository`.
