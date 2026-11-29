import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.kotlin.multiplatform)
    id("com.android.kotlin.multiplatform.library")
    alias(libs.plugins.kotlin.plugin.serialization)
}

kotlin {
    androidLibrary {
        namespace = "com.music.bitchord.shared"
        compileSdk = libs.versions.androidCompileSdkVersion.get().toInt()
        minSdk = libs.versions.androidMinSdkVersion.get().toInt()
        compilerOptions {
            jvmTarget.set(JvmTarget.JVM_21)
        }
    }

    jvm {
        compilerOptions {
            jvmTarget.set(JvmTarget.JVM_21)
        }
    }

    applyDefaultHierarchyTemplate()

    sourceSets {
        val generateAppBrand by tasks.registering {
            val updateRepo = providers.gradleProperty("pollinate.updateRepo").orElse("billiepy/Pollinate")
            val outDir = layout.buildDirectory.dir("generated/appbrand/commonMain/kotlin")
            inputs.property("updateRepo", updateRepo)
            outputs.dir(outDir)
            doLast {
                val repo = updateRepo.get().trim().replace("\\", "\\\\").replace("\"", "\\\"")
                val file = outDir.get().file("com/music/bitchord/AppBrandConfig.kt").asFile
                file.parentFile.mkdirs()
                file.writeText(
                    """
                    package com.music.bitchord

                    internal object AppBrandConfig {
                        const val UPDATE_REPO = "$repo"
                    }
                    """.trimIndent() + "\n"
                )
            }
        }

        commonMain {
            kotlin.srcDir(generateAppBrand.map { layout.buildDirectory.dir("generated/appbrand/commonMain/kotlin").get() })
        }

        val jvmSharedMain by creating {
            dependsOn(commonMain.get())
            dependencies {
                compileOnly("com.microsoft.onnxruntime:onnxruntime:1.20.0")
                api(libs.ktor.client.core)
                api(libs.ktor.client.okhttp)
                api(libs.ktor.client.websockets)
                api(libs.ktor.client.content.negotiation)
                api(libs.ktor.serialization.kotlinx.json)
                api(libs.kotlinx.serialization.json)
                api("org.jetbrains.kotlinx:kotlinx-coroutines-core:1.10.2")
                api(libs.jsoup)
                api("com.github.MetrolistGroup.innertubex:innertubex:v0.7.0")
                compileOnly("com.github.TeamNewPipe:NewPipeExtractor:v0.26.3")
            }
        }
        androidMain.get().dependsOn(jvmSharedMain)
        jvmMain.get().dependsOn(jvmSharedMain)

        commonMain.dependencies {
            implementation(libs.kotlinx.serialization.json)
        }
        commonTest.dependencies {
            implementation(kotlin("test"))
        }
        jvmTest.dependencies {
            implementation("com.squareup.okhttp3:mockwebserver:5.3.2")
        }
    }
}
