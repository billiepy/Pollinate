import java.util.Properties

plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.kotlin.plugin.compose)
    alias(libs.plugins.kotlin.plugin.serialization)
}

val localProps = Properties().apply {
    val file = rootProject.file("local.properties")
    if (file.exists()) file.inputStream().use { load(it) }
}
val lastfmApiKey: String = (
    localProps.getProperty("LASTFM_API_KEY")
        ?: System.getenv("LASTFM_API_KEY")
        ?: ""
    ).trim()
val lastfmSecret: String = (
    localProps.getProperty("LASTFM_SECRET")
        ?: System.getenv("LASTFM_SECRET")
        ?: ""
    ).trim()
val listenTogetherServer: String = (
    localProps.getProperty("LISTEN_TOGETHER_SERVER")
        ?: System.getenv("LISTEN_TOGETHER_SERVER")
        ?: "https://pollinate-listen-together.onrender.com"
    ).trim().trimEnd('/')
val addonAuthServer: String = (
    localProps.getProperty("ADDON_AUTH_SERVER")
        ?: System.getenv("ADDON_AUTH_SERVER")
        ?: "https://pollinate-auth.pollinate.app"
    ).trim().trimEnd('/')

android {
    namespace = "app.pollinate"
    compileSdk = libs.versions.androidCompileSdkVersion.get().toInt()
    ndkVersion = "27.0.12077973"

    androidResources {
        ignoreAssetsPattern = "!.svn:!.git:!.ds_store:!*.scc:.*:!CVS:!thumbs.db:!picasa.ini:!*~:!*.onnx"
    }

    defaultConfig {
        minSdk = libs.versions.androidMinSdkVersion.get().toInt()
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        consumerProguardFiles("proguard-rules.pro")

        val pollinateVersionCode = (project.findProperty("pollinate.versionCode") as String?)?.toInt() ?: 1
        val pollinateVersionName = (project.findProperty("pollinate.versionName") as String?)?.takeIf { it.isNotBlank() } ?: "0.1.0"
        buildConfigField("int", "VERSION_CODE", "$pollinateVersionCode")
        buildConfigField("String", "VERSION_NAME", "\"$pollinateVersionName\"")
        buildConfigField("String", "LASTFM_API_KEY", "\"${lastfmApiKey.replace("\\", "\\\\").replace("\"", "\\\"")}\"")
        buildConfigField("String", "LASTFM_SECRET", "\"${lastfmSecret.replace("\\", "\\\\").replace("\"", "\\\"")}\"")
        buildConfigField(
            "String",
            "LISTEN_TOGETHER_SERVER",
            "\"${listenTogetherServer.replace("\\", "\\\\").replace("\"", "\\\"")}\"",
        )
        buildConfigField(
            "String",
            "ADDON_AUTH_URL",
            "\"${addonAuthServer.replace("\\", "\\\\").replace("\"", "\\\"")}\"",
        )
        buildConfigField("String", "UPDATE_APK_PREFIX", "\"Pollinate-\"")
    }

    sourceSets {
        getByName("main") { kotlin.directories += "../wearos/protocol" }
    }

    externalNativeBuild {
        cmake {
            path = file("src/main/cpp/CMakeLists.txt")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    testOptions {
        unitTests {
            isReturnDefaultValues = true
        }
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_21)
    }
}

val newPipeExtractorRaw: Configuration by configurations.creating {
    isTransitive = false
    isCanBeConsumed = false
}
dependencies {
    newPipeExtractorRaw("com.github.TeamNewPipe:NewPipeExtractor:v0.26.3")
}
val newPipeExtractorStripped = tasks.register<org.gradle.api.tasks.bundling.Jar>(
    "stripNewPipeExtractorUtils"
) {
    archiveFileName.set("NewPipeExtractor-v0.26.3-noutils.jar")
    destinationDirectory.set(layout.buildDirectory.dir("stripped-libs"))
    from(provider { newPipeExtractorRaw.map { zipTree(it) } }) {
        exclude("org/schabi/newpipe/extractor/utils/Utils.class")
        exclude("org/schabi/newpipe/extractor/utils/Utils\$*.class")
    }
}

dependencies {
    api(project(":pollinate-core:shared"))
    implementation(project(":pollinate-core:sharedUi"))

    // Compose (aligned with host session-android BOM 2026.06.01)
    val composeBom = platform(libs.androidx.compose.bom)
    implementation(composeBom)
    implementation(libs.androidx.compose.foundation)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.extended)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.process)
    implementation(libs.androidx.work.runtime.ktx)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.appcompat)
    debugImplementation(libs.androidx.compose.ui.tooling)

    // Media3 (already aligned at 1.11.0)
    implementation(libs.androidx.media3.exoplayer)
    implementation(libs.androidx.media3.session)
    implementation(libs.androidx.media3.common)
    implementation(libs.androidx.media3.datasource.okhttp)
    implementation(libs.androidx.media3.transformer)
    implementation(libs.androidx.media3.effect)
    implementation(libs.androidx.media3.exoplayer.hls)
    implementation(libs.androidx.media3.exoplayer.dash)
    implementation(libs.kotlinx.coroutines.guava)

    // Coil 3 (aligned at 3.5.0) + SF Symbols + Palette
    implementation(libs.coil.compose)
    implementation(libs.coil.network.okhttp)
    implementation(libs.coil.svg)
    implementation(libs.sfsymbols.android) {
        isTransitive = false
    }
    implementation(libs.androidx.palette.ktx)

    // Blur & markdown & QR
    implementation(libs.haze)
    implementation(libs.haze.materials)
    implementation(libs.zxing.core)
    implementation(libs.richtext.ui.material3)
    implementation(libs.richtext.commonmark)

    // Ktor + serialization + InnertubeX + NewPipe
    implementation(libs.ktor.client.core)
    implementation(libs.ktor.client.okhttp)
    implementation(libs.ktor.client.content.negotiation)
    implementation(libs.ktor.serialization.kotlinx.json)
    implementation(libs.ktor.client.websockets)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.innertubex.android)

    implementation(files(newPipeExtractorStripped))
    implementation("com.github.TeamNewPipe:nanojson:e9d656ddb49a412a5a0a5d5ef20ca7ef09549996")
    implementation(libs.jsoup)
    implementation("com.google.code.findbugs:jsr305:3.0.2")
    compileOnly(libs.protobuf.javalite)
    implementation(libs.rhino)
    implementation(libs.rhino.engine)

    // Auth / QuickJS / SMB / ONNX
    implementation(libs.androidx.security.crypto)
    implementation(libs.quickjs.kt.android)
    implementation(libs.smbj)
    // Local AAR cannot be packaged directly by an android-library; host :app provides runtime packaging.
    compileOnly(files("libs/onnxruntime-android-1.28.0-automix.aar"))

    // Cast / Wear / Drive / libadb
    implementation(libs.play.services.cast.framework)
    implementation(libs.androidx.mediarouter)
    implementation(libs.play.services.wearable)
    implementation(libs.play.services.auth)
    implementation(libs.androidx.wear.remote.interactions)
    implementation(libs.libadb.android) {
        exclude(group = "org.bouncycastle")
    }
    implementation(libs.conscrypt.android)
    implementation(libs.bcpkix.jdk18on)

    testImplementation("junit:junit:4.13.2")
    testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.10.2")
    testImplementation("com.squareup.okhttp3:mockwebserver:5.3.2")
    testImplementation(libs.protobuf.javalite)
}
