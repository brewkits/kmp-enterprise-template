import java.util.Properties

plugins {
    id("kmp.multiplatform.library")
    alias(libs.plugins.kotlinSerialization)
}

kotlin {
    android {
        namespace = "com.kmp.base.core.network"
    }

    sourceSets {
        commonMain.dependencies {
            // Project dependencies
            implementation(project(":core:logger"))
            api(project(":core:error"))

            // Ktor 3.x
            api(libs.ktor.client.core)
            api(libs.ktor.client.auth)
            api(libs.ktor.client.content.negotiation)
            api(libs.ktor.serialization.json)
            api(libs.ktor.client.logging)
            api(libs.ktor.client.mock)
            api(libs.ktor.client.websockets)

            // Serialization & Utils
            api(libs.kotlinx.serialization.json)
            api(libs.kotlinx.datetime)
            
            // Research: Cryptography for SSL Pinning
            api(libs.cryptography.core)
        }
        androidMain.dependencies {
            implementation(libs.ktor.client.okhttp)
            implementation(libs.cryptography.provider.jdk)
            implementation(libs.certificatetransparency.android)
        }
        iosMain.dependencies {
            implementation(libs.ktor.client.darwin)
            implementation(libs.cryptography.provider.apple)
        }
        commonTest.dependencies {
            // dependencies are now provided by the convention plugin
        }
    }
}

val generateBuildConfig = tasks.register("generateBuildConfig") {
    val localPropsFile = rootProject.file("local.properties")
    val localProps = Properties()
    if (localPropsFile.exists()) {
        localProps.load(localPropsFile.inputStream())
    }
    val xApiKey = localProps.getProperty("x.api.key") ?: System.getenv("X_API_KEY") ?: ""
    val outputDir = layout.buildDirectory.dir("generated/source/buildconfig/commonMain/kotlin")
    // Declared so that changing the key regenerates the file instead of reusing the cached one.
    inputs.property("xApiKey", xApiKey)
    outputs.dir(outputDir)
    
    doLast {
        val out = File(outputDir.get().asFile, "com/kmp/base/core/network")
        out.mkdirs()
        val file = File(out, "BuildConfig.kt")
        file.writeText("""
            package com.kmp.base.core.network
            
            internal object BuildConfig {
                const val X_API_KEY = "$xApiKey"
            }
        """.trimIndent())
    }
}

kotlin {
    sourceSets.commonMain.configure {
        kotlin.srcDir(generateBuildConfig.map { it.outputs.files.singleFile })
    }
}
