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
            implementation(libs.kotlinx.atomicfu)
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
        val androidHostTest by getting {
            dependencies {
                implementation(libs.okhttp.mockwebserver)
                implementation(libs.okhttp.tls)
            }
        }
        iosMain.dependencies {
            implementation(libs.ktor.client.darwin)
            implementation(libs.cryptography.provider.apple)
        }
        iosTest.dependencies {
            // A local server: what URLSession stores can only be seen with real responses.
            implementation(libs.ktor.server.cio)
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
    // A blank key switches request signing off. That is fine everywhere but production, where it
    // would go unnoticed; a backend that does not verify signatures opts out explicitly.
    val appEnv = System.getenv("APP_ENV") ?: (project.findProperty("app.env") as? String)
    val signingOptOut = project.findProperty("app.requestSigning") == "off"
    require(appEnv != "prod" || signingOptOut || xApiKey.isNotBlank()) {
        "A prod build needs X_API_KEY (or x.api.key in local.properties): without it no request is " +
            "signed. If your backend does not verify signatures, pass -Papp.requestSigning=off."
    }
    val privacyPolicyUrl = System.getenv("PRIVACY_POLICY_URL")
        ?: (project.findProperty("app.privacyPolicyUrl") as? String).orEmpty()
    require(appEnv != "prod" || privacyPolicyUrl.startsWith("https://")) {
        "A prod build needs PRIVACY_POLICY_URL (or app.privacyPolicyUrl in gradle.properties): " +
            "both stores reject an app without a privacy policy."
    }
    val linkHost = (project.findProperty("app.linkHost") as? String).orEmpty()
    val outputDir = layout.buildDirectory.dir("generated/source/buildconfig/commonMain/kotlin")
    // Declared so that changing the key regenerates the file instead of reusing the cached one.
    inputs.property("xApiKey", xApiKey)
    inputs.property("privacyPolicyUrl", privacyPolicyUrl)
    inputs.property("linkHost", linkHost)
    outputs.dir(outputDir)
    
    doLast {
        val out = File(outputDir.get().asFile, "com/kmp/base/core/network")
        out.mkdirs()
        val file = File(out, "BuildConfig.kt")
        file.writeText("""
            package com.kmp.base.core.network
            
            internal object BuildConfig {
                const val X_API_KEY = "$xApiKey"
                const val PRIVACY_POLICY_URL = "$privacyPolicyUrl"
                const val LINK_HOST = "$linkHost"
            }
        """.trimIndent())
    }
}

kotlin {
    sourceSets.commonMain.configure {
        kotlin.srcDir(generateBuildConfig.map { it.outputs.files.singleFile })
    }
}
